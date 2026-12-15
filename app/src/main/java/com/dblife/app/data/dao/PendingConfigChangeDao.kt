package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.PendingConfigChangeEntity

@Dao
interface PendingConfigChangeDao {

    /** Inserta un borrador programado (día de edición) y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChange(change: PendingConfigChangeEntity): Long

    /** Borradores cuya aplicación ya llegó, en el orden en que se hicieron. */
    @Query(
        "SELECT * FROM pending_config_changes WHERE applyEpochDay <= :todayEpochDay ORDER BY id ASC",
    )
    suspend fun getDueChanges(todayEpochDay: Long): List<PendingConfigChangeEntity>

    @Query("DELETE FROM pending_config_changes WHERE id = :id")
    suspend fun deleteChange(id: Long): Int
}
