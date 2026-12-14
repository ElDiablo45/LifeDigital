package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.PlayerStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {

    @Query("SELECT * FROM player_state WHERE id = :id")
    fun observePlayer(id: Int = PlayerStateEntity.PLAYER_ID): Flow<PlayerStateEntity?>

    @Query("SELECT * FROM player_state WHERE id = :id")
    suspend fun getPlayer(id: Int = PlayerStateEntity.PLAYER_ID): PlayerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayer(player: PlayerStateEntity)

    /** Suma monedas al jugador de forma atómica (usar dentro de una transacción). */
    @Query("UPDATE player_state SET coins = coins + :amount WHERE id = :id")
    suspend fun addCoins(id: Int, amount: Int): Int

    /**
     * Gasta monedas solo si hay saldo y el jugador tiene vidas (mercado
     * cerrado a 0 vidas). Devuelve las filas afectadas: 0 = no gastó nada.
     * Usar dentro de una transacción.
     */
    @Query(
        "UPDATE player_state SET coins = coins - :price " +
            "WHERE id = :id AND coins >= :price AND lives > 0",
    )
    suspend fun spendCoins(id: Int, price: Int): Int

    /** Quita 1 vida sin bajar de 0 (usar dentro de una transacción). */
    @Query(
        "UPDATE player_state SET lives = CASE WHEN lives > 0 THEN lives - 1 ELSE 0 END " +
            "WHERE id = :id",
    )
    suspend fun loseLife(id: Int): Int

    /** Suma 1 vida sin superar el máximo (usar dentro de una transacción). */
    @Query("UPDATE player_state SET lives = MIN(lives + 1, :maxLives) WHERE id = :id")
    suspend fun gainLife(id: Int, maxLives: Int): Int

    /** Fija las vidas (resurrección) (usar dentro de una transacción). */
    @Query("UPDATE player_state SET lives = :lives WHERE id = :id")
    suspend fun setLives(id: Int, lives: Int): Int

    /** Suma XP y fija el nivel recalculado en la misma operación (dentro de tx). */
    @Query("UPDATE player_state SET xp = xp + :amount, level = :level WHERE id = :id")
    suspend fun addXpAndLevel(id: Int, amount: Int, level: Int): Int

    /** Fija los días de racha tras liquidar los días cerrados (dentro de tx). */
    @Query("UPDATE player_state SET streakDays = :streakDays WHERE id = :id")
    suspend fun setStreakDays(id: Int, streakDays: Int): Int

    /** Marca la configuración inicial como terminada (usar dentro de una transacción). */
    @Query("UPDATE player_state SET setupCompleted = 1 WHERE id = :id")
    suspend fun markSetupCompleted(id: Int): Int

    /** Fija el nombre del jugador ya recortado y validado (dentro de tx). */
    @Query("UPDATE player_state SET displayName = :displayName WHERE id = :id")
    suspend fun setDisplayName(id: Int, displayName: String): Int
}
