package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Misión de resurrección (Fase 2, fila singleton siempre `id = 1`). */
@Entity(tableName = "resurrection_state")
data class ResurrectionStateEntity(
    @PrimaryKey val id: Int = RESURRECTION_ID,
    val name: String,
    val iconKey: String,
    val verifyType: String,
    val targetQty: Int,
    val currentQty: Int,
    val updatedAtEpochMs: Long,
) {
    companion object {
        const val RESURRECTION_ID: Int = 1
    }
}
