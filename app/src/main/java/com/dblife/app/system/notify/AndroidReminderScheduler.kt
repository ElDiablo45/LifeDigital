package com.dblife.app.system.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ReminderScheduler
import com.dblife.app.system.timer.TimerAlarmReceiver

/**
 * Programador real de alarmas (Fase 4): implementa [ReminderScheduler] con
 * [AlarmManager] y un `PendingIntent` por (tipo, id).
 *
 * - Request codes disjuntos por tipo: recordatorios en
 *   [REMINDER_REQUEST_BASE]…, fin de temporizador en
 *   [TIMER_REQUEST_BASE]… y aviso de castigo en
 *   [PUNISHMENT_REQUEST_BASE]… (cada id aporta `id % 90 000`, suficiente para
 *   los ids secuenciales pequeños que genera Room; además el componente de
 *   destino difiere por tipo).
 * - Exactitud: si el sistema permite alarmas exactas
 *   (`canScheduleExactAlarms()`, Android 12+ con el permiso concedido) se usa
 *   `setExactAndAllowWhileIdle`; en caso contrario, `setAndAllowWhileIdle`
 *   (inexacta en Doze). Un `SecurityException` al programar la exacta degrada
 *   a la inexacta en vez de crashear. El temporizador no depende solo de esta
 *   alarma: el servicio en primer plano también completa al llegar el fin.
 * - Programar dos veces el mismo (tipo, id) sustituye la alarma anterior
 *   (`FLAG_UPDATE_CURRENT`); cancelar algo no programado no hace nada.
 *
 * ## Avisos de castigo: inmediato frente a futuro (desviación F3)
 *
 * Distinción clave acordada con el dominio — léela antes de tocar esto:
 * - **Futuro** (`triggerEpochMs > ahora`): se programa una alarma para
 *   [PunishmentAlarmReceiver]; al saltar, el receiver llama a
 *   `consumePunishmentWarning(id)` y solo notifica si el dominio devuelve
 *   `true` (primera vez que se avisa de ese castigo).
 * - **Inmediato** (`triggerEpochMs <= ahora`): NO se programa alarma; la
 *   notificación se publica directamente aquí, en [schedulePunishmentWarning].
 *   Es seguro porque la liquidación del dominio, en la misma operación que
 *   llama a este método con trigger inmediato, deja el castigo marcado como
 *   avisado (`warned = true` en `RoomGameRepository.settleElapsedPeriods`),
 *   así que nadie volverá a avisar de él. Como aquí no se conoce el nombre
 *   del reto, el texto publicado en este caso es genérico; el camino futuro
 *   sí lo incluye (lo busca el receiver en el repositorio).
 *
 * El constructor es ligero a propósito (solo guarda el contexto de
 * aplicación): los humos Robolectric instancian el contenedor real y no
 * deben tocar ni AlarmManager ni Health Connect al construir.
 */
class AndroidReminderScheduler(context: Context) : ReminderScheduler {

    private val appContext: Context = context.applicationContext

    override fun scheduleReminder(reminder: Reminder, triggerEpochMs: Long) {
        setAlarm(triggerEpochMs, reminderPendingIntent(appContext, reminder))
    }

    override fun cancelReminder(id: Long) {
        cancelAlarm(reminderPendingIntent(appContext, id))
    }

    override fun scheduleTimerFinish(sessionId: Long, triggerEpochMs: Long) {
        // Si el trigger ya pasó, AlarmManager dispara en cuanto puede: es el
        // respaldo que completa la sesión aunque el procedimiento haya muerto
        // (o haya estado apagado el móvil) antes de llegar la hora.
        setAlarm(triggerEpochMs, timerPendingIntent(appContext, sessionId))
    }

    override fun cancelTimerFinish(sessionId: Long) {
        cancelAlarm(timerPendingIntent(appContext, sessionId))
    }

    override fun schedulePunishmentWarning(punishmentId: Long, triggerEpochMs: Long) {
        val nowMs = System.currentTimeMillis()
        if (triggerEpochMs <= nowMs) {
            // Inmediato (ver KDoc de la clase): publicar ya, sin alarma, y
            // retirar cualquier alarma futura previa de este castigo para
            // que no vuelva a saltar. El aviso queda consumido por la
            // liquidación del dominio en la misma operación.
            cancelAlarm(punishmentPendingIntent(appContext, punishmentId))
            Notifications.publishPunishmentWarning(
                context = appContext,
                punishmentId = punishmentId,
                punishmentName = null,
            )
            return
        }
        setAlarm(triggerEpochMs, punishmentPendingIntent(appContext, punishmentId))
    }

    override fun cancelPunishmentWarning(punishmentId: Long) {
        cancelAlarm(punishmentPendingIntent(appContext, punishmentId))
    }

