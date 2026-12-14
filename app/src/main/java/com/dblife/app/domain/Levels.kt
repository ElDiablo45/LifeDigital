package com.dblife.app.domain

import com.dblife.app.core.GameConfig
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Curva de niveles: la experiencia necesaria para subir de nivel `n` a
 * `n + 1` es `100 * n^1,5` redondeada, y los umbrales son acumulados:
 * el nivel 2 se alcanza con 100 XP, el 3 con 100 + 283 = 383, el 4 con
 * 383 + 520 = 903, etc. Función pura: sin reloj ni estado.
 */
object Levels {

    /** Nivel que corresponde a la experiencia total acumulada dada. */
    fun levelForTotalXp(totalXp: Int): Int {
        if (totalXp <= 0) return 1
        var level = 1
        var accumulated = 0
        while (true) {
            val neededForNext = (100 * level.toDouble().pow(1.5)).roundToInt()
            if (totalXp < accumulated + neededForNext) return level
            accumulated += neededForNext
            level++
        }
    }

    /**
     * Bonus de monedas por racha (Fase 5): un paso por cada 7 días
     * consecutivos perfectos, con tope. Es decir,
     * `min(maxStreakBonusPercent, (streakDays / 7) * streakBonusStepPercent)`:
     * 0–6 días ⇒ 0 %, 7 ⇒ 10 %, 35 o más ⇒ 50 %. Una racha negativa (no
     * debería ocurrir) no da bonus negativo. Solo afecta a las monedas:
     * el XP de completar una misión NO se multiplica por la racha.
     */
    fun streakBonusPercent(streakDays: Int): Int {
        if (streakDays <= 0) return 0
        val steps = streakDays / STREAK_DAYS_PER_BONUS_STEP
        return min(GameConfig.maxStreakBonusPercent, steps * GameConfig.streakBonusStepPercent)
    }

    /** Días de racha por cada paso del bonus de monedas. */
    private const val STREAK_DAYS_PER_BONUS_STEP: Int = 7
}
