package com.dblife.app.data.repository

import androidx.room.withTransaction
import com.dblife.app.core.Clock
import com.dblife.app.core.GameConfig
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.entity.BlackCouponEntity
import com.dblife.app.data.entity.BlackItemDefEntity
import com.dblife.app.data.entity.BlackOfferEntity
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.MissionCompletionEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PendingConfigChangeEntity
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PeriodSettlementEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import com.dblife.app.data.entity.PurchaseLogEntity
import com.dblife.app.data.entity.ResurrectionStateEntity
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackItemDef
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.CompletionOutcome
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.InventoryItem
import com.dblife.app.domain.MissionCompletionPolicy
import com.dblife.app.domain.MissionCreateResult
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.MissionProgressState
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Periods
import com.dblife.app.domain.Player
import com.dblife.app.domain.PunishmentDef
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.VerifyType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.math.BigInteger
import java.security.MessageDigest
import java.util.UUID

/**
 * Repositorio Room del juego (Fases 1, 2 y 3).
 *
 * Idempotencia: cada mutación corre en UNA transacción Room y empieza
 * liquidando los periodos vencidos ([settleElapsedPeriods], en su propia
 * transacción para que sus efectos persistan aunque la mutación luego se
 * rechace, p. ej. por el gating de lunes). Las barreras en disco son los
 * UNIQUE de Room: (missionId, periodKey) en progreso y en liquidaciones, e
 * idempotencyKey en compras. En el mercado negro (Fase 3) se suman
 * UNIQUE(dateKey) en ofertas y UNIQUE(offerId) en vales, más la clave
 * determinista `black-offer-<offerId>` en `purchase_logs`.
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
    private val punishmentDao = database.punishmentDao()
    private val settlementDao = database.periodSettlementDao()
    private val inventoryDao = database.inventoryDao()
    private val purchaseLogDao = database.purchaseLogDao()
    private val resurrectionDao = database.resurrectionDao()
    private val pendingChangeDao = database.pendingConfigChangeDao()
    private val blackItemDao = database.blackItemDao()
    private val blackOfferDao = database.blackOfferDao()
    private val blackCouponDao = database.blackCouponDao()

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

    override val punishments: Flow<List<PendingPunishment>> = punishmentDao
        .observePendingPunishments()
        .map { entities -> entities.map { it.toDomain() } }

    override val punishmentDefs: Flow<List<PunishmentDef>> = punishmentDao
        .observePunishmentDefs()
        .map { entities -> entities.map { it.toDomain() } }

    override val inventory: Flow<List<InventoryItem>> = inventoryDao
        .observeInventory()
        .map { entities ->
            entities.filter { it.quantity > 0 }.map { it.toDomain() }
        }

    override val resurrection: Flow<ResurrectionMission> = resurrectionDao
        .observeResurrection()
        .map { entity -> entity?.toDomain() ?: defaultResurrection() }

    override val blackItemDefs: Flow<List<BlackItemDef>> = blackItemDao
        .observeBlackItems()
        .map { entities -> entities.map { it.toDomain() } }

    override val blackOffer: Flow<BlackOffer?> = blackOfferDao
        .observeOffers()
        .map { entities ->
            val dateKey = Periods.periodKey(clock.today(), MissionFrequency.DAILY)
            entities.firstOrNull { it.dateKey == dateKey }?.toDomain()
        }

    override val blackCoupons: Flow<List<BlackCoupon>> = blackCouponDao
        .observeCoupons()
        .map { entities -> entities.map { it.toDomain() } }

    // ------------------------------------------------------------------
    // Liquidación de periodos
    // ------------------------------------------------------------------

    override suspend fun settleElapsedPeriods() {
        database.withTransaction { settleInternal() }
    }

    /**
     * Debe llamarse DENTRO de una transacción. Orden (decidido en el plan):
     * (a) aplicar borradores vencidos, (b) expirar castigos cuyo plazo llegó
     * (−1 vida cada uno), (c) liquidar periodos cerrados de cada misión.
     */
    private suspend fun settleInternal() {
        ensurePlayer()
        val today = clock.today()
        val todayEpochDay = today.toEpochDay()
        val nowMs = clock.now().toEpochMilli()

        // (a) Borradores del lunes cuyo martes ya llegó.
        for (change in pendingChangeDao.getDueChanges(todayEpochDay)) {
            applyChange(change, nowMs)
            pendingChangeDao.deleteChange(change.id)
        }

        // (b) Castigos pendientes con el plazo finiquitado: −1 vida, una vez
        // (al cambiar a EXPIRED dejan de ser pendientes y no se repiten).
        for (pending in punishmentDao.getPendingPunishments()) {
            if (pending.deadlineEndExclusiveEpochDay <= todayEpochDay) {
                punishmentDao.updatePunishmentStatus(
                    id = pending.id,
                    status = PunishmentStatus.EXPIRED.name,
                    resolvedAtEpochMs = nowMs,
                )
                playerDao.loseLife(PlayerStateEntity.PLAYER_ID)
            }
        }

        // (c) Periodos cerrados sin completar: se liquidan una sola vez por
        // misión y periodo; solo la inserción nueva puede generar castigo.
        val punishmentDefs = punishmentDao.getPunishmentDefs()
        var pendingCount = punishmentDao.countPendingPunishments()
        for (missionEntity in missionDao.getMissions()) {
            val mission = missionEntity.toDomain()
            val createdDate = Instant.ofEpochMilli(missionEntity.createdAtEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            val closedStarts = Periods.completePeriodStarts(createdDate, today, mission.frequency)
            for (start in closedStarts) {
                val periodKey = Periods.periodKey(start, mission.frequency)
                val insertedId = settlementDao.insertSettlementIgnore(
                    PeriodSettlementEntity(
                        missionId = mission.id,
                        periodKey = periodKey,
                        settledAtEpochMs = nowMs,
                    ),
                )
                if (insertedId == -1L) continue // ya liquidado antes: nada dos veces

                val completion = completionDao.getCompletion(mission.id, periodKey)
                val completed = completion != null && completion.qty >= mission.targetQty
                if (completed) continue

                val deadline = Periods.deadlineEndExclusive(start, mission.frequency)
                val chosenDef = punishmentDefs.firstOrNull { it.id == mission.punishmentId }
                    ?: punishmentDefs.firstOrNull()
                val punishmentName = chosenDef?.name ?: DEFAULT_PUNISHMENT_NAME

                if (deadline.toEpochDay() <= todayEpochDay) {
                    // El plazo ya venció de tanto como lleva fuera: nace
                    // expirado, resta la vida y no ocupa hueco de pendientes.
                    punishmentDao.insertPendingPunishment(
                        PendingPunishmentEntity(
                            missionId = mission.id,
                            punishmentId = chosenDef?.id,
                            missionName = mission.name,
                            punishmentName = punishmentName,
                            sourceFrequency = mission.frequency.name,
                            sourcePeriodKey = periodKey,
                            deadlineEndExclusiveEpochDay = deadline.toEpochDay(),
                            status = PunishmentStatus.EXPIRED.name,
                            generatedAtEpochMs = nowMs,
                            resolvedAtEpochMs = nowMs,
                        ),
                    )
                    playerDao.loseLife(PlayerStateEntity.PLAYER_ID)
                } else if (pendingCount < GameConfig.maxPendingPunishments) {
                    punishmentDao.insertPendingPunishment(
                        PendingPunishmentEntity(
                            missionId = mission.id,
                            punishmentId = chosenDef?.id,
                            missionName = mission.name,
                            punishmentName = punishmentName,
                            sourceFrequency = mission.frequency.name,
                            sourcePeriodKey = periodKey,
                            deadlineEndExclusiveEpochDay = deadline.toEpochDay(),
                            status = PunishmentStatus.PENDING.name,
                            generatedAtEpochMs = nowMs,
                        ),
                    )
                    pendingCount++
                }
                // Con el máximo de 3 pendientes el fallo queda registrado en
                // la liquidación, pero no se crea un cuarto castigo.
            }
        }
    }

    // ------------------------------------------------------------------
    // Misiones y progreso
    // ------------------------------------------------------------------

    override suspend fun createMission(
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long?,
    ): MissionCreateResult {
        val trimmedName = requireMissionName(name)
        require(targetQty >= 1) {
            "El objetivo de la misión debe ser al menos 1 (recibido: $targetQty)."
        }
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val id = missionDao.insertMission(
                        MissionEntity(
                            name = trimmedName,
                            iconKey = iconKey,
                            frequency = frequency.name,
                            verifyType = VerifyType.MANUAL.name,
                            targetQty = targetQty,
                            createdAtEpochMs = clock.now().toEpochMilli(),
                            punishmentId = punishmentId,
                        ),
                    )
                    MissionCreateResult(missionId = id, scheduledTuesday = false)
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(missionChange(
                        kind = PendingConfigChangeEntity.KIND_CREATE_MISSION,
                        name = trimmedName,
                        iconKey = iconKey,
                        frequency = frequency,
                        targetQty = targetQty,
                        punishmentId = punishmentId,
                    ))
                    MissionCreateResult(missionId = null, scheduledTuesday = true)
                }
            }
        }
    }

    override suspend fun updateMission(
        id: Long,
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long?,
    ): ChangeScheduling {
        val trimmedName = requireMissionName(name)
        require(targetQty >= 1) {
            "El objetivo de la misión debe ser al menos 1 (recibido: $targetQty)."
        }
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val existing = missionDao.getMission(id)
                        ?: throw IllegalArgumentException("No existe una misión con id $id.")
                    missionDao.updateMission(
                        existing.copy(
                            name = trimmedName,
                            iconKey = iconKey,
                            frequency = frequency.name,
                            targetQty = targetQty,
                            punishmentId = punishmentId,
                        ),
                    )
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(missionChange(
                        kind = PendingConfigChangeEntity.KIND_UPDATE_MISSION,
                        missionId = id,
                        name = trimmedName,
                        iconKey = iconKey,
                        frequency = frequency,
                        targetQty = targetQty,
                        punishmentId = punishmentId,
                    ))
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    override suspend fun deleteMission(id: Long): ChangeScheduling {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    if (missionDao.getMission(id) == null) {
                        throw IllegalArgumentException("No existe una misión con id $id.")
                    }
                    missionDao.deleteMission(id)
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(missionChange(
                        kind = PendingConfigChangeEntity.KIND_DELETE_MISSION,
                        missionId = id,
                    ))
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    override suspend fun addProgress(missionId: Long, delta: Int): CompletionOutcome {
        settleElapsedPeriods()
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

    // ------------------------------------------------------------------
    // Castigos
    // ------------------------------------------------------------------

    override suspend fun addPunishment(name: String): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre del reto castigo no puede estar vacío."
        }
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> punishmentDao.insertPunishmentDef(
                    PunishmentDefEntity(
                        name = trimmedName,
                        createdAtEpochMs = clock.now().toEpochMilli(),
                    ),
                )
                // Programado: el id real se asigna al aplicar el martes.
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        PendingConfigChangeEntity(
                            kind = PendingConfigChangeEntity.KIND_ADD_PUNISHMENT,
                            name = trimmedName,
                            applyEpochDay = applyEpochDay(),
                            createdAtEpochMs = clock.now().toEpochMilli(),
                        ),
                    )
                    -1L
                }
            }
        }
    }

    override suspend fun deletePunishment(id: Long): ChangeScheduling {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    punishmentDao.deletePunishmentDef(id)
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        PendingConfigChangeEntity(
                            kind = PendingConfigChangeEntity.KIND_DELETE_PUNISHMENT,
                            punishmentId = id,
                            applyEpochDay = applyEpochDay(),
                            createdAtEpochMs = clock.now().toEpochMilli(),
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    override suspend fun completePunishment(id: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            val pending = punishmentDao.getPendingPunishment(id) ?: return@withTransaction false
            if (pending.status != PunishmentStatus.PENDING.name) return@withTransaction false
            punishmentDao.updatePunishmentStatus(
                id = id,
                status = PunishmentStatus.DONE.name,
                resolvedAtEpochMs = clock.now().toEpochMilli(),
            )
            true
        }
    }

    // ------------------------------------------------------------------
    // Mercado e inventario
    // ------------------------------------------------------------------

    override suspend fun buyItem(itemKey: String): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            if (player.lives <= 0) return@withTransaction false // mercados cerrados
            val item = ShopCatalog.item(itemKey) ?: return@withTransaction false
            if (player.coins < item.priceCoins) return@withTransaction false

            val nowMs = clock.now().toEpochMilli()
            // El registro idempotente va primero: si la clave ya existía no
            // se descuenta ni se entrega nada (la transacción no ha tocado
            // monedas ni inventario todavía).
            val insertedId = purchaseLogDao.insertPurchaseIgnore(
                PurchaseLogEntity(
                    itemKey = item.key,
                    pricePaid = item.priceCoins,
                    idempotencyKey = UUID.randomUUID().toString(),
                    purchasedAtEpochMs = nowMs,
                ),
            )
            if (insertedId == -1L) return@withTransaction false

            val spentRows = playerDao.spendCoins(
                id = PlayerStateEntity.PLAYER_ID,
                price = item.priceCoins,
            )
            if (spentRows == 0) {
                // No debería ocurrir tras las comprobaciones de arriba; si
                // ocurriera, la excepción revierte también el registro.
                throw IllegalStateException("No se pudieron descontar las monedas de la compra.")
            }
            changeInventory(item.key, delta = 1, nowMs = nowMs)
            true
        }
    }

    override suspend fun useShieldOnPunishment(punishmentId: Long): Boolean =
        useItemOnPunishment(ShopCatalog.SHIELD, punishmentId)

    override suspend fun useLifeFlaskOnPunishment(punishmentId: Long): Boolean =
        useItemOnPunishment(ShopCatalog.LIFE_FLASK, punishmentId)

    override suspend fun useLifeFlaskForLife(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            // De 1 a (máx − 1) vidas: a 0 no resucita; a 5 no consume el frasco.
            if (player.lives <= 0 || player.lives >= GameConfig.maxLives) {
                return@withTransaction false
            }
            val nowMs = clock.now().toEpochMilli()
            if (!consumeInventoryItem(ShopCatalog.LIFE_FLASK, nowMs)) {
                return@withTransaction false
            }
            playerDao.gainLife(PlayerStateEntity.PLAYER_ID, GameConfig.maxLives)
            true
        }
    }

    /** Anula un castigo pendiente consumiendo 1 unidad del objeto. Dentro de transacción del llamante. */
    private suspend fun useItemOnPunishment(itemKey: String, punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val pending = punishmentDao.getPendingPunishment(punishmentId)
                ?: return@withTransaction false
            if (pending.status != PunishmentStatus.PENDING.name) return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
            punishmentDao.updatePunishmentStatus(
                id = punishmentId,
                status = PunishmentStatus.ANNULLED.name,
                resolvedAtEpochMs = nowMs,
            )
            true
        }
    }

    /** Consume 1 unidad si hay stock; dentro de la transacción del llamante. */
    private suspend fun consumeInventoryItem(itemKey: String, nowMs: Long): Boolean {
        val current = inventoryDao.getInventoryItem(itemKey) ?: return false
        if (current.quantity <= 0) return false
        changeInventory(itemKey, delta = -1, nowMs = nowMs)
        return true
    }

    /** Ajusta las existencias de un objeto; dentro de la transacción del llamante. */
    private suspend fun changeInventory(itemKey: String, delta: Int, nowMs: Long) {
        val current = inventoryDao.getInventoryItem(itemKey)
        val newQuantity = ((current?.quantity ?: 0) + delta).coerceAtLeast(0)
        inventoryDao.upsertInventoryItem(
            InventoryItemEntity(
                itemKey = itemKey,
                quantity = newQuantity,
                updatedAtEpochMs = nowMs,
            ),
        )
    }

    // ------------------------------------------------------------------
    // Mercado negro (Fase 3)
    // ------------------------------------------------------------------

    override suspend fun ensureTodayBlackOffer(): BlackOffer? {
        settleElapsedPeriods()
        return database.withTransaction { ensureTodayBlackOfferInternal() }
    }

    /**
     * Devuelve la oferta de hoy si ya existe; si no, la genera entre los
     * caprichos elegibles con la selección determinista por fecha y la
     * persiste con foto. Sin elegibles no escribe ninguna fila.
     * Debe llamarse dentro de una transacción.
     */
    private suspend fun ensureTodayBlackOfferInternal(): BlackOffer? {
        val today = clock.today()
        val dateKey = Periods.periodKey(today, MissionFrequency.DAILY)
        blackOfferDao.getOfferByDateKey(dateKey)?.let { return it.toDomain() }

        val eligible = eligibleBlackItems(today)
        if (eligible.isEmpty()) return null

        val chosen = eligible[deterministicOfferIndex(dateKey, eligible.map { it.id })]
        // IGNORE por UNIQUE(dateKey): si otra transacción la generó antes,
        // la nuestra no la pisa; se devuelve la que quedó en disco.
        blackOfferDao.insertOfferIgnore(
            BlackOfferEntity(
                dateKey = dateKey,
                blackItemId = chosen.id,
                itemName = chosen.name,
                iconKey = chosen.iconKey,
                priceCoins = chosen.priceCoins,
                createdAtEpochMs = clock.now().toEpochMilli(),
            ),
        )
        return blackOfferDao.getOfferByDateKey(dateKey)?.toDomain()
    }

    /** Caprichos cuyo límite del periodo actual (1 según su tipo) no está alcanzado, por id. */
    private suspend fun eligibleBlackItems(today: LocalDate): List<BlackItemDefEntity> =
        blackItemDao.getBlackItems().filter { def ->
            countPurchasesInCurrentPeriod(
                blackItemId = def.id,
                limitType = BlackLimitType.valueOf(def.limitType),
                today = today,
            ) < BLACK_ITEM_LIMIT
        }

    /**
     * Compras de un capricho en el periodo actual según su límite (semana ISO
     * o mes). Se cuentan los vales por su fecha de compra: los vales nunca se
     * borran, ni siquiera al disfrutarlos o borrar el capricho.
     */
    private suspend fun countPurchasesInCurrentPeriod(
        blackItemId: Long,
        limitType: BlackLimitType,
        today: LocalDate,
    ): Int {
        val frequency = limitType.toMissionFrequency()
        val currentPeriodKey = Periods.periodKey(today, frequency)
        return blackCouponDao.getCouponsByItem(blackItemId).count { coupon ->
            val purchasedDate = Instant.ofEpochMilli(coupon.purchasedAtEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            Periods.periodKey(purchasedDate, frequency) == currentPeriodKey
        }
    }

    /**
     * Índice determinista de la oferta del día: SHA-256 de
     * `dateKey + ':' + ids elegibles ordenados unidos por ','`, módulo n.
     * Misma fecha y mismo conjunto elegible ⇒ mismo capricho, siempre.
     */
    private fun deterministicOfferIndex(dateKey: String, eligibleIds: List<Long>): Int {
        require(eligibleIds.isNotEmpty()) { "Sin caprichos elegibles no hay oferta." }
        val seed = dateKey + ":" + eligibleIds.joinToString(",")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray(Charsets.UTF_8))
        val number = BigInteger(1, digest.copyOf(SHA256_PREFIX_BYTES))
        return number.mod(BigInteger.valueOf(eligibleIds.size.toLong())).toInt()
    }

    override suspend fun buyBlackOffer(offerId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            if (player.lives <= 0) return@withTransaction false // mercados cerrados

            val today = clock.today()
            val dateKey = Periods.periodKey(today, MissionFrequency.DAILY)
            val offer = blackOfferDao.getOffer(offerId) ?: return@withTransaction false
            if (offer.dateKey != dateKey) return@withTransaction false // solo la de hoy

            // Clave determinista por oferta: repetir la compra choca con el
            // registro ya hecho y no descuenta ni entrega otro vale.
            val idempotencyKey = blackOfferIdempotencyKey(offerId)
            if (purchaseLogDao.countByIdempotencyKey(idempotencyKey) > 0) {
                return@withTransaction false
            }

            // El capricho ya no existe (borrado tras generar la oferta foto):
            // no se puede comprar algo que ya no está en el catálogo.
            val def = blackItemDao.getBlackItem(offer.blackItemId)
                ?: return@withTransaction false

            // Límite re-comprobado dentro de la transacción, por si la oferta
            // se generó antes de comprar este capricho en el periodo.
            val limitType = BlackLimitType.valueOf(def.limitType)
            if (countPurchasesInCurrentPeriod(offer.blackItemId, limitType, today) >= BLACK_ITEM_LIMIT) {
                return@withTransaction false
            }
            if (player.coins < offer.priceCoins) return@withTransaction false

            val nowMs = clock.now().toEpochMilli()
            val purchaseLogId = purchaseLogDao.insertPurchaseIgnore(
                PurchaseLogEntity(
                    itemKey = "black_item_" + offer.blackItemId,
                    pricePaid = offer.priceCoins,
                    idempotencyKey = idempotencyKey,
                    purchasedAtEpochMs = nowMs,
                ),
            )
            // Carrera con otra transacción que compró la misma oferta: el
            // registro UNIQUE ya existía, no se descuenta ni se da vale.
            if (purchaseLogId == -1L) return@withTransaction false

            // Descuento atómico (también exige vidas > 0 y saldo en la query).
            val spentRows = playerDao.spendCoins(
                id = PlayerStateEntity.PLAYER_ID,
                price = offer.priceCoins,
            )
            if (spentRows == 0) {
                // No debería ocurrir tras las comprobaciones de arriba; si
                // ocurriera, la excepción revierte también el registro.
                throw IllegalStateException("No se pudieron descontar las monedas de la compra.")
            }

            // UNIQUE(offerId) con ABORT: como mucho un vale por oferta. Si
            // saltara, la excepción revierte descuento y registro.
            blackCouponDao.insertCoupon(
                BlackCouponEntity(
                    offerId = offer.id,
                    purchaseLogId = purchaseLogId,
                    blackItemId = offer.blackItemId,
                    itemName = offer.itemName,
                    iconKey = offer.iconKey,
                    priceCoins = offer.priceCoins,
                    purchasedAtEpochMs = nowMs,
                    enjoyedAtEpochMs = null,
                ),
            )
            true
        }
    }

    /** Clave idempotente estable de la compra de una oferta del mercado negro. */
    private fun blackOfferIdempotencyKey(offerId: Long): String = "black-offer-$offerId"

    override suspend fun markCouponEnjoyed(couponId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            // La query solo marca si seguía pendiente: repetir devuelve 0
            // filas y no mueve la fecha de disfrutado ya registrada.
            blackCouponDao.markEnjoyedIfPending(
                id = couponId,
                enjoyedAtEpochMs = clock.now().toEpochMilli(),
            ) == 1
        }
    }

    override suspend fun addBlackItem(
        name: String,
        iconKey: String,
        priceCoins: Int,
        limitType: BlackLimitType,
    ): Long {
        val trimmedName = requireBlackItemName(name)
        requireBlackItemPrice(priceCoins)
        val normalizedIconKey = normalizeBlackIconKey(iconKey)
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> blackItemDao.insertBlackItem(
                    BlackItemDefEntity(
                        name = trimmedName,
                        iconKey = normalizedIconKey,
                        priceCoins = priceCoins,
                        limitType = limitType.name,
                        createdAtEpochMs = clock.now().toEpochMilli(),
                    ),
                )
                // Programado: el id real se asigna al aplicar el martes.
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        blackItemChange(
                            kind = PendingConfigChangeEntity.KIND_ADD_BLACK_ITEM,
                            name = trimmedName,
                            iconKey = normalizedIconKey,
                            priceCoins = priceCoins,
                            limitType = limitType,
                        ),
                    )
                    -1L
                }
            }
        }
    }

    override suspend fun updateBlackItem(
        id: Long,
        name: String,
        iconKey: String,
        priceCoins: Int,
        limitType: BlackLimitType,
    ): ChangeScheduling {
        val trimmedName = requireBlackItemName(name)
        requireBlackItemPrice(priceCoins)
        val normalizedIconKey = normalizeBlackIconKey(iconKey)
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val existing = blackItemDao.getBlackItem(id)
                        ?: throw IllegalArgumentException("No existe un capricho con id $id.")
                    blackItemDao.updateBlackItem(
                        existing.copy(
                            name = trimmedName,
                            iconKey = normalizedIconKey,
                            priceCoins = priceCoins,
                            limitType = limitType.name,
                        ),
                    )
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        blackItemChange(
                            kind = PendingConfigChangeEntity.KIND_UPDATE_BLACK_ITEM,
                            blackItemId = id,
                            name = trimmedName,
                            iconKey = normalizedIconKey,
                            priceCoins = priceCoins,
                            limitType = limitType,
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    override suspend fun deleteBlackItem(id: Long): ChangeScheduling {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    // Como con los retos: borrar lo que ya no está no es error.
                    // Los vales y ofertas ya generados conservan su foto.
                    blackItemDao.deleteBlackItem(id)
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        blackItemChange(
                            kind = PendingConfigChangeEntity.KIND_DELETE_BLACK_ITEM,
                            blackItemId = id,
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    private fun requireBlackItemName(name: String): String {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre del capricho no puede estar vacío."
        }
        return trimmedName
    }

    private fun requireBlackItemPrice(priceCoins: Int) {
        require(priceCoins >= 1) {
            "El precio del capricho debe ser al menos 1 moneda (recibido: $priceCoins)."
        }
    }

    /**
     * Icono del catálogo conocido (mismas claves estables que el catálogo de
     * la UI) o la estrella por defecto, como en las misiones desconocidas.
     */
    private fun normalizeBlackIconKey(iconKey: String): String {
        val key = iconKey.trim()
        return if (key in KNOWN_BLACK_ICON_KEYS) key else DEFAULT_BLACK_ICON_KEY
    }

    private fun blackItemChange(
        kind: String,
        blackItemId: Long? = null,
        name: String? = null,
        iconKey: String? = null,
        priceCoins: Int? = null,
        limitType: BlackLimitType? = null,
    ): PendingConfigChangeEntity = PendingConfigChangeEntity(
        kind = kind,
        name = name,
        iconKey = iconKey,
        applyEpochDay = applyEpochDay(),
        createdAtEpochMs = clock.now().toEpochMilli(),
        blackItemId = blackItemId,
        priceCoins = priceCoins,
        limitType = limitType?.name,
    )

    // ------------------------------------------------------------------
    // Resurrección
    // ------------------------------------------------------------------

    override suspend fun addResurrectionProgress(delta: Int): CompletionOutcome {
        require(delta > 0) {
            "El incremento de progreso debe ser mayor que cero (recibido: $delta)."
        }
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            if (player.lives > 0) {
                throw IllegalStateException(
                    "La misión de resurrección solo se puede cumplir cuando tienes 0 vidas.",
                )
            }
            val nowMs = clock.now().toEpochMilli()
            val state = ensureResurrection()
            val newQty = minOf(state.targetQty, state.currentQty + delta)
            // B1: si el objetivo se bajó por debajo del progreso ya hecho
            // (currentQty >= targetQty al guardar la config), sumar progreso
            // también debe completar: si no, el jugador queda a 0 vidas sin salida.
            val justCompleted = newQty >= state.targetQty
            if (justCompleted) {
                playerDao.setLives(PlayerStateEntity.PLAYER_ID, GameConfig.reviveLives)
                // El progreso vuelve a 0: queda listo para la próxima vez.
                resurrectionDao.upsertResurrection(
                    state.copy(currentQty = 0, updatedAtEpochMs = nowMs),
                )
                resurrectionOutcome(newQty = 0, justCompleted = true)
            } else {
                resurrectionDao.upsertResurrection(
                    state.copy(currentQty = newQty, updatedAtEpochMs = nowMs),
                )
                resurrectionOutcome(newQty = newQty, justCompleted = false)
            }
        }
    }

    override suspend fun saveResurrectionConfig(
        name: String,
        iconKey: String,
        targetQty: Int,
    ): ChangeScheduling {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre de la misión de resurrección no puede estar vacío."
        }
        require(targetQty >= 1) {
            "El objetivo de la misión de resurrección debe ser al menos 1 (recibido: $targetQty)."
        }
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val current = ensureResurrection()
                    resurrectionDao.upsertResurrection(
                        current.copy(
                            name = trimmedName,
                            iconKey = iconKey,
                            targetQty = targetQty,
                            updatedAtEpochMs = clock.now().toEpochMilli(),
                        ),
                    )
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        PendingConfigChangeEntity(
                            kind = PendingConfigChangeEntity.KIND_SAVE_RESURRECTION,
                            name = trimmedName,
                            iconKey = iconKey,
                            targetQty = targetQty,
                            applyEpochDay = applyEpochDay(),
                            createdAtEpochMs = clock.now().toEpochMilli(),
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Setup y gating de edición
    // ------------------------------------------------------------------

    override suspend fun completeInitialSetup() {
        settleElapsedPeriods()
        database.withTransaction {
            ensurePlayer()
            playerDao.markSetupCompleted(PlayerStateEntity.PLAYER_ID)
        }
    }

    /**
     * Decide cuándo se aplica una edición. Sin setup: inmediato. Con setup:
     * solo el lunes, programado para el martes (mañana, `hoy + 1`). Otro
     * día tras el setup: error en español para que la UI lo muestre.
     */
    private fun schedulingFor(player: PlayerStateEntity): ChangeScheduling {
        if (!player.setupCompleted) return ChangeScheduling.APPLIED_IMMEDIATELY
        if (clock.today().dayOfWeek == DayOfWeek.MONDAY) return ChangeScheduling.SCHEDULED_TUESDAY
        throw IllegalStateException(
            "Solo el lunes puedes crear, editar o borrar misiones, retos, caprichos y la misión " +
                "de resurrección; lo que guardes el lunes se aplicará el martes a las 00:00.",
        )
    }

    /** Día epoch de aplicación de un borrador hecho hoy (lunes → martes). */
    private fun applyEpochDay(): Long = clock.today().plusDays(1).toEpochDay()

    /** Periodo de misión equivalente al límite de un capricho (semana ISO / mes). */
    private fun BlackLimitType.toMissionFrequency(): MissionFrequency = when (this) {
        BlackLimitType.WEEKLY -> MissionFrequency.WEEKLY
        BlackLimitType.MONTHLY -> MissionFrequency.MONTHLY
    }

    private fun requireMissionName(name: String): String {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre de la misión no puede estar vacío."
        }
        return trimmedName
    }

    private fun missionChange(
        kind: String,
        missionId: Long? = null,
        name: String? = null,
        iconKey: String? = null,
        frequency: MissionFrequency? = null,
        targetQty: Int? = null,
        punishmentId: Long? = null,
    ): PendingConfigChangeEntity = PendingConfigChangeEntity(
        kind = kind,
        missionId = missionId,
        name = name,
        iconKey = iconKey,
        frequency = frequency?.name,
        targetQty = targetQty,
        punishmentId = punishmentId,
        applyEpochDay = applyEpochDay(),
        createdAtEpochMs = clock.now().toEpochMilli(),
    )

    /** Aplica un borrador vencido; dentro de la transacción de [settleInternal]. */
    private suspend fun applyChange(change: PendingConfigChangeEntity, nowMs: Long) {
        when (change.kind) {
            PendingConfigChangeEntity.KIND_CREATE_MISSION -> {
                val name = change.name ?: return
                val iconKey = change.iconKey ?: return
                val frequency = change.frequency ?: return
                val targetQty = change.targetQty ?: return
                missionDao.insertMission(
                    MissionEntity(
                        name = name,
                        iconKey = iconKey,
                        frequency = frequency,
                        verifyType = VerifyType.MANUAL.name,
                        targetQty = targetQty,
                        createdAtEpochMs = nowMs,
                        punishmentId = change.punishmentId,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_UPDATE_MISSION -> {
                val missionId = change.missionId ?: return
                val existing = missionDao.getMission(missionId) ?: return
                missionDao.updateMission(
                    existing.copy(
                        name = change.name ?: existing.name,
                        iconKey = change.iconKey ?: existing.iconKey,
                        frequency = change.frequency ?: existing.frequency,
                        targetQty = change.targetQty ?: existing.targetQty,
                        punishmentId = change.punishmentId,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_DELETE_MISSION -> {
                val missionId = change.missionId ?: return
                missionDao.deleteMission(missionId)
            }
            PendingConfigChangeEntity.KIND_ADD_PUNISHMENT -> {
                val name = change.name ?: return
                punishmentDao.insertPunishmentDef(
                    PunishmentDefEntity(name = name, createdAtEpochMs = nowMs),
                )
            }
            PendingConfigChangeEntity.KIND_DELETE_PUNISHMENT -> {
                val punishmentId = change.punishmentId ?: return
                punishmentDao.deletePunishmentDef(punishmentId)
            }
            PendingConfigChangeEntity.KIND_ADD_BLACK_ITEM -> {
                val name = change.name ?: return
                val iconKey = change.iconKey ?: return
                val priceCoins = change.priceCoins ?: return
                val limitType = change.limitType ?: return
                blackItemDao.insertBlackItem(
                    BlackItemDefEntity(
                        name = name,
                        iconKey = iconKey,
                        priceCoins = priceCoins,
                        limitType = limitType,
                        createdAtEpochMs = nowMs,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_UPDATE_BLACK_ITEM -> {
                val blackItemId = change.blackItemId ?: return
                val existing = blackItemDao.getBlackItem(blackItemId) ?: return
                blackItemDao.updateBlackItem(
                    existing.copy(
                        name = change.name ?: existing.name,
                        iconKey = change.iconKey ?: existing.iconKey,
                        priceCoins = change.priceCoins ?: existing.priceCoins,
                        limitType = change.limitType ?: existing.limitType,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_DELETE_BLACK_ITEM -> {
                val blackItemId = change.blackItemId ?: return
                blackItemDao.deleteBlackItem(blackItemId)
            }
            PendingConfigChangeEntity.KIND_SAVE_RESURRECTION -> {
                val name = change.name ?: return
                val iconKey = change.iconKey ?: return
                val targetQty = change.targetQty ?: return
                val current = ensureResurrection()
                resurrectionDao.upsertResurrection(
                    current.copy(
                        name = name,
                        iconKey = iconKey,
                        targetQty = targetQty,
                        updatedAtEpochMs = nowMs,
                    ),
                )
            }
        }
    }

    /**
     * Asegura la fila singleton del jugador con los valores por defecto.
     * Llamar dentro de una transacción: si una operación posterior falla,
     * se revierte también esta inserción.
     */
    private suspend fun ensurePlayer() {
        if (playerDao.getPlayer() == null) {
            playerDao.insertPlayer(defaultPlayerEntity())
        }
    }

    private fun defaultPlayerEntity(): PlayerStateEntity = PlayerStateEntity(
        id = PlayerStateEntity.PLAYER_ID,
        coins = DEFAULT_COINS,
        xp = DEFAULT_XP,
        level = DEFAULT_LEVEL,
        lives = GameConfig.maxLives,
        streakDays = DEFAULT_STREAK_DAYS,
        setupCompleted = false,
    )

    /** Asegura la fila de resurrección con los valores por defecto y la devuelve. */
    private suspend fun ensureResurrection(): ResurrectionStateEntity {
        resurrectionDao.getResurrection()?.let { return it }
        val created = defaultResurrectionEntity(clock.now().toEpochMilli())
        resurrectionDao.upsertResurrection(created)
        return created
    }

    private fun defaultResurrectionEntity(nowMs: Long): ResurrectionStateEntity =
        ResurrectionStateEntity(
            id = ResurrectionStateEntity.RESURRECTION_ID,
            name = DEFAULT_RESURRECTION_NAME,
            iconKey = DEFAULT_RESURRECTION_ICON,
            verifyType = VerifyType.MANUAL.name,
            targetQty = DEFAULT_RESURRECTION_TARGET_QTY,
            currentQty = 0,
            updatedAtEpochMs = nowMs,
        )

    private fun defaultPlayer(): Player = Player(
        coins = DEFAULT_COINS,
        xp = DEFAULT_XP,
        level = DEFAULT_LEVEL,
        lives = GameConfig.maxLives,
        streakDays = DEFAULT_STREAK_DAYS,
        setupCompleted = false,
    )

    private fun defaultResurrection(): ResurrectionMission = ResurrectionMission(
        name = DEFAULT_RESURRECTION_NAME,
        iconKey = DEFAULT_RESURRECTION_ICON,
        targetQty = DEFAULT_RESURRECTION_TARGET_QTY,
        verifyType = VerifyType.MANUAL,
        currentQty = 0,
    )

    private companion object {
        const val DEFAULT_COINS: Int = 0
        const val DEFAULT_XP: Int = 0
        const val DEFAULT_LEVEL: Int = 1
        const val DEFAULT_STREAK_DAYS: Int = 0
        const val DEFAULT_PUNISHMENT_NAME: String = "Reto sin configurar"
        const val DEFAULT_RESURRECTION_NAME: String = "Misión de resurrección"
        const val DEFAULT_RESURRECTION_ICON: String = "heart"
        const val DEFAULT_RESURRECTION_TARGET_QTY: Int = 1

        /** Límite propio de cada capricho del mercado negro: 1 por periodo. */
        const val BLACK_ITEM_LIMIT: Int = 1

        /** Icono por defecto de un capricho (el desconocido cae a la estrella). */
        const val DEFAULT_BLACK_ICON_KEY: String = "star"

        /**
         * Claves de icono conocidas: las mismas estables del catálogo de la
         * UI (`MissionIconCatalog`). Una clave nueva allí debe añadirse aquí.
         */
        val KNOWN_BLACK_ICON_KEYS: Set<String> = setOf(
            "leaf", "water", "book", "walk", "heart", "star", "sun", "moon",
        )

        /** Bytes del SHA-256 que se usan como semilla (suficiente para módulo n). */
        const val SHA256_PREFIX_BYTES: Int = 8
    }
}
