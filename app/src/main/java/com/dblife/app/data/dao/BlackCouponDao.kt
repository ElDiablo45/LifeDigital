package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.BlackCouponEntity
import kotlinx.coroutines.flow.Flow

/** DAO de los vales del mercado negro (Fase 3). */
@Dao
interface BlackCouponDao {

    /** Vales en orden inverso de compra (los más recientes, primero). */
    @Query("SELECT * FROM black_coupons ORDER BY purchasedAtEpochMs DESC, id DESC")
    fun observeCoupons(): Flow<List<BlackCouponEntity>>

    /** Vales de un capricho (sirve para contar compras del periodo actual). */
    @Query("SELECT * FROM black_coupons WHERE blackItemId = :blackItemId")
    suspend fun getCouponsByItem(blackItemId: Long): List<BlackCouponEntity>

    @Query("SELECT * FROM black_coupons WHERE id = :id")
    suspend fun getCoupon(id: Long): BlackCouponEntity?

    /**
     * Inserta el vale de una compra y devuelve su id. UNIQUE(offerId) con
     * ABORT: si la oferta ya dejó un vale, la excepción revierte toda la
     * compra (sin descuento ni registro duplicados).
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCoupon(coupon: BlackCouponEntity): Long

    /**
     * Marca el vale como disfrutado SOLO si seguía pendiente: devuelve las
     * filas afectadas (0 = no existía o ya estaba disfrutado; no se toca la
     * marca anterior).
     */
    @Query(
        "UPDATE black_coupons SET enjoyedAtEpochMs = :enjoyedAtEpochMs " +
            "WHERE id = :id AND enjoyedAtEpochMs IS NULL",
    )
    suspend fun markEnjoyedIfPending(id: Long, enjoyedAtEpochMs: Long): Int
}
