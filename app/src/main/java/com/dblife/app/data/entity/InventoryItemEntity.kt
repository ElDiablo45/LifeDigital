package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Existencias de un objeto del mercado (Fase 2). Una fila por `itemKey`. */
@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
    @PrimaryKey val itemKey: String,
    val quantity: Int,
    val updatedAtEpochMs: Long,
)
