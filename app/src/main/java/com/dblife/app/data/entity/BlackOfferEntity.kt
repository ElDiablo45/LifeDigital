package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Oferta diaria del mercado negro (Fase 3). UNIQUE(dateKey): una sola oferta
 * al día, determinista por fecha, y con foto del capricho (nombre, icono y
 * precio) al generarla para que no cambie aunque se edite la configuración.
 */
@Entity(
    tableName = "black_offers",
    indices = [Index(unique = true, value = ["dateKey"])],
)
data class BlackOfferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val blackItemId: Long,
    val itemName: String,
    val iconKey: String,
    val priceCoins: Int,
    val createdAtEpochMs: Long,
)
