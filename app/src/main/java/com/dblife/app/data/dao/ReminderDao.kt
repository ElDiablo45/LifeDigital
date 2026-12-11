package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

/** DAO de recordatorios (Fase 4). */
@Dao
interface ReminderDao {

    /** Por hora del día; dentro de la misma hora, los más antiguos primero. */
    @Query("SELECT * FROM reminders ORDER BY timeMinutesOfDay ASC, id ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminder(id: Long): ReminderEntity?

    /** Inserta un recordatorio y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long): Int

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun setReminderEnabled(id: Long, enabled: Boolean): Int
}
