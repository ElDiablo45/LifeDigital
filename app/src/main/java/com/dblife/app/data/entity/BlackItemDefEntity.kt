package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Capricho configurable del mercado negro (Fase 3, tabla nueva en v3).
 * `limitType` guarda el nombre del enum de dominio (WEEKLY/MONTHLY); el
 * límite propio es siempre 1 en ese periodo. El precio lo fija el usuario.
 */
@Entity(tableName = "black_item_defs")
data class BlackItemDefEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val priceCoins: Int,
    val limitType: String,
    val createdAtEpochMs: Long,
)
