package com.dblife.app.system.timer

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.TimerStatus
import com.dblife.app.system.notify.Notifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Servicio en primer plano del temporizador de misión (Fase 4).
 *
 * Declarado en el manifiesto como `specialUse` con la propiedad
 * `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` = temporizador de hábitos. Mantiene al
 * proceso vivo con pantalla apagada, muestra una notificación fija con la
 * cuenta atrás (actualizada cada segundo) y, solo al agotarse el tiempo
 * persistido de la sesión, llama a `completeTimerSession` del repositorio.
 *
 * Antitrampas de tiempo en este servicio: la sesión solo se da por
 * terminada cuando se cumplen AMBAS referencias sobre el mismo fin
 * persistido (`endsAtEpochMs`, tiempo de pared):
 *  1. el reloj de pared alcanza `endsAtEpochMs`, y
 *  2. el plazo monótono equivalente (`SystemClock.elapsedRealtime()` al
 *     arrancar + resto hasta el fin) se agota.
 * Adelantar la hora del sistema en mitad de la sesión no adelanta la
 * compleción mientras el servicio siga vivo, porque manda el plazo
 * monótono; atrasarla tampoco la precipita ni, al revés, se completa antes
 * de pared. Limitación conocida: si el proceso muere y completa la alarma
 * de respaldo ([TimerAlarmReceiver]), ya no hay referencia monótona
 * persistida en `TimerSession` y manda el reloj de pared que aplica el
 * dominio. Cambiar la hora del sistema con el móvil apagado o matando la
 * app queda fuera del alcance de una app normal sin privilegios.
 *
 * El propio dominio vuelve a exigir `now >= endsAt` al completar, y completar
 * es idempotente: servicio y alarma pueden dispararse a la vez sin pagar dos
 * veces. La notificación de «Misión completada» solo se publica si esta
 * llamada es la que completó la sesión.
 *
 * Debe arrancarlo la UI en primer plano justo tras `startTimer` (FGS desde
 * segundo plano está prohibido en Android 12+): [start] usa
 * `ContextCompat.startForegroundService`. Si el permiso de notificaciones
 * está denegado, el servicio sigue funcionando igual (el sistema oculta la
 * notificación en Android 13+): nunca se crashea por eso.
 *
 * Soporta varias sesiones a la vez (una por misión TIMER): cada
 * [ACTION_START] añade/reemplaza su cuenta atrás y la notificación fija
 * muestra la que menos tarda en acabar.
 */
class TimerService : Service() {

    private class ActiveTimer(
        val sessionId: Long,
        val title: String,
        val endsAtEpochMs: Long,
        val monotonicDeadlineMs: Long,
    ) {
        /** Se asigna justo tras lanzar la corrutina, antes de registrarla. */
        var job: Job = Job()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val activeTimers = mutableMapOf<Long, ActiveTimer>()

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_STOP -> {
                activeTimers.values.forEach { it.job.cancel() }
                activeTimers.clear()
                stopSelf()
                START_NOT_STICKY
            }

            ACTION_STOP_SESSION -> {
                val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, -1L)
                activeTimers.remove(sessionId)?.job?.cancel()
                if (activeTimers.isEmpty()) {
                    stopSelf()
                } else {
                    updateForegroundNotification()
                }
                START_NOT_STICKY
            }

