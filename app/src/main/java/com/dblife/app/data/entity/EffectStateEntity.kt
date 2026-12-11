package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila singleton de los efectos de objetos del mercado (rediseño, BD v4):
 * boost de XP del café, paraguas armado, reserva de camping y semilla
 * plantada con sus días perfectos seguidos. Siempre `id = 1`.
 */
@Entity(tableName = "effect_state")
data class EffectStateEntity(
    @PrimaryKey val id: Int = EFFECTS_ID,
    val xpBoostUntilEpochMs: Long? = null,
    val umbrellaArmed: Boolean = false,
    val campingRestEpochDay: Long? = null,
    val seedPlantedEpochDay: Long? = null,
    val seedPerfectDays: Int = 0,
) {
    companion object {
        const val EFFECTS_ID: Int = 1
    }
}
