package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Progreso (y recompensa ya pagada) de una misión en un periodo.
 *
 * UNIQUE(missionId, periodKey) es la barrera anti-doble-aplicación de Room:
 * como mucho una fila —y por tanto una recompensa— por misión y periodo.
 */
@Entity(
    tableName = "mission_completions",
    indices = [Index(unique = true, value = ["missionId", "periodKey"])],
)
data class MissionCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val periodKey: String,
    val qty: Int,
    val rewarded: Boolean,
    val updatedAtEpochMs: Long,
)
