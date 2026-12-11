package com.dblife.app.data.entity

import androidx.room.ColumnInfo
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
    /**
     * Fase 2: la configuración inicial ya terminó. El `defaultValue` SQL es
     * imprescindible para que la migración 1→2 (`DEFAULT 0`) coincida con
     * el esquema que Room espera.
     */
    @ColumnInfo(defaultValue = "0") val setupCompleted: Boolean = false,
) {
    companion object {
        const val PLAYER_ID: Int = 1
    }
}
