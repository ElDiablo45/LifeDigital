package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Objeto propio de tienda configurable por el usuario (tabla nueva en v10).
 * `key` es `custom_<uuid>`; `limitType`/`rarity`/`effectType` guardan el
 * nombre del enum de dominio. Borrar es soft delete (`deleted = 1`): sale de
 * la Tienda pero las copias en Inventario siguen resolviendo su efecto.
 * Los de serie no se siembran aquí (viven en el catálogo de dominio).
 */
@Entity(tableName = "shop_item_defs")
data class ShopItemDefEntity(
    @PrimaryKey val key: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val limitType: String,
    val limitCount: Int,
    val rarity: String,
    val iconKey: String,
    val effectType: String,
    val deleted: Boolean = false,
    val createdAtEpochMs: Long,
)