            else -> {
                // ACTION_START (o un reinicio del sistema sin intent).
                // startForeground debe llamarse síncronamente en
                // onStartCommand aunque la sesión venga mal formada: si no,
                // Android mata el servicio con
                // ForegroundServiceDidNotStartInTimeException.
                val sessionId = intent?.getLongExtra(EXTRA_SESSION_ID, -1L) ?: -1L
                val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
                    ?: "Misión con temporizador"
                val endsAtEpochMs = intent?.getLongExtra(EXTRA_ENDS_AT_EPOCH_MS, 0L) ?: 0L
                startForegroundCompat(buildNotification(title, endsAtEpochMs))

                if (intent == null || sessionId <= 0L || endsAtEpochMs <= 0L) {
                    // Reinicio sin datos útiles (deliberadamente
                    // START_NOT_STICKY: la alarma de respaldo completará la
                    // sesión si seguía en curso) o petición mal formada.
                    stopSelf()
                    return START_NOT_STICKY
                }

                val remainingAtStartMs = (endsAtEpochMs - System.currentTimeMillis())
                    .coerceAtLeast(0L)
                val timer = ActiveTimer(
                    sessionId = sessionId,
                    title = title,
                    endsAtEpochMs = endsAtEpochMs,
                    monotonicDeadlineMs = SystemClock.elapsedRealtime() + remainingAtStartMs,
                )
                timer.job = scope.launch { runTimer(timer) }
                // Al sustituir una sesión ya en curso se cancela su bucle:
                // su `finally` comprueba identidad antes de tocar el mapa.
                activeTimers.put(sessionId, timer)?.job?.cancel()
                START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        activeTimers.values.forEach { it.job.cancel() }
        activeTimers.clear()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Bucle de una sesión: actualiza la cuenta atrás cada segundo, vigila
     * cancelaciones hechas desde la UI (cada pocos segundos consulta el
     * estado en el repositorio) y completa solo al agotarse ambas
     * referencias temporales.
     */
    private suspend fun runTimer(timer: ActiveTimer) {
        val sessionId = timer.sessionId
        var completedHere = false
        try {
            var ticksSinceStatusCheck = 0
            while (currentCoroutineContext().isActive) {
                val current = activeTimers[sessionId] ?: break
                if (remainingMs(current) <= 0L) {
                    val repository = repositoryOrNull() ?: break
                    if (repository.completeTimerSession(sessionId)) {
                        completedHere = true
                        break
                    }
                    // El dominio no completó: o la sesión ya no está
                    // RUNNING (cancelada/completada por la alarma), o el
                    // reloj de pared retrocedió tras un salto y aún no toca.
                    when (sessionStatus(repository, sessionId)) {
                        TimerStatus.RUNNING -> {
                            // El reloj de pared retrocedió: se espera y se
                            // reintenta completar cuando toque de verdad.
                            delay(COUNTDOWN_TICK_MS)
                        }
                        else -> break
                    }
                    continue
                }

                updateForegroundNotification()

                ticksSinceStatusCheck++
                if (ticksSinceStatusCheck >= STATUS_CHECK_INTERVAL_TICKS) {
                    ticksSinceStatusCheck = 0
                    val repository = repositoryOrNull()
                    if (repository != null) {
                        val status = sessionStatus(repository, sessionId)
                        if (status != null && status != TimerStatus.RUNNING) {
                            // Cancelada o completada por otro camino: salir
                            // sin notificar (no completar dos veces).
                            break
                        }
                    }
                }
                delay(COUNTDOWN_TICK_MS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nunca crashear el servicio en primer plano: la alarma de
            // respaldo de la misma sesión completará al llegar el fin.
        } finally {
            if (activeTimers[sessionId] === timer) {
                activeTimers.remove(sessionId)
            }
            if (completedHere) {
                Notifications.publishTimerFinished(this, sessionId, timer.title)
            }
            if (activeTimers.isEmpty()) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            } else {
                updateForegroundNotification()
            }
        }
    }

    /** Resto hasta el fin exigiendo pared Y monótono (ver KDoc de la clase). */
    private fun remainingMs(timer: ActiveTimer): Long {
        val wallRemainingMs = timer.endsAtEpochMs - System.currentTimeMillis()
        val monotonicRemainingMs = timer.monotonicDeadlineMs - SystemClock.elapsedRealtime()
        return maxOf(wallRemainingMs, monotonicRemainingMs).coerceAtLeast(0L)
    }

    private fun updateForegroundNotification() {
        val nearest = activeTimers.values.minByOrNull { it.endsAtEpochMs } ?: return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        try {
            manager.notify(
                FOREGROUND_NOTIFICATION_ID,
                buildNotification(nearest.title, nearest.endsAtEpochMs),
            )
        } catch (e: SecurityException) {
            // Sin permiso de notificaciones el sistema oculta el aviso; el
            // servicio en primer plano sigue corriendo igualmente.
        }
    }

    private fun buildNotification(title: String, endsAtEpochMs: Long): android.app.Notification {
        val timer = activeTimers.values.firstOrNull { it.endsAtEpochMs == endsAtEpochMs }
        val remainingMs = timer?.let { remainingMs(it) }
            ?: (endsAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val extraCount = activeTimers.size - 1
        val text = if (extraCount > 0) {
            "Quedan ${formatRemaining(remainingMs)} para «$title» (+$extraCount en curso)"
        } else {
            "Quedan ${formatRemaining(remainingMs)} para «$title»"
        }
        return Notifications.buildTimerNotification(this, "Temporizador: $title", text)
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    FOREGROUND_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(FOREGROUND_NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            // Algunos OEM exigen el permiso ya concedido arriba; jamás
            // crashear: la alarma de respaldo sigue garantizando el fin.
            startForeground(FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    private fun repositoryOrNull(): GameRepository? = try {
        (applicationContext as LifeDigitalApp).container.repository
    } catch (e: Exception) {
        null
    }

    private suspend fun sessionStatus(
        repository: GameRepository,
        sessionId: Long,
    ): TimerStatus? = withTimeoutOrNull(STATUS_QUERY_TIMEOUT_MS) {
        repository.timerSessions.first()
    }?.firstOrNull { it.id == sessionId }?.status

    companion object {
        const val ACTION_START: String = "com.dblife.app.timer.START"
        const val ACTION_STOP: String = "com.dblife.app.timer.STOP"
        const val ACTION_STOP_SESSION: String = "com.dblife.app.timer.STOP_SESSION"

        const val EXTRA_SESSION_ID: String = "com.dblife.app.timer.extra.SESSION_ID"
        const val EXTRA_TITLE: String = "com.dblife.app.timer.extra.TITLE"
        const val EXTRA_ENDS_AT_EPOCH_MS: String = "com.dblife.app.timer.extra.ENDS_AT_EPOCH_MS"

        const val FOREGROUND_NOTIFICATION_ID: Int = 8_001

        private const val COUNTDOWN_TICK_MS: Long = 1_000L
        private const val STATUS_CHECK_INTERVAL_TICKS: Int = 5
        private const val STATUS_QUERY_TIMEOUT_MS: Long = 3_000L

        /**
         * Arranca (o actualiza) el temporizador en primer plano para una
         * sesión ya creada en el repositorio (`startTimer`). Debe llamarse
         * con la app en primer plano, justo después de crear la sesión.
         */
        fun start(context: Context, sessionId: Long, title: String, endsAtEpochMs: Long) {
            val intent = Intent(context, TimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ENDS_AT_EPOCH_MS, endsAtEpochMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Detiene el servicio por completo (todas las sesiones en curso lo
         * pierden, pero sus alarmas de respaldo siguen programadas). Seguro
         * de llamar aunque el servicio no esté vivo: no lo arranca.
         */
        fun stop(context: Context) {
            context.stopService(Intent(context, TimerService::class.java))
        }

        /**
         * Retira una sola sesión del servicio sin tocar las demás. Pensado
         * para llamarse desde la UI en primer plano al cancelar esa sesión
         * (el servicio ya está vivo, así que `startService` es válido).
         */
        fun stopSession(context: Context, sessionId: Long) {
            val intent = Intent(context, TimerService::class.java).apply {
                action = ACTION_STOP_SESSION
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                // Desde segundo plano no se puede arrancar servicios: si el
                // servicio sigue vivo, su vigilancia de estado lo retirará.
            }
        }
    }

    private fun formatRemaining(remainingMs: Long): String {
        val totalSeconds = (remainingMs + 999L) / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