    private fun setAlarm(triggerEpochMs: Long, pendingIntent: PendingIntent) {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        try {
            if (canScheduleExactAlarms(alarmManager)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            }
        } catch (e: SecurityException) {
            // Revocaron `SCHEDULE_EXACT_ALARM` entre la comprobación y el uso:
            // se degrada a alarma inexacta, nunca se crashea.
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            } catch (ignored: SecurityException) {
                // Ni la inexacta se pudo programar: el servicio de
                // temporizador / la próxima liquidación cubrirán el aviso.
            }
        }
    }

    private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()

    private fun cancelAlarm(pendingIntent: PendingIntent) {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    companion object {
        const val ACTION_REMINDER: String = "com.dblife.app.action.REMINDER"
        const val ACTION_TIMER_FINISH: String = "com.dblife.app.action.TIMER_FINISH"
        const val ACTION_PUNISHMENT_WARNING: String = "com.dblife.app.action.PUNISHMENT_WARNING"

        const val EXTRA_REMINDER_ID: String = "com.dblife.app.extra.REMINDER_ID"
        const val EXTRA_MISSION_ID: String = "com.dblife.app.extra.MISSION_ID"
        const val EXTRA_MISSION_NAME: String = "com.dblife.app.extra.MISSION_NAME"
        const val EXTRA_TIME_MINUTES_OF_DAY: String =
            "com.dblife.app.extra.TIME_MINUTES_OF_DAY"
        const val EXTRA_TITLE: String = "com.dblife.app.extra.TITLE"
        const val EXTRA_TEXT: String = "com.dblife.app.extra.TEXT"
        const val EXTRA_SESSION_ID: String = "com.dblife.app.extra.SESSION_ID"
        const val EXTRA_PUNISHMENT_ID: String = "com.dblife.app.extra.PUNISHMENT_ID"

        const val REMINDER_REQUEST_BASE: Int = 10_000
        const val TIMER_REQUEST_BASE: Int = 110_000
        const val PUNISHMENT_REQUEST_BASE: Int = 210_000
        private const val REQUEST_CODE_RANGE: Long = 90_000L

        fun requestCodeFor(base: Int, id: Long): Int =
            base + id.mod(REQUEST_CODE_RANGE).toInt()

        /** Título del aviso de un recordatorio (genérico si no hay misión). */
        fun reminderTitle(reminder: Reminder): String =
            if (reminder.missionName != null) {
                "Recordatorio: ${reminder.missionName}"
            } else {
                "Recordatorio de dbLife"
            }

        /** Texto del aviso de un recordatorio, ya resuelto a la hora de programar. */
        fun reminderText(reminder: Reminder): String =
            if (reminder.missionName != null) {
                "Es la hora de tu misión «${reminder.missionName}». ¡A por ella!"
            } else {
                "Es la hora que elegiste para tu recordatorio. ¡Échale un vistazo a tus misiones!"
            }

        /** PendingIntent completo de un recordatorio (con extras para el receiver). */
        fun reminderPendingIntent(context: Context, reminder: Reminder): PendingIntent {
            val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_REMINDER
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(EXTRA_MISSION_ID, reminder.missionId ?: -1L)
                putExtra(EXTRA_MISSION_NAME, reminder.missionName)
                putExtra(EXTRA_TIME_MINUTES_OF_DAY, reminder.timeMinutesOfDay)
                putExtra(EXTRA_TITLE, reminderTitle(reminder))
                putExtra(EXTRA_TEXT, reminderText(reminder))
            }
            return broadcastPendingIntent(
                context,
                requestCodeFor(REMINDER_REQUEST_BASE, reminder.id),
                intent,
            )
        }

        /** PendingIntent «pelado» con la misma identidad (para cancelar). */
        fun reminderPendingIntent(context: Context, reminderId: Long): PendingIntent {
            val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_REMINDER
            }
            return broadcastPendingIntent(
                context,
                requestCodeFor(REMINDER_REQUEST_BASE, reminderId),
                intent,
            )
        }

        fun timerPendingIntent(context: Context, sessionId: Long): PendingIntent {
            val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
                action = ACTION_TIMER_FINISH
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            return broadcastPendingIntent(
                context,
                requestCodeFor(TIMER_REQUEST_BASE, sessionId),
                intent,
            )
        }

        fun punishmentPendingIntent(context: Context, punishmentId: Long): PendingIntent {
            val intent = Intent(context, PunishmentAlarmReceiver::class.java).apply {
                action = ACTION_PUNISHMENT_WARNING
                putExtra(EXTRA_PUNISHMENT_ID, punishmentId)
            }
            return broadcastPendingIntent(
                context,
                requestCodeFor(PUNISHMENT_REQUEST_BASE, punishmentId),
                intent,
            )
        }

        private fun broadcastPendingIntent(
            context: Context,
            requestCode: Int,
            intent: Intent,
        ): PendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
