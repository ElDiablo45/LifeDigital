package com.dblife.app.domain

import kotlinx.coroutines.flow.Flow

/**
 * Contrato de juego que consume la UI (Inicio en la Fase 1).
 *
 * Implementación Room en `data/repository/RoomGameRepository`.
 * Todos los periodos se calculan con el `Clock` inyectado en la
 * implementación, nunca con el reloj del sistema.
 */
interface GameRepository {

    /** Jugador actual. Emite el jugador por defecto si aún no existe fila. */
    val player: Flow<Player>

    /** Misiones con el progreso del periodo actual según el reloj inyectado. */
    val missions: Flow<List<MissionProgress>>

    /**
     * Crea una misión manual (Fase 1: `verifyType = MANUAL`).
     *
     * @return id de la misión creada.
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`
     *         o si `targetQty < 1`. Textos de error en español.
     */
    suspend fun createMission(
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
    ): Long

    /**
     * Suma progreso a una misión en su periodo actual, de forma idempotente:
     * la recompensa del periodo solo se paga la primera vez que se cruza
     * el objetivo, dentro de la misma transacción que persiste el progreso.
     *
     * @throws IllegalArgumentException si `delta <= 0` o la misión no existe.
     */
    suspend fun addProgress(missionId: Long, delta: Int): CompletionOutcome
}
