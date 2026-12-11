package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import com.dblife.app.data.entity.PurchaseLogEntity

@Dao
interface PurchaseLogDao {

    /**
     * Registra la compra ignorando el conflicto con UNIQUE(idempotencyKey).
     * Devuelve la fila insertada, o -1 si esa clave ya existía: en ese caso
     * la compra NO debe aplicarse (ni descuento ni inventario).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPurchaseIgnore(purchase: PurchaseLogEntity): Long
}
