package com.dblife.app.data.repository

import androidx.room.withTransaction
import com.dblife.app.core.Clock
import com.dblife.app.core.GameConfig
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.entity.MissionCompletionEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.domain.CompletionOutcome
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.MissionCompletionPolicy
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.MissionProgressState
import com.dblife.app.domain.Periods
import com.dblife.app.domain.Player
import com.dblife.app.domain.VerifyType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Repositorio Room del juego.
 *
 * Idempotencia: [addProgress] se ejecuta en UNA transacción Room. La policy
 * pura ([MissionCompletionPolicy]) decide si hay premio; UNIQUE(missionId,
 * periodKey) + INSERT IGNORE y el flag `rewarded` son la barrera real en
 * disco. Las monedas solo se suman si [CompletionOutcome.coinsAwarded] > 0,
 * en la misma transacción que persiste el progreso.
 *
 * Todos los periodos y marcas de tiempo salen del [Clock] inyectado.
 */
class RoomGameRepository(
    private val database: AppDatabase,
    private val clock: Clock,
) : GameRepository {

    private val playerDao = database.playerDao()
    private val missionDao = database.missionDao()
    private val completionDao = database.missionCompletionDao()

    override val player: Flow<Player> = playerDao
        .observePlayer()
        .map { entity -> entity?.toDomain() ?: defaultPlayer() }

    override val missions: Flow<List<MissionProgress>> = combine(
        missionDao.observeMissions(),
        completionDao.observeCompletions(),
    ) { missionEntities, completions ->
        val today = clock.today()
        missionEntities.map { entity ->
            val mission = entity.toDomain()
            val periodKey = Periods.periodKey(today, mission.frequency)
            val currentQty = completions
                .firstOrNull { it.missionId == mission.id && it.periodKey == periodKey }
                ?.qty ?: 0
            MissionProgress(
                mission = mission,
                periodKey = periodKey,
                currentQty = currentQty,
            )
        }
    }

    override suspend fun createMission(
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre de la misión no puede estar vacío."
        }
        require(targetQty >= 1) {
            "El objetivo de la misión debe ser al menos 1 (recibido: $targetQty)."
        }

        return missionDao.insertMission(
            MissionEntity(
                name = trimmedName,
                iconKey = iconKey,
                frequency = frequency.name,
                verifyType = VerifyType.MANUAL.name,
                targetQty = targetQty,
                createdAtEpochMs = clock.now().toEpochMilli(),
            ),
        )
    }

    override suspend fun addProgress(missionId: Long, delta: Int): CompletionOutcome {
        return database.withTransaction {
            val missionEntity = missionDao.getMission(missionId)
                ?: throw IllegalArgumentException(
                    "No existe una misión con id $missionId.",
                )
            val mission = missionEntity.toDomain()
            val periodKey = Periods.periodKey(clock.today(), mission.frequency)

            val existing = completionDao.getCompletion(missionId, periodKey)
            val state = MissionProgressState(
                missionId = mission.id,
                periodKey = periodKey,
                targetQty = mission.targetQty,
                currentQty = existing?.qty ?: 0,
                alreadyRewarded = existing?.rewarded ?: false,
            )

            // Decisión pura: lanza IllegalArgumentException si delta <= 0,
            // antes de escribir nada (la transacción no ha persistido aún).
            val outcome = MissionCompletionPolicy.addProgress(
                state = state,
                delta = delta,
                rewardCoins = GameConfig.rewardCoins(mission.frequency),
            )

            ensurePlayer()

            if (existing == null) {
                val insertedRowId = completionDao.insertCompletionIgnore(
                    MissionCompletionEntity(
                        missionId = mission.id,
                        periodKey = periodKey,
                        qty = outcome.newQty,
                        rewarded = outcome.coinsAwarded > 0,
                        updatedAtEpochMs = clock.now().toEpochMilli(),
                    ),
                )
                if (insertedRowId == -1L) {
                    // UNIQUE(missionId, periodKey) ya existía (carrera con otra
                    // transacción): no se paga nada dos veces. Se devuelve el
                    // qty persistido por quien ganó la carrera.
                    val persistedQty = completionDao
                        .getCompletion(missionId, periodKey)
                        ?.qty ?: outcome.newQty
                    return@withTransaction CompletionOutcome(
                        newQty = persistedQty,
                        justCompleted = false,
                        coinsAwarded = 0,
                    )
                }
            } else {
                completionDao.updateCompletion(
                    existing.copy(
                        qty = outcome.newQty,
                        rewarded = existing.rewarded || outcome.coinsAwarded > 0,
                        updatedAtEpochMs = clock.now().toEpochMilli(),
                    ),
                )
            }

            // SOLO si hay premio se suman monedas, en esta misma transacción.
            if (outcome.coinsAwarded > 0) {
                playerDao.addCoins(PlayerStateEntity.PLAYER_ID, outcome.coinsAwarded)
            }

            outcome
        }
    }

    /**
     * Asegura la fila singleton del jugador con los valores por defecto.
     * Llamar dentro de una transacción: si una operación posterior falla,
     * se revierte también esta inserción.
     */
    private suspend fun ensurePlayer() {
        if (playerDao.getPlayer() == null) {
            playerDao.insertPlayer(
                PlayerStateEntity(
                    id = PlayerStateEntity.PLAYER_ID,
                    coins = DEFAULT_COINS,
                    xp = DEFAULT_XP,
                    level = DEFAULT_LEVEL,
                    lives = GameConfig.maxLives,
                    streakDays = DEFAULT_STREAK_DAYS,
                ),
            )
        }
    }

    private fun defaultPlayer(): Player = Player(
        coins = DEFAULT_COINS,
        xp = DEFAULT_XP,
        level = DEFAULT_LEVEL,
        lives = GameConfig.maxLives,
        streakDays = DEFAULT_STREAK_DAYS,
    )

    private companion object {
        const val DEFAULT_COINS: Int = 0
        const val DEFAULT_XP: Int = 0
        const val DEFAULT_LEVEL: Int = 1
        const val DEFAULT_STREAK_DAYS: Int = 0
    }
}
