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

    /** Dado del destino: sustituye reto/plazo conservando el resto de campos. */
    @Query(
        "UPDATE pending_punishments SET punishmentId = :punishmentId, " +
            "punishmentName = :punishmentName WHERE id = :id AND status = 'PENDING'",
    )
    suspend fun updatePunishmentReroll(id: Long, punishmentId: Long?, punishmentName: String): Int

    /** Reloj de arena: suma un día al plazo de un castigo pendiente. */
    @Query(
        "UPDATE pending_punishments SET deadlineEndExclusiveEpochDay = " +
            "deadlineEndExclusiveEpochDay + 1 WHERE id = :id AND status = 'PENDING'",
    )
    suspend fun extendPunishmentDeadline(id: Long): Int

    /** Botas ligeras: marca un castigo pendiente como reducido. */
    @Query("UPDATE pending_punishments SET reduced = 1 WHERE id = :id AND status = 'PENDING'")
    suspend fun markPunishmentReduced(id: Long): Int

    /**
     * Fase 4: marca que el aviso de vencimiento ya se programó en el
     * scheduler (sin consumirlo: `warned` lo sigue poniendo el receiver).
     * Solo la primera vez y solo si sigue pendiente sin avisar.
     */
    @Query(
        "UPDATE pending_punishments SET warningScheduled = 1 WHERE id = :id " +
            "AND status = 'PENDING' AND warningScheduled = 0 AND warned = 0",
    )
    suspend fun markWarningScheduled(id: Long): Int

    /**
     * Fase 4: consume el aviso marcando `warned` (y lo programado). Solo
     * la primera vez y solo si el castigo sigue pendiente: devuelve 1
     * únicamente para quien consume de verdad.
     */
    @Query(
        "UPDATE pending_punishments SET warned = 1, warningScheduled = 1 WHERE id = :id " +
            "AND status = 'PENDING' AND warned = 0",
    )
    suspend fun markPunishmentWarned(id: Long): Int

    /** Cambia el estado de un castigo (DONE/ANNULLED/EXPIRED) con su resolución. */
    @Query(
        "UPDATE pending_punishments SET status = :status, resolvedAtEpochMs = :resolvedAtEpochMs " +
            "WHERE id = :id",
    )
    suspend fun updatePunishmentStatus(id: Long, status: String, resolvedAtEpochMs: Long): Int
}
