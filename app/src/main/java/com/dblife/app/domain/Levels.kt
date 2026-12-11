package com.dblife.app.domain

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
}
