package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Registro de una compra (Fase 2). UNIQUE(idempotencyKey): ninguna compra
 * se descuenta ni se entrega dos veces aunque se repita la llamada.
 */
@Entity(
    tableName = "purchase_logs",
    indices = [Index(unique = true, value = ["idempotencyKey"])],
)
data class PurchaseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemKey: String,
    val pricePaid: Int,
    val idempotencyKey: String,
    val purchasedAtEpochMs: Long,
)
