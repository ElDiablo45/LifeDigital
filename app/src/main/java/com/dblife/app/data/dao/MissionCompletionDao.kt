package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dblife.app.data.entity.MissionCompletionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MissionCompletionDao {

    @Query("SELECT * FROM mission_completions ORDER BY id ASC")
    fun observeCompletions(): Flow<List<MissionCompletionEntity>>

    /** Todos los completados, para calendario y estadísticas (Fase 5). */
    @Query("SELECT * FROM mission_completions ORDER BY missionId ASC, periodKey ASC")
    suspend fun getCompletions(): List<MissionCompletionEntity>

    @Query("SELECT * FROM mission_completions WHERE missionId = :missionId AND periodKey = :periodKey")
    suspend fun getCompletion(missionId: Long, periodKey: String): MissionCompletionEntity?

    /**
     * Inserta ignorando el conflicto con UNIQUE(missionId, periodKey).
     *
     * Devuelve la fila insertada, o -1 si el UNIQUE ya existía (otra
     * transacción ya creó el progreso de este periodo): en ese caso el
     * llamante NO debe pagar recompensa.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletionIgnore(completion: MissionCompletionEntity): Long

    @Update
    suspend fun updateCompletion(completion: MissionCompletionEntity)
}
