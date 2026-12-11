package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Recordatorio persistido (Fase 4): hora del día en minutos desde las
 * 00:00, general ([missionId] null) o de una misión. El nombre de la
 * misión no se guarda: se resuelve en vivo al emitir el dominio.
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long?,
    val timeMinutesOfDay: Int,
    val enabled: Boolean,
    val createdAtEpochMs: Long,
)
