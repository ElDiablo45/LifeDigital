package com.dblife.app.system.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dblife.app.LifeDigitalApp
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.ReminderTimes
import com.dblife.app.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId

/**
 * Reprogramación tras reiniciar el dispositivo (`BOOT_COMPLETED`, Fase 4).
 * Android borra todas las alarmas de [android.app.AlarmManager] al apagar,
 * así que al encender hay que volver a colgarlas desde el estado persistido.
 *
 * También escucha `USER_UNLOCKED`: Room vive en almacenamiento cifrado por
 * credenciales, así que en un arranque directo el `BOOT_COMPLETED` puede
 * llegar antes del primer desbloqueo y el repositorio puede no abrir aún.
 * Reprogramar es idempotente por (tipo, id), así que repetirlo al desbloquear
 * sustituye las mismas alarmas sin duplicar avisos. Según la documentación
 * oficial de `<receiver>`, un receiver `exported=false` sí recibe los
 * broadcasts enviados por el propio sistema.
 *
 * - Recordatorios habilitados: siguiente disparo con
 *   [ReminderTimes.nextTriggerEpochMs] en la zona del sistema.
 * - Sesiones de temporizador RUNNING: solo su alarma de fin. No se arranca
 *   el servicio en primer plano desde el arranque (Android 12+ lo prohíbe
 *   desde segundo plano): la alarma completará la sesión al llegar el fin,
 *   y si ese fin ya pasó mientras el móvil estaba apagado, AlarmManager
 *   dispara en cuanto puede y la sesión se completa igual. Si el fin aún no
 *   llegó, el servicio se retomará cuando el usuario abra la app e inicie/
 *   retome la misión (la alarma queda como garante).
 * - Castigos pendientes sin avisar: el aviso (< 24 h antes del plazo, ver
 *   [GameConfig.punishmentWarningWindowMs]). Si el trigger es futuro, se
 *   programa la alarma; si ya venció durante el apagado, se consume con
 *   `consumePunishmentWarning` y se notifica aquí directamente con el nombre
 *   del reto (equivalente al aviso inmediato del scheduler, pero marcando
 *   `warned` en el dominio).
 *
 * `goAsync` + IO con timeout corto: recoger los flows del repositorio puede
 * tardar (primera apertura de Room), pero Android solo da unos segundos de
 * margen a los receivers en segundo plano, así que se acota y se termina.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_USER_UNLOCKED
        ) {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(WORK_TIMEOUT_MS) {
                    val repository = repositoryOrNull(appContext) ?: return@withTimeoutOrNull
                    rescheduleAll(appContext, repository)
                }
            } catch (e: Exception) {
                // Al abrir la app, la liquidación del dominio reprograma lo
                // que falte; nunca se crashea en un receiver de arranque.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun rescheduleAll(context: Context, repository: GameRepository) {
        val scheduler = AndroidReminderScheduler(context)
        val zone = ZoneId.systemDefault()
        val now: Instant = Instant.now()

        // Recordatorios habilitados → próximo disparo diario.
        repository.reminders.first()
            .filter { it.enabled }
            .forEach { reminder ->
                val triggerMs = ReminderTimes.nextTriggerEpochMs(
                    after = now,
                    zone = zone,
                    minutesOfDay = reminder.timeMinutesOfDay,
                )
                scheduler.scheduleReminder(reminder, triggerMs)
            }

        // Temporizadores en curso → solo alarma de fin (sin FGS desde el boot).
        repository.timerSessions.first()
            .filter { it.status == TimerStatus.RUNNING }
            .forEach { session ->
                scheduler.scheduleTimerFinish(session.id, session.endsAtEpochMs)
            }

        // Castigos pendientes sin avisar → aviso a (plazo − 24 h) o inmediato.
        // El dominio guarda el plazo como fecha de fin exclusivo: el plazo
        // «momento» es el inicio de ese día en la zona del sistema, igual que
        // calcula la liquidación en RoomGameRepository.
        repository.punishments.first()
            .filter { it.status == PunishmentStatus.PENDING && !it.warned }
            .forEach { punishment ->
                val deadlineMs = punishment.deadlineEndExclusive
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
                val triggerMs = deadlineMs - GameConfig.punishmentWarningWindowMs
                if (triggerMs <= now.toEpochMilli()) {
                    if (repository.consumePunishmentWarning(punishment.id)) {
                        Notifications.publishPunishmentWarning(
                            context = context,
                            punishmentId = punishment.id,
                            punishmentName = punishment.punishmentName,
                            missionName = punishment.missionName,
                        )
                    }
                } else {
                    scheduler.schedulePunishmentWarning(punishment.id, triggerMs)
                }
            }
    }

    private fun repositoryOrNull(context: Context): GameRepository? = try {
        (context as LifeDigitalApp).container.repository
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val WORK_TIMEOUT_MS: Long = 8_000L
    }
}
