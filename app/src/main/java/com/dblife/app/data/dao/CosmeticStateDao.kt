package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.CosmeticStateEntity
import kotlinx.coroutines.flow.Flow

/** Estado singleton de la personalización equipada (Fase 5, BD v6). */
@Dao
interface CosmeticStateDao {

    @Query("SELECT * FROM cosmetic_state WHERE id = :id")
    fun observeCosmetics(id: Int = CosmeticStateEntity.COSMETIC_ID): Flow<CosmeticStateEntity?>

    @Query("SELECT * FROM cosmetic_state WHERE id = :id")
    suspend fun getCosmetics(id: Int = CosmeticStateEntity.COSMETIC_ID): CosmeticStateEntity?

    /** Crea o sustituye la fila singleton (usar dentro de una transacción). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCosmetics(cosmetics: CosmeticStateEntity)
}
