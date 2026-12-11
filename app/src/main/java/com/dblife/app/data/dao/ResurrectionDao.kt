package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.ResurrectionStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ResurrectionDao {

    @Query("SELECT * FROM resurrection_state WHERE id = :id")
    fun observeResurrection(id: Int = ResurrectionStateEntity.RESURRECTION_ID): Flow<ResurrectionStateEntity?>

    @Query("SELECT * FROM resurrection_state WHERE id = :id")
    suspend fun getResurrection(id: Int = ResurrectionStateEntity.RESURRECTION_ID): ResurrectionStateEntity?

    /** Crea o sustituye la fila singleton (usar dentro de una transacción). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResurrection(state: ResurrectionStateEntity)
}
