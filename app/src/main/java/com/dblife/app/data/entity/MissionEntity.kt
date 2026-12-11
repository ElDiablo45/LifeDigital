package com.dblife.app.data.entity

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
)
