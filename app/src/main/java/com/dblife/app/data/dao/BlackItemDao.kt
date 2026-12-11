package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dblife.app.data.entity.BlackItemDefEntity
import kotlinx.coroutines.flow.Flow

/** DAO de los caprichos configurables del mercado negro (Fase 3). */
@Dao
interface BlackItemDao {

    @Query("SELECT * FROM black_item_defs ORDER BY id ASC")
    fun observeBlackItems(): Flow<List<BlackItemDefEntity>>

    @Query("SELECT * FROM black_item_defs ORDER BY id ASC")
    suspend fun getBlackItems(): List<BlackItemDefEntity>

    @Query("SELECT * FROM black_item_defs WHERE id = :id")
    suspend fun getBlackItem(id: Long): BlackItemDefEntity?

    /** Inserta un capricho y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBlackItem(def: BlackItemDefEntity): Long

    @Update
    suspend fun updateBlackItem(def: BlackItemDefEntity)

    @Query("DELETE FROM black_item_defs WHERE id = :id")
    suspend fun deleteBlackItem(id: Long): Int
}
