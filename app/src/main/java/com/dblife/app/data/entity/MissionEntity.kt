package com.dblife.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Definición de misión persistida.
 *
 * `frequency` y `verifyType` se guardan como el `name` del enum de dominio
 * (DAILY/WEEKLY/MONTHLY y MANUAL/TIMER/HEALTH_CONNECT).
 */
@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val frequency: String,
    val verifyType: String,
    val targetQty: Int,
    val createdAtEpochMs: Long,
    /** Fase 2: reto castigo enlazado a esta misión (null = el primero de la lista). */
    val punishmentId: Long? = null,
    /**
     * Fase 4: duración en minutos para misiones TIMER. `defaultValue` SQL
     * para que la migración 4→5 (`DEFAULT 0`) coincida con el esquema que
     * Room espera en las BD migradas.
     */
    @ColumnInfo(defaultValue = "0") val timerMinutes: Int = 0,
    /**
     * Fase 4: tipo de salud de las misiones HEALTH_CONNECT (STEPS/EXERCISE,
     * el `name` del enum de dominio). Última columna, como `timerMinutes`.
     */
    @ColumnInfo(defaultValue = "'STEPS'") val healthKind: String = "STEPS",
)
