package com.dblife.app.core

import com.dblife.app.domain.MissionFrequency

/**
 * ÚNICO archivo con los números del juego.
 *
 * Los valores iniciales son provisionales hasta el estudio de economía
 * (docs/ECONOMIA.md, antes de cerrar precios en la Fase 2). Las
 * recompensas por frecuencia NO se editan desde la app: cualquier
 * cambio se hace aquí, en código.
 */
object GameConfig {

    /** Monedas por completar una misión diaria (una sola vez por periodo). */
    const val dailyRewardCoins: Int = 10

    /** Monedas por completar una misión semanal (una sola vez por periodo). */
    const val weeklyRewardCoins: Int = 50

    /** Monedas por completar una misión mensual (una sola vez por periodo). */
    const val monthlyRewardCoins: Int = 200

    /** Máximo de vidas del jugador. */
    const val maxLives: Int = 5

    /** Máximo de castigos pendientes a la vez; alcanzado el límite no se crea un cuarto. */
    const val maxPendingPunishments: Int = 3

    /** Vidas con las que revive el jugador al cumplir la misión de resurrección. */
    const val reviveLives: Int = 3

    /** Precio del escudo (anula un castigo pendiente al usarlo). */
    const val shieldPriceCoins: Int = 40

    /** Precio del frasco de vida (+1 vida o anula un castigo al usarlo). */
    const val lifeFlaskPriceCoins: Int = 60

    /**
     * Anticipación del aviso de castigos a punto de vencer (PLAN §4): se avisa
     * cuando faltan 24 h o menos para el plazo del castigo.
     */
    const val punishmentWarningWindowMs: Long = 86_400_000L

    /** Experiencia (XP) por completar una misión diaria. */
    const val xpDaily: Int = 10

    /** Experiencia (XP) por completar una misión semanal. */
    const val xpWeekly: Int = 30

    /** Experiencia (XP) por completar una misión mensual. */
    const val xpMonthly: Int = 100

    /**
     * Fase 5: puntos porcentuales de bonus de monedas por cada 7 días de
     * racha (7–13 días ⇒ +10 %, 14–20 ⇒ +20 %, …). Provisional, como el resto.
     */
    const val streakBonusStepPercent: Int = 10

    /** Fase 5: bonus máximo de monedas por racha (+50 % desde los 35 días). */
    const val maxStreakBonusPercent: Int = 50

    /** Experiencia (XP) por completar una misión de la frecuencia dada. */
    fun xpForFrequency(frequency: MissionFrequency): Int = when (frequency) {
        MissionFrequency.DAILY -> xpDaily
        MissionFrequency.WEEKLY -> xpWeekly
        MissionFrequency.MONTHLY -> xpMonthly
    }

    /** Recompensa en monedas por completar una misión de la frecuencia dada. */
    fun rewardCoins(frequency: MissionFrequency): Int = when (frequency) {
        MissionFrequency.DAILY -> dailyRewardCoins
        MissionFrequency.WEEKLY -> weeklyRewardCoins
        MissionFrequency.MONTHLY -> monthlyRewardCoins
    }
}
