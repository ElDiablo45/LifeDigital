package com.dblife.app.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Estado de una sesión de temporizador de misión (Fase 4). */
enum class TimerStatus {
    RUNNING,
    COMPLETED,
    CANCELLED,
}

/**
 * Sesión de temporizador en curso o ya resuelta. El fin
 * ([endsAtEpochMs]) se persiste al iniciarla: la sesión solo completa
 * cuando el reloj inyectado alcanza ese instante, aunque la pantalla se
 * apague o el proceso muera (la alarma de respaldo vive en `system/`).
 */
data class TimerSession(
    val id: Long,
    val missionId: Long,
    val startedAtEpochMs: Long,
    val endsAtEpochMs: Long,
    val status: TimerStatus,
    /**
     * Fin en reloj monótono (`Clock.elapsedRealtimeMs` al iniciar + duración)
     * y contador de arranque de ese momento. Con el mismo `bootCount`, la
     * sesión solo completa cuando AMBOS relojes llegan a su fin: adelantar la
     * hora del sistema no basta. Si el dispositivo se reinició (bootCount
     * distinto), manda solo el reloj de pared (límite físico documentado).
     */
    val endsAtElapsedRealtimeMs: Long = 0,
    val bootCount: Int = 0,
)

/**
 * Recordatorio por hora del día, general ([missionId] null) o de una
 * misión. [missionName] es el nombre actual de la misión enlazada, o null
 * si es general o la misión ya no existe.
 */
data class Reminder(
    val id: Long,
    val missionId: Long?,
    val missionName: String?,
    val timeMinutesOfDay: Int,
    val enabled: Boolean,
)

/** Cálculo del próximo disparo de un recordatorio diario. */
object ReminderTimes {

    /**
     * Instante (epoch ms) de la próxima [minutesOfDay] (minutos desde las
     * 00:00) en [zone], estrictamente posterior a [after]: si la hora de hoy
     * ya pasó —o es exactamente ahora— devuelve la de mañana.
     *
     * @throws IllegalArgumentException si `minutesOfDay` no está en 0..1439.
     *         Texto de error en español.
     */
    fun nextTriggerEpochMs(after: Instant, zone: ZoneId, minutesOfDay: Int): Long {
        require(minutesOfDay in 0 until MINUTES_PER_DAY) {
            "La hora del recordatorio debe estar entre las 00:00 y las 23:59 " +
                "(recibido: $minutesOfDay minutos)."
        }
        val timeOfDay = LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)
        var candidateDate = after.atZone(zone).toLocalDate()
        var candidate = LocalDateTime.of(candidateDate, timeOfDay).atZone(zone).toInstant()
        if (!candidate.isAfter(after)) {
            candidateDate = candidateDate.plusDays(1)
            candidate = LocalDateTime.of(candidateDate, timeOfDay).atZone(zone).toInstant()
        }
        return candidate.toEpochMilli()
    }

    private const val MINUTES_PER_DAY: Int = 24 * 60
}

/**
 * Programador de alarmas del dominio (Fase 4). La implementación real
 * (AlarmManager/servicio en primer plano) vive en `system/` (Task 2); en
 * los tests se usa un falso que graba las llamadas. Todos los métodos son
 * idempotentes por naturaleza en la capa real: programar dos veces el
 * mismo id sustituye la alarma anterior, y cancelar algo no programado
 * no hace nada.
 */
interface ReminderScheduler {

    fun scheduleReminder(reminder: Reminder, triggerEpochMs: Long)

    fun cancelReminder(id: Long)

    fun scheduleTimerFinish(sessionId: Long, triggerEpochMs: Long)

    fun cancelTimerFinish(sessionId: Long)

    fun schedulePunishmentWarning(punishmentId: Long, triggerEpochMs: Long)

    fun cancelPunishmentWarning(punishmentId: Long)
}

/**
 * Programador vacío provisional mientras `system/` no aporte el real
 * (Task 2): no programa ninguna alarma. El cableado real lo hará el
 * agente principal en `AppContainer`.
 */
object NoOpReminderScheduler : ReminderScheduler {

    override fun scheduleReminder(reminder: Reminder, triggerEpochMs: Long) = Unit

    override fun cancelReminder(id: Long) = Unit

    override fun scheduleTimerFinish(sessionId: Long, triggerEpochMs: Long) = Unit

    override fun cancelTimerFinish(sessionId: Long) = Unit

    override fun schedulePunishmentWarning(punishmentId: Long, triggerEpochMs: Long) = Unit

    override fun cancelPunishmentWarning(punishmentId: Long) = Unit
}
