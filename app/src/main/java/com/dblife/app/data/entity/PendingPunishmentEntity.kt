package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Castigo generado por fallar un periodo (Fase 2).
 *
 * Guarda foto del nombre de la misión y del reto (`missionName`,
 * `punishmentName`): aunque luego se edite o borre la misión o el reto,
 * el castigo ya generado conserva su título. El plazo se guarda como día
 * epoch (`deadlineEndExclusiveEpochDay`), sin conversores.
 */
@Entity(tableName = "pending_punishments")
data class PendingPunishmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val punishmentId: Long?,
    val missionName: String,
    val punishmentName: String,
    val sourceFrequency: String,
    val sourcePeriodKey: String,
    val deadlineEndExclusiveEpochDay: Long,
    val status: String,
    val generatedAtEpochMs: Long,
    val resolvedAtEpochMs: Long? = null,
)
