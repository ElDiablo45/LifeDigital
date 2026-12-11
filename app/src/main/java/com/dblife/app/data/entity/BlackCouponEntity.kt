package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Vale de una compra del mercado negro (Fase 3): foto del capricho comprado
 * hasta marcarlo disfrutado (`enjoyedAtEpochMs == null` = pendiente; no
 * caduca). UNIQUE(offerId): una oferta solo puede dejar un vale, así que ni
 * siquiera una repetición con otra clave de compra duplicaría el vale.
 * `purchaseLogId` enlaza con el registro idempotente en `purchase_logs`.
 */
@Entity(
    tableName = "black_coupons",
    indices = [Index(unique = true, value = ["offerId"])],
)
data class BlackCouponEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val offerId: Long,
    val purchaseLogId: Long,
    val blackItemId: Long,
    val itemName: String,
    val iconKey: String,
    val priceCoins: Int,
    val purchasedAtEpochMs: Long,
    val enjoyedAtEpochMs: Long? = null,
)
