package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Oferta diaria del mercado negro (Fase 3). UNIQUE(dateKey): una sola oferta
 * al día, determinista por fecha, y con foto del capricho (nombre, icono,
 * precio y tipo de límite) al generarla para que no cambie aunque se edite
 * o se borre el capricho: la compra se rige por esta foto.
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
    /** Foto del límite al generar la oferta: nombre del enum de dominio. */
    val limitType: String,
    val createdAtEpochMs: Long,
)
