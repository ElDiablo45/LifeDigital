package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dblife.app.data.entity.MissionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MissionDao {

    @Query("SELECT * FROM missions ORDER BY id ASC")
    fun observeMissions(): Flow<List<MissionEntity>>

    @Query("SELECT * FROM missions ORDER BY id ASC")
    suspend fun getMissions(): List<MissionEntity>

    @Query("SELECT * FROM missions WHERE id = :missionId")
    suspend fun getMission(missionId: Long): MissionEntity?

    /** Inserta y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMission(mission: MissionEntity): Long

    @Update
    suspend fun updateMission(mission: MissionEntity)

    @Query("DELETE FROM missions WHERE id = :missionId")
    suspend fun deleteMission(missionId: Long): Int
}
