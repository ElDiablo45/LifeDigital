package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Fila singleton del jugador (siempre `id = 1`). */
@Entity(tableName = "player_state")
data class PlayerStateEntity(
    @PrimaryKey val id: Int = PLAYER_ID,
    val coins: Int,
    val xp: Int,
    val level: Int,
    val lives: Int,
    val streakDays: Int,
) {
    companion object {
        const val PLAYER_ID: Int = 1
    }
}
