package com.dblife.app.system.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.ReminderTimes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId

/**
 * Salto de la alarma de un recordatorio diario (Fase 4).
 *
 * Publica la notificación con el título/texto que viajaban en los extras al
 * programar (resueltos con el nombre de la misión de entonces) y reprograma
 * el siguiente disparo (mañana a la misma hora) con
 * [ReminderTimes.nextTriggerEpochMs] sobre la zona del sistema.
 *
 * La reprogramación consulta el repositorio por id y solo ocurre si el
 * recordatorio sigue existiendo y habilitado: si se desactivó o se borró
 * mientras tanto, esta cadena de alarmas diarias se detiene aquí.
 *
 * El trabajo con el repositorio es asíncrono (`goAsync` + IO con timeout
 * corto): nunca bloquea `onReceive` ni siembra excepciones en el hilo
 * principal del sistema.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val reminderId = intent?.getLongExtra(
            AndroidReminderScheduler.EXTRA_REMINDER_ID,
            -1L,
        ) ?: -1L
        val title = intent?.getStringExtra(AndroidReminderScheduler.EXTRA_TITLE)
            ?: "Recordatorio de dbLife"
        val text = intent?.getStringExtra(AndroidReminderScheduler.EXTRA_TEXT)
            ?: "Es la hora que elegiste para tu recordatorio."

        Notifications.publishReminder(appContext, reminderId, title, text)

        if (reminderId <= 0L) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = repositoryOrNull(appContext) ?: return@launch
                val current = withTimeoutOrNull(QUERY_TIMEOUT_MS) {
                    repository.reminders.first()
                }?.firstOrNull { it.id == reminderId }
                if (current != null && current.enabled) {
                    val nextTriggerMs = ReminderTimes.nextTriggerEpochMs(
                        after = Instant.now(),
                        zone = ZoneId.systemDefault(),
                        minutesOfDay = current.timeMinutesOfDay,
                    )
                    AndroidReminderScheduler(appContext)
                        .scheduleReminder(current, nextTriggerMs)
                }
            } catch (e: Exception) {
                // Sin reprogramación esta vez: al abrir la app, el dominio
                // vuelve a programar los recordatorios habilitados.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun repositoryOrNull(context: Context): GameRepository? = try {
        (context as LifeDigitalApp).container.repository
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val QUERY_TIMEOUT_MS: Long = 5_000L
    }
}
