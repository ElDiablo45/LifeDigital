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
}
