package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.TimerSessionEntity
import kotlinx.coroutines.flow.Flow

/** DAO de sesiones de temporizador (Fase 4). */
@Dao
interface TimerSessionDao {

    /** RUNNING primero; dentro de cada grupo, las más recientes primero. */
    @Query(
        "SELECT * FROM timer_sessions " +
            "ORDER BY (CASE WHEN status = 'RUNNING' THEN 0 ELSE 1 END) ASC, " +
            "startedAtEpochMs DESC, id DESC",
    )
    fun observeSessions(): Flow<List<TimerSessionEntity>>

    @Query("SELECT * FROM timer_sessions WHERE id = :sessionId")
    suspend fun getSession(sessionId: Long): TimerSessionEntity?

    @Query(
        "SELECT * FROM timer_sessions WHERE missionId = :missionId AND status = 'RUNNING' " +
            "ORDER BY startedAtEpochMs DESC, id DESC LIMIT 1",
    )
    suspend fun getRunningSessionForMission(missionId: Long): TimerSessionEntity?

    /** Inserta una sesión y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: TimerSessionEntity): Long

    /**
     * Transición atómica RUNNING → [status] (COMPLETED/CANCELLED).
     * Devuelve 1 solo si esta llamada hizo la transición: quien la gana es
     * el único que puede sumar progreso o cancelar la alarma.
     */
    @Query(
        "UPDATE timer_sessions SET status = :status WHERE id = :sessionId AND status = 'RUNNING'",
    )
    suspend fun updateStatusIfRunning(sessionId: Long, status: String): Int

    /** Todas las sesiones en curso (para barridos de huérfanas y reprogramación). */
    @Query("SELECT * FROM timer_sessions WHERE status = 'RUNNING'")
    suspend fun getRunningSessions(): List<TimerSessionEntity>

    /** Cancela en bloque las sesiones en curso de una misión (borrado/tipo). */
    @Query(
        "UPDATE timer_sessions SET status = 'CANCELLED' " +
            "WHERE missionId = :missionId AND status = 'RUNNING'",
    )
    suspend fun cancelRunningForMission(missionId: Long): Int
}
