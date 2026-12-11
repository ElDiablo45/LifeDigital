package com.dblife.app.domain

/** Frecuencia/periodo de una misión. La clave de periodo se genera con [Periods]. */
enum class MissionFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
}

/** Cómo se verifica el cumplimiento de una misión. En la Fase 1 solo se crean MANUAL. */
enum class VerifyType {
    MANUAL,
    TIMER,
    HEALTH_CONNECT,
}

/** Definición de una misión creada por el usuario. */
data class Mission(
    val id: Long,
    val name: String,
    val iconKey: String,
    val frequency: MissionFrequency,
    val targetQty: Int,
    val verifyType: VerifyType,
    val createdAtEpochMs: Long,
)

/** Estado del jugador (fila singleton en Room, id = 1). */
data class Player(
    val coins: Int,
    val xp: Int,
    val level: Int,
    val lives: Int,
    val streakDays: Int,
)

/** Misión del periodo actual junto con su progreso en ese periodo. */
data class MissionProgress(
    val mission: Mission,
    val periodKey: String,
    val currentQty: Int,
) {
    val completed: Boolean
        get() = currentQty >= mission.targetQty
}

/**
 * Estado mínimo que necesita [MissionCompletionPolicy] para decidir,
 * de forma pura e idempotente, si sumar progreso paga recompensa.
 */
data class MissionProgressState(
    val missionId: Long,
    val periodKey: String,
    val targetQty: Int,
    val currentQty: Int,
    val alreadyRewarded: Boolean,
)

/** Resultado de sumar progreso a una misión en un periodo. */
data class CompletionOutcome(
    val newQty: Int,
    val justCompleted: Boolean,
    val coinsAwarded: Int,
)
