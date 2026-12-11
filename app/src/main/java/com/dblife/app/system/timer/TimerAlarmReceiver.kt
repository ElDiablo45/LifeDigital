package com.dblife.app.system.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.TimerStatus
import com.dblife.app.system.notify.AndroidReminderScheduler
import com.dblife.app.system.notify.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Alarma de respaldo del fin de una sesión de temporizador (Fase 4).
 *
 * La programa el dominio al iniciar la sesión (`scheduleTimerFinish`), así
 * que funciona aunque el proceso haya muerto o el servicio en primer plano
 * haya sido detenido: al saltar, completa la sesión vía repositorio
 * (`completeTimerSession`, idempotente y con la misma exigencia de dominio
 * `now >= endsAt` que aplica el servicio). Si esta llamada es la que
 * completa, publica «Misión completada»; si el servicio ya había completado
 * esa sesión, el dominio devuelve `false` y aquí no se notifica nada (sin
 * duplicados).
 *
 * Después detiene el servicio de temporizador solo si ya no queda ninguna
 * sesión RUNNING (con `stopService`, que no arranca nada nuevo); si quedan
 * otras, su cuenta atrás sigue viva y su propia alarma/servicio la
 * completará. El nombre de la misión para el aviso se busca en el
 * repositorio a partir de la sesión.
 */
class TimerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        // La clave es la del scheduler, que es quien programa esta alarma
        // (TimerService usa sus propias claves para sus intents internos).
        val sessionId = intent?.getLongExtra(AndroidReminderScheduler.EXTRA_SESSION_ID, -1L) ?: -1L
        if (sessionId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(WORK_TIMEOUT_MS) {
                    val repository = repositoryOrNull(appContext) ?: return@withTimeoutOrNull
                    completeSession(appContext, repository, sessionId)
                }
            } catch (e: Exception) {
                // El servicio en primer plano (si sigue vivo) completará la
                // sesión al llegar el fin igualmente.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun completeSession(
        context: Context,
        repository: GameRepository,
        sessionId: Long,
    ) {
        val sessionsBefore = repository.timerSessions.first()
        val session = sessionsBefore.firstOrNull { it.id == sessionId }
        val missionName = session?.let { running ->
            repository.missions.first()
                .firstOrNull { it.mission.id == running.missionId }
                ?.mission
                ?.name
        }

        val completedHere = repository.completeTimerSession(sessionId)
        if (completedHere) {
            Notifications.publishTimerFinished(context, sessionId, missionName)
            return
        }

        // B1: si la alarma saltó por adelantar la hora de pared pero el reloj
        // monótono del mismo arranque aún no llegó al fin, no se completa:
        // se reprograma la alarma para el resto monótono real.
        val after = repository.timerSessions.first()
            .firstOrNull { it.id == sessionId }
        if (after != null && after.status == TimerStatus.RUNNING) {
            val elapsedNow = android.os.SystemClock.elapsedRealtime()
            if (after.bootCount == bootCountNow(context) &&
                after.endsAtElapsedRealtimeMs > elapsedNow
            ) {
                AndroidReminderScheduler(context).scheduleTimerFinish(
                    sessionId,
                    System.currentTimeMillis() + (after.endsAtElapsedRealtimeMs - elapsedNow),
                )
                return
            }
        }

        val stillRunning = repository.timerSessions.first()
            .any { it.status == TimerStatus.RUNNING }
        if (!stillRunning) {
            TimerService.stop(context)
        }
    }

    private fun bootCountNow(context: Context): Int = runCatching {
        android.provider.Settings.Global.getInt(
            context.contentResolver,
            android.provider.Settings.Global.BOOT_COUNT,
            0,
        )
    }.getOrDefault(0)

    private fun repositoryOrNull(context: Context): GameRepository? = try {
        (context as LifeDigitalApp).container.repository
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val WORK_TIMEOUT_MS: Long = 8_000L
    }
}
