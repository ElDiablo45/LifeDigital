package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dblife.app.data.entity.ShopItemDefEntity
import kotlinx.coroutines.flow.Flow

/** DAO de los objetos propios de tienda (BD v10; incluye borrados dormidos). */
@Dao
interface ShopItemDefDao {

    /** Todos (también borrados) en orden de creación; `rowid` desempata la misma ms. */
    @Query("SELECT * FROM shop_item_defs ORDER BY createdAtEpochMs ASC, rowid ASC")
    fun observeShopItemDefs(): Flow<List<ShopItemDefEntity>>

    @Query("SELECT * FROM shop_item_defs ORDER BY createdAtEpochMs ASC, rowid ASC")
    suspend fun getShopItemDefs(): List<ShopItemDefEntity>

    @Query("SELECT * FROM shop_item_defs WHERE `key` = :key")
    suspend fun getShopItemDef(key: String): ShopItemDefEntity?

    /** Inserta un objeto propio y devuelve su fila (la clave ya viene fijada). */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShopItemDef(def: ShopItemDefEntity): Long

    @Update
    suspend fun updateShopItemDef(def: ShopItemDefEntity)
}
