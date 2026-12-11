package com.dblife.app.system.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.dblife.app.MainActivity

/**
 * Canales y publicación de notificaciones de la capa de sistema (Fase 4).
 *
 * Canales en español, creados de forma idempotente (crear un canal que ya
 * existe no hace nada, así que se llaman en cada publicación y al arrancar
 * el servicio de temporizador):
 * - [CHANNEL_REMINDERS] «Recordatorios de dbLife» (importancia por defecto).
 * - [CHANNEL_TIMER] «Temporizador» (importancia baja: notificación fija sin
 *   sonido ni avisos emergentes mientras dura la cuenta atrás).
 * - [CHANNEL_PUNISHMENTS] «Castigos por vencer» (importancia por defecto).
 *
 * Si el permiso `POST_NOTIFICATIONS` (Android 13+) no está concedido, la
 * publicación es un no-op silencioso del sistema: ninguna función de este
 * objeto lanza por ese motivo, así que el temporizador y las alarmas siguen
 * funcionando aunque el aviso no se vea.
 */
object Notifications {

    const val CHANNEL_REMINDERS: String = "recordatorios_dblife"
    const val CHANNEL_TIMER: String = "temporizador_dblife"
    const val CHANNEL_PUNISHMENTS: String = "castigos_dblife"

    private const val CHANNEL_REMINDERS_NAME: String = "Recordatorios de dbLife"
    private const val CHANNEL_TIMER_NAME: String = "Temporizador"
    private const val CHANNEL_PUNISHMENTS_NAME: String = "Castigos por vencer"

    private const val CHANNEL_REMINDERS_DESCRIPTION: String =
        "Avisos a la hora elegida para tus misiones."
    private const val CHANNEL_TIMER_DESCRIPTION: String =
        "Cuenta atrás del temporizador de una misión."
    private const val CHANNEL_PUNISHMENTS_DESCRIPTION: String =
        "Avisos de castigos a punto de vencer."

    // Rangos de ids de notificación disjuntos por tipo (base + id % rango).
    private const val REMINDER_NOTIFICATION_BASE: Int = 10_000
    private const val PUNISHMENT_NOTIFICATION_BASE: Int = 20_000
    private const val TIMER_FINISHED_NOTIFICATION_BASE: Int = 30_000
    private const val NOTIFICATION_ID_RANGE: Long = 90_000L

    /** Crea (o actualiza sin efecto) los tres canales. Idempotente. */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = notificationManager(context) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                CHANNEL_REMINDERS_NAME,
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = CHANNEL_REMINDERS_DESCRIPTION },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TIMER,
                CHANNEL_TIMER_NAME,
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = CHANNEL_TIMER_DESCRIPTION },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PUNISHMENTS,
                CHANNEL_PUNISHMENTS_NAME,
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = CHANNEL_PUNISHMENTS_DESCRIPTION },
        )
    }

    /** Publica un recordatorio diario (hora/misión ya resueltas por el llamante). */
    fun publishReminder(context: Context, reminderId: Long, title: String, text: String) {
        publish(
            context = context,
            channelId = CHANNEL_REMINDERS,
            notificationId = notificationIdFor(REMINDER_NOTIFICATION_BASE, reminderId),
            title = title,
            text = text,
        )
    }

    /**
     * Publica el aviso «castigo a punto de vencer» (< 24 h para el plazo).
     * Sin nombre del reto ([punishmentName] null) el texto es genérico: es
     * el caso del aviso inmediato publicado desde
     * [AndroidReminderScheduler], que no conoce el reto.
     */
    fun publishPunishmentWarning(
        context: Context,
        punishmentId: Long,
        punishmentName: String?,
        missionName: String? = null,
    ) {
        val text = when {
            punishmentName == null ->
                "Tienes un castigo a punto de vencer. Complétalo antes de que " +
                    "venza para no perder una vida."
            missionName == null ->
                "«$punishmentName» está a punto de vencer. Complétalo antes " +
                    "de que venza para no perder una vida."
            else ->
                "«$punishmentName» (misión «$missionName») está a punto de " +
                    "vencer. Complétalo antes de que venza para no perder una vida."
        }
        publish(
            context = context,
            channelId = CHANNEL_PUNISHMENTS,
            notificationId = notificationIdFor(PUNISHMENT_NOTIFICATION_BASE, punishmentId),
            title = "Castigo a punto de vencer",
            text = text,
        )
    }

    /** Publica el fin de un temporizador: «Misión completada». */
    fun publishTimerFinished(context: Context, sessionId: Long, missionName: String?) {
        val text = if (missionName != null) {
            "«$missionName» ha completado su temporizador."
        } else {
            "Tu temporizador ha terminado: misión completada."
        }
        publish(
            context = context,
            channelId = CHANNEL_TIMER,
            notificationId = notificationIdFor(TIMER_FINISHED_NOTIFICATION_BASE, sessionId),
            title = "Misión completada",
            text = text,
        )
    }

    /**
     * Notificación fija (en curso) del servicio de temporizador. El servicio
     * la republica cada segundo con la cuenta atrás actualizada.
     */
    fun buildTimerNotification(context: Context, title: String, text: String): Notification {
        ensureChannels(context)
        return builder(context, CHANNEL_TIMER, title, text, ongoing = true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun publish(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        text: String,
    ) {
        ensureChannels(context)
        val manager = notificationManager(context) ?: return
        try {
            manager.notify(
                notificationId,
                builder(context, channelId, title, text, ongoing = false, notificationId)
                    .build(),
            )
        } catch (e: SecurityException) {
            // Permiso de notificaciones denegado: el sistema oculta el aviso;
            // la alarma/tareas siguen su curso sin crashear.
        }
    }

    private fun builder(
        context: Context,
        channelId: String,
        title: String,
        text: String,
        ongoing: Boolean,
        requestCode: Int = TIMER_NOTIFICATION_REQUEST_CODE,
    ): NotificationCompat.Builder {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val smallIcon = context.applicationInfo.icon.takeIf { it != 0 }
            ?: android.R.drawable.ic_dialog_info
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
    }

    private fun notificationManager(context: Context): NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    private fun notificationIdFor(base: Int, id: Long): Int =
        base + (id.mod(NOTIFICATION_ID_RANGE)).toInt()

    /** Request code del PendingIntent que abre la app desde la notificación fija. */
    private const val TIMER_NOTIFICATION_REQUEST_CODE: Int = 40_001
}
