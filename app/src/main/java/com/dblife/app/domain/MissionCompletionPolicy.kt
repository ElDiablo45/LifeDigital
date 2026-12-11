package com.dblife.app.domain

/**
 * Decisión pura e idempotente de sumar progreso a una misión.
 *
 * Semántica:
 * - `delta <= 0` es un error ([IllegalArgumentException]): el progreso
 *   nunca decrece sumando.
 * - `newQty` se recorta al objetivo: `min(targetQty, currentQty + delta)`.
 * - `justCompleted` es true solo si esta llamada cruza el objetivo
 *   (el progreso anterior estaba por debajo y el nuevo lo alcanza).
 * - `coinsAwarded` es la recompensa solo si se acaba de completar en esta
 *   llamada y el periodo aún no había sido recompensado; en cualquier
 *   otro caso es 0 (ninguna recompensa se paga dos veces).
 *
 * La policy decide; la barrera real de idempotencia está en Room
 * (transacción + UNIQUE(missionId, periodKey) + flag `rewarded`).
 */
object MissionCompletionPolicy {

    fun addProgress(
        state: MissionProgressState,
        delta: Int,
        rewardCoins: Int,
    ): CompletionOutcome {
        require(delta > 0) {
            "El incremento de progreso debe ser mayor que cero (recibido: $delta)."
        }

        val newQty = minOf(state.targetQty, state.currentQty + delta)
        val justCompleted = state.currentQty < state.targetQty && newQty >= state.targetQty
        val coinsAwarded = if (justCompleted && !state.alreadyRewarded) rewardCoins else 0

        return CompletionOutcome(
            newQty = newQty,
            justCompleted = justCompleted,
            coinsAwarded = coinsAwarded,
        )
    }
}
