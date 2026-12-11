package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.EffectStateEntity
import kotlinx.coroutines.flow.Flow

/** Estado singleton de efectos del mercado (rediseño de la BD v4). */
@Dao
interface EffectStateDao {

    @Query("SELECT * FROM effect_state WHERE id = :id")
    fun observeEffects(id: Int = EffectStateEntity.EFFECTS_ID): Flow<EffectStateEntity?>

    @Query("SELECT * FROM effect_state WHERE id = :id")
    suspend fun getEffects(id: Int = EffectStateEntity.EFFECTS_ID): EffectStateEntity?

    /** Crea o sustituye la fila singleton (usar dentro de una transacción). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEffects(effects: EffectStateEntity)
}
