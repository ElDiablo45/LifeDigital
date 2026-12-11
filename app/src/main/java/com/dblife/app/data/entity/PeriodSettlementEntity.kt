package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Liquidación de un periodo de una misión (Fase 2).
 *
 * UNIQUE(missionId, periodKey) es la barrera de idempotencia: el castigo
 * (o la pérdida de vida si ya venció) solo se genera cuando esta inserción
 * es nueva; repetir la liquidación no aplica nada dos veces.
 */
@Entity(
    tableName = "period_settlements",
    indices = [Index(unique = true, value = ["missionId", "periodKey"])],
)
data class PeriodSettlementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val periodKey: String,
    val settledAtEpochMs: Long,
)
