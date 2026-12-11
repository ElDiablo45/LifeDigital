package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import kotlinx.coroutines.flow.Flow

/** DAOs de castigos Fase 2: lista de retos configurables y castigos generados. */
@Dao
interface PunishmentDao {

    @Query("SELECT * FROM punishment_defs ORDER BY id ASC")
    fun observePunishmentDefs(): Flow<List<PunishmentDefEntity>>

    @Query("SELECT * FROM punishment_defs ORDER BY id ASC")
    suspend fun getPunishmentDefs(): List<PunishmentDefEntity>

    @Query("SELECT * FROM punishment_defs WHERE id = :id")
    suspend fun getPunishmentDef(id: Long): PunishmentDefEntity?

    /** Inserta un reto y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPunishmentDef(def: PunishmentDefEntity): Long

    @Query("DELETE FROM punishment_defs WHERE id = :id")
    suspend fun deletePunishmentDef(id: Long): Int

    /** Solo los pendientes, por plazo más próximo (y orden de generación). */
    @Query(
        "SELECT * FROM pending_punishments WHERE status = 'PENDING' " +
            "ORDER BY deadlineEndExclusiveEpochDay ASC, id ASC",
    )
    fun observePendingPunishments(): Flow<List<PendingPunishmentEntity>>

    @Query(
        "SELECT * FROM pending_punishments WHERE status = 'PENDING' " +
            "ORDER BY deadlineEndExclusiveEpochDay ASC, id ASC",
    )
    suspend fun getPendingPunishments(): List<PendingPunishmentEntity>

    @Query("SELECT * FROM pending_punishments WHERE id = :id")
    suspend fun getPendingPunishment(id: Long): PendingPunishmentEntity?

    @Query("SELECT COUNT(*) FROM pending_punishments WHERE status = 'PENDING'")
    suspend fun countPendingPunishments(): Int

    /** Inserta un castigo generado y devuelve el id generado. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPendingPunishment(punishment: PendingPunishmentEntity): Long

    /** Cambia el estado de un castigo (DONE/ANNULLED/EXPIRED) con su resolución. */
    @Query(
        "UPDATE pending_punishments SET status = :status, resolvedAtEpochMs = :resolvedAtEpochMs " +
            "WHERE id = :id",
    )
    suspend fun updatePunishmentStatus(id: Long, status: String, resolvedAtEpochMs: Long): Int
}
