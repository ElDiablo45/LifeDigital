package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.PurchaseLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseLogDao {

    /**
     * Registra la compra ignorando el conflicto con UNIQUE(idempotencyKey).
     * Devuelve la fila insertada, o -1 si esa clave ya existía: en ese caso
     * la compra NO debe aplicarse (ni descuento ni inventario).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPurchaseIgnore(purchase: PurchaseLogEntity): Long

    /** Todas las compras, para contar las de la semana ISO actual por objeto. */
    @Query("SELECT * FROM purchase_logs ORDER BY id ASC")
    fun observePurchases(): Flow<List<PurchaseLogEntity>>

    /** Compras de un objeto (para aplicar su límite semanal dentro de la tx). */
    @Query("SELECT * FROM purchase_logs WHERE itemKey = :itemKey ORDER BY id ASC")
    suspend fun getPurchasesByItem(itemKey: String): List<PurchaseLogEntity>

    /** ¿Ya hay una compra registrada con esta clave de idempotencia? (mercado negro). */
    @Query("SELECT COUNT(*) FROM purchase_logs WHERE idempotencyKey = :idempotencyKey")
    suspend fun countByIdempotencyKey(idempotencyKey: String): Int
}
