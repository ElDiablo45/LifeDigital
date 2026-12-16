package com.dblife.app.data.repository

import androidx.room.withTransaction
import com.dblife.app.core.Clock
import com.dblife.app.core.GameConfig
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.entity.AppSettingsEntity
import com.dblife.app.data.entity.BlackCouponEntity
import com.dblife.app.data.entity.BlackItemDefEntity
import com.dblife.app.data.entity.BlackOfferEntity
import com.dblife.app.data.entity.CosmeticStateEntity
import com.dblife.app.data.entity.EffectStateEntity
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.MissionCompletionEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PendingConfigChangeEntity
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PeriodSettlementEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import com.dblife.app.data.entity.PurchaseLogEntity
import com.dblife.app.data.entity.ReminderEntity
import com.dblife.app.data.entity.ResurrectionStateEntity
import com.dblife.app.data.entity.ShopItemDefEntity
import com.dblife.app.data.entity.TimerSessionEntity
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackItemDef
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.CalendarDay
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.CompletionOutcome
import com.dblife.app.domain.CompletionRecord
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticSlot
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.DayKind
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.HealthSample
import com.dblife.app.domain.HealthTotals
import com.dblife.app.domain.InventoryItem
import com.dblife.app.domain.Levels
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionCompletionPolicy
import com.dblife.app.domain.MissionCreateResult
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.MissionProgressState
import com.dblife.app.domain.MissionStatistics
import com.dblife.app.domain.missionStatistics
import com.dblife.app.domain.NoOpHealthDataSource
import com.dblife.app.domain.NoOpReminderScheduler
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Periods
import com.dblife.app.domain.Player
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.PunishmentDef
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ReminderScheduler
import com.dblife.app.domain.ReminderTimes
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopItem
import com.dblife.app.domain.TimerSession
import com.dblife.app.domain.TimerStatus
import com.dblife.app.domain.VerifyType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.math.BigInteger
import java.security.MessageDigest
import java.util.UUID
import kotlin.random.Random

/**
 * Repositorio Room del juego (Fases 1, 2, 3, 4 y 5).
 *
 * Idempotencia: cada mutación corre en UNA transacción Room y empieza
 * liquidando los periodos vencidos ([settleElapsedPeriods], en su propia
 * transacción para que sus efectos persistan aunque la mutación luego se
 * rechace, p. ej. por el gating del día de edición). Las barreras en disco son los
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
    private val healthDataSource: HealthDataSource = NoOpHealthDataSource,
    private val reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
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
    private val effectStateDao = database.effectStateDao()
    private val timerSessionDao = database.timerSessionDao()
    private val reminderDao = database.reminderDao()
    private val cosmeticStateDao = database.cosmeticStateDao()
    private val appSettingsDao = database.appSettingsDao()
    private val shopItemDefDao = database.shopItemDefDao()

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

    override val effects: Flow<PlayerEffects> = effectStateDao
        .observeEffects()
        .map { entity -> entity?.toDomain() ?: PlayerEffects() }

    override val weeklyPurchaseCounts: Flow<Map<String, Int>> = purchaseLogDao
        .observePurchases()
        .map { logs -> countPurchasesByItemInPeriod(logs, MissionFrequency.WEEKLY) }

    override val monthlyPurchaseCounts: Flow<Map<String, Int>> = purchaseLogDao
        .observePurchases()
        .map { logs -> countPurchasesByItemInPeriod(logs, MissionFrequency.MONTHLY) }

    /**
     * Catálogo visible de la Tienda (v10): serie en orden de catálogo y
     * propios no borrados en orden de creación (el DAO ya ordena así).
     */
    override val shopItems: Flow<List<ShopItem>> = shopItemDefDao
        .observeShopItemDefs()
        .map { defs -> ShopCatalog.items + defs.filter { !it.deleted }.map { it.toDomain() } }

    /** Serie + todos los propios (también borrados dormidos), para el Inventario. */
    override val shopItemsIncludingDeleted: Flow<List<ShopItem>> = shopItemDefDao
        .observeShopItemDefs()
        .map { defs -> ShopCatalog.items + defs.map { it.toDomain() } }

    /** Compras por `itemKey` cuyo periodo [frequency] es el actual (reloj inyectado). */
    private fun countPurchasesByItemInPeriod(
        logs: List<PurchaseLogEntity>,
        frequency: MissionFrequency,
    ): Map<String, Int> {
        val currentKey = Periods.periodKey(clock.today(), frequency)
        return logs
            .filter { log ->
                val purchasedDate = Instant.ofEpochMilli(log.purchasedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                Periods.periodKey(purchasedDate, frequency) == currentKey
            }
            .groupBy { it.itemKey }
            .mapValues { entry -> entry.value.size }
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

    override val timerSessions: Flow<List<TimerSession>> = timerSessionDao
        .observeSessions()
        .map { entities -> entities.map { it.toDomain() } }

    override val cosmetics: Flow<CosmeticState> = cosmeticStateDao
        .observeCosmetics()
        .map { entity -> entity?.toDomain() ?: CosmeticState() }

    // Sin fila en `settings` todavía, la ruta del personaje es null.
    override val characterImagePath: Flow<String?> = appSettingsDao
        .observeSettings()
        .map { entity -> entity?.characterImagePath }

    // Sin fila en `settings` todavía, el estado del chequeo es cero.
    override val lastUpdateCheckEpochMs: Flow<Long> = appSettingsDao
        .observeSettings()
        .map { entity -> entity?.lastUpdateCheckEpochMs ?: 0L }

    override val dismissedUpdateVersionCode: Flow<Int> = appSettingsDao
        .observeSettings()
        .map { entity -> entity?.dismissedUpdateVersionCode ?: 0 }

    // Sin fila en `settings` todavía, el día de edición es lunes (1).
    override val editWeekday: Flow<Int> = appSettingsDao
        .observeSettings()
        .map { entity -> entity?.editWeekday ?: 1 }

    override val reminders: Flow<List<Reminder>> = combine(
        reminderDao.observeReminders(),
        missionDao.observeMissions(),
    ) { reminderEntities, missionEntities ->
        reminderEntities.map { entity ->
            val missionName = missionEntities
                .firstOrNull { it.id == entity.missionId }
                ?.name
            entity.toDomain(missionName)
        }
    }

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

        // (a) Borradores cuyo día de aplicación (día siguiente al de edición) ya llegó.
        for (change in pendingChangeDao.getDueChanges(todayEpochDay)) {
            applyChange(change, nowMs)
            pendingChangeDao.deleteChange(change.id)
        }

        // (a2) B2: sesiones RUNNING huérfanas (misión borrada o ya no
        // temporizador tras aplicar borradores): se cancelan para que
        // ningún servicio/alarma quede en bucle sobre ellas.
        for (session in timerSessionDao.getRunningSessions()) {
            val mission = missionDao.getMission(session.missionId)?.toDomain()
            if (mission == null || mission.verifyType != VerifyType.TIMER) {
                if (timerSessionDao.updateStatusIfRunning(
                        session.id,
                        TimerStatus.CANCELLED.name,
                    ) == 1
                ) {
                    reminderScheduler.cancelTimerFinish(session.id)
                }
            }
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
        // Los días diarios recién liquidados se anotan para evaluar después,
        // en orden cronológico, racha/semilla/paraguas/camping (rediseño):
        // un día ya liquidado antes tiene su inserción en -1 y no se reevalúa.
        val playerBeforeSettle = playerDao.getPlayer() ?: defaultPlayerEntity()
        var streakDays = playerBeforeSettle.streakDays
        val effectsBeforeSettle = ensureEffects()
        var effects = effectsBeforeSettle
        val campingDay = effects.campingRestEpochDay
        val protectedDay = effects.protectedEpochDay
        val newlySettledDailyDays = sortedSetOf<LocalDate>()

        val punishmentDefs = punishmentDao.getPunishmentDefs()
        var pendingCount = punishmentDao.countPendingPunishments()
        val missionEntities = missionDao.getMissions()
        for (missionEntity in missionEntities) {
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
                if (mission.frequency == MissionFrequency.DAILY) {
                    newlySettledDailyDays.add(start)
                }

                val completion = completionDao.getCompletion(mission.id, periodKey)
                val completed = completion != null && completion.qty >= mission.targetQty
                if (completed) continue

                // Día de camping o día protegido (v10): las diarias de ese
                // día no generan castigo (se consumen al evaluar el día,
                // más abajo). Solo aplica a diarias, como el camping.
                if (mission.frequency == MissionFrequency.DAILY &&
                    ((campingDay != null && start.toEpochDay() == campingDay) ||
                        (protectedDay != null && start.toEpochDay() == protectedDay))
                ) {
                    continue
                }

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

        // (d) Días diarios recién liquidados, en orden cronológico: racha,
        // semilla, paraguas y camping. Solo se evalúan los días de esta
        // liquidación (los ya liquidados antes no se reevalúan nunca).
        fun createdDateOf(entity: MissionEntity): LocalDate =
            Instant.ofEpochMilli(entity.createdAtEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()

        for (day in newlySettledDailyDays) {
            val epochDay = day.toEpochDay()
            val dailyMissionsThatDay = missionEntities.filter { entity ->
                entity.frequency == MissionFrequency.DAILY.name && !createdDateOf(entity).isAfter(day)
            }
            if (dailyMissionsThatDay.isEmpty()) continue

            val esCamping = effects.campingRestEpochDay == epochDay
            val esProtegido = effects.protectedEpochDay == epochDay
            if (esCamping || esProtegido) {
                // Día de descanso (camping) o protegido (v10): se consume el
                // efecto que toque, la racha se conserva y la semilla hace
                // pausa (ni suma ni se resetea), como en el camping.
                effects = effects.copy(
                    campingRestEpochDay = if (esCamping) null else effects.campingRestEpochDay,
                    protectedEpochDay = if (esProtegido) null else effects.protectedEpochDay,
                )
                continue
            }

            val dayPeriodKey = Periods.periodKey(day, MissionFrequency.DAILY)
            val perfectDay = dailyMissionsThatDay.all { entity ->
                val completion = completionDao.getCompletion(entity.id, dayPeriodKey)
                completion != null && completion.qty >= entity.targetQty
            }

            if (perfectDay) {
                streakDays++
                val plantedDay = effects.seedPlantedEpochDay
                if (plantedDay != null && epochDay > plantedDay) {
                    val newCount = effects.seedPerfectDays + 1
                    if (newCount >= PERFECT_DAYS_FOR_SEED) {
                        changeInventory(ShopCatalog.FLOWER_POT, delta = 1, nowMs = nowMs)
                        effects = effects.copy(seedPlantedEpochDay = null, seedPerfectDays = 0)
                    } else {
                        effects = effects.copy(seedPerfectDays = newCount)
                    }
                }
            } else {
                // El paraguas solo se desarma consumiéndose en este día
                // no perfecto; si no hay paraguas, la racha cae a 0.
                if (effects.umbrellaArmed) {
                    effects = effects.copy(umbrellaArmed = false)
                } else {
                    streakDays = 0
                }
                val plantedDay = effects.seedPlantedEpochDay
                if (plantedDay != null && epochDay > plantedDay) {
                    effects = effects.copy(seedPerfectDays = 0)
                }
            }
        }

        // Reserva de camping cuyo día ya pasó sin diarias que lo liquidaran:
        // se descarta para no bloquear futuras reservas para siempre.
        val restDay = effects.campingRestEpochDay
        if (restDay != null && restDay < todayEpochDay) {
            effects = effects.copy(campingRestEpochDay = null)
        }
        // Igual con un día protegido ya pasado que no tuvo diarias que liquidar.
        val protegidoPasado = effects.protectedEpochDay
        if (protegidoPasado != null && protegidoPasado < todayEpochDay) {
            effects = effects.copy(protectedEpochDay = null)
        }

        if (streakDays != playerBeforeSettle.streakDays) {
            playerDao.setStreakDays(PlayerStateEntity.PLAYER_ID, streakDays)
        }
        if (effects != effectsBeforeSettle) {
            effectStateDao.upsertEffects(effects)
        }

        // (e) Avisos de castigos a punto de vencer (Fase 4), tras expirar y
        // generar: para cada castigo PENDING cuyo aviso aún no se programó,
        // - si faltan ≤ 24 h para su plazo, se programa con trigger
        //   inmediato (ahora) y queda consumido al programar (`warned`);
        // - si falta más, se programa para (plazo − 24 h) sin consumir: el
        //   receiver lo consumirá con `consumePunishmentWarning` al saltar.
        // `warningScheduled` impide duplicar la programación al repetir la
        // liquidación (en la capa real, reprogramar el mismo id sustituiría
        // la alarma igualmente). Las llamadas al scheduler van al final de
        // la transacción de liquidación.
        for (pending in punishmentDao.getPendingPunishments()) {
            if (pending.warned || pending.warningScheduled) continue
            val deadlineMs = LocalDate.ofEpochDay(pending.deadlineEndExclusiveEpochDay)
                .atStartOfDay(zoneId).toInstant().toEpochMilli()
            val triggerMs = deadlineMs - GameConfig.punishmentWarningWindowMs
            if (triggerMs <= nowMs) {
                reminderScheduler.schedulePunishmentWarning(pending.id, nowMs)
                punishmentDao.markPunishmentWarned(pending.id)
            } else {
                reminderScheduler.schedulePunishmentWarning(pending.id, triggerMs)
                punishmentDao.markWarningScheduled(pending.id)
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
        verifyType: VerifyType,
        timerMinutes: Int,
        healthKind: HealthKind,
    ): MissionCreateResult {
        val trimmedName = requireMissionName(name)
        require(targetQty >= 1) {
            "El objetivo de la misión debe ser al menos 1 (recibido: $targetQty)."
        }
        requireTimerMinutes(verifyType, timerMinutes)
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
                            verifyType = verifyType.name,
                            targetQty = targetQty,
                            createdAtEpochMs = clock.now().toEpochMilli(),
                            punishmentId = punishmentId,
                            timerMinutes = timerMinutes,
                            healthKind = healthKind.name,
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
                        verifyType = verifyType,
                        timerMinutes = timerMinutes,
                        healthKind = healthKind,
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
        verifyType: VerifyType,
        timerMinutes: Int,
        healthKind: HealthKind,
    ): ChangeScheduling {
        val trimmedName = requireMissionName(name)
        require(targetQty >= 1) {
            "El objetivo de la misión debe ser al menos 1 (recibido: $targetQty)."
        }
        requireTimerMinutes(verifyType, timerMinutes)
        settleElapsedPeriods()
        val runningBefore = timerSessionDao.getRunningSessions()
            .filter { it.missionId == id }
            .map { it.id }
        val resultado = database.withTransaction {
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
                            verifyType = verifyType.name,
                            targetQty = targetQty,
                            punishmentId = punishmentId,
                            timerMinutes = timerMinutes,
                            healthKind = healthKind.name,
                        ),
                    )
                    // B2: si deja de ser temporizador, sus sesiones mueren.
                    if (verifyType != VerifyType.TIMER) {
                        timerSessionDao.cancelRunningForMission(id)
                    }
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
                        verifyType = verifyType,
                        timerMinutes = timerMinutes,
                        healthKind = healthKind,
                    ))
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
        if (resultado == ChangeScheduling.APPLIED_IMMEDIATELY && verifyType != VerifyType.TIMER) {
            runningBefore.forEach { reminderScheduler.cancelTimerFinish(it) }
        }
        return resultado
    }

    override suspend fun deleteMission(id: Long): ChangeScheduling {
        settleElapsedPeriods()
        val runningBefore = timerSessionDao.getRunningSessions()
            .filter { it.missionId == id }
            .map { it.id }
        val resultado = database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    if (missionDao.getMission(id) == null) {
                        throw IllegalArgumentException("No existe una misión con id $id.")
                    }
                    missionDao.deleteMission(id)
                    // B2: ninguna sesión en curso sobrevive a su misión.
                    timerSessionDao.cancelRunningForMission(id)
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
        if (resultado == ChangeScheduling.APPLIED_IMMEDIATELY) {
            runningBefore.forEach { reminderScheduler.cancelTimerFinish(it) }
        }
        return resultado
    }

    override suspend fun addProgress(missionId: Long, delta: Int): CompletionOutcome {
        settleElapsedPeriods()
        return database.withTransaction {
            val missionEntity = missionDao.getMission(missionId)
                ?: throw IllegalArgumentException(
                    "No existe una misión con id $missionId.",
                )
            val mission = missionEntity.toDomain()
            // Fase 4 (antitrampas): solo las misiones MANUAL se marcan a mano.
            // Las de temporizador solo avanzan al agotarse el tiempo y las de
            // Health Connect solo con datos verificados de la fuente.
            if (mission.verifyType != VerifyType.MANUAL) {
                throw IllegalArgumentException(
                    "Esta misión no se puede marcar a mano: se verifica con " +
                        "temporizador o con Health Connect.",
                )
            }
            val periodKey = Periods.periodKey(clock.today(), mission.frequency)
            persistProgressDelta(mission, periodKey, delta)
        }
    }

    /**
     * Núcleo único de suma de progreso: lo comparten el marcado manual
     * ([addProgress]), el fin del temporizador (+1) y la sincronización de
     * salud (el delta hasta el total verificado). Aplica la política pura
     * [MissionCompletionPolicy], persiste progreso/monedas/XP en la misma
     * transacción del llamante y respeta UNIQUE(missionId, periodKey): la
     * recompensa del periodo se paga una sola vez al cruzar el objetivo.
     * Debe llamarse DENTRO de una transacción Room.
     */
    private suspend fun persistProgressDelta(
        mission: Mission,
        periodKey: String,
        delta: Int,
    ): CompletionOutcome {
        val missionId = mission.id
        val existing = completionDao.getCompletion(missionId, periodKey)
        val state = MissionProgressState(
            missionId = mission.id,
            periodKey = periodKey,
            targetQty = mission.targetQty,
            currentQty = existing?.qty ?: 0,
            alreadyRewarded = existing?.rewarded ?: false,
        )

        ensurePlayer()

        // Fase 5: bonus de racha sobre las MONEDAS, aplicado una sola vez
        // aquí, en el núcleo único que comparten el marcado manual, el fin
        // del temporizador y la sincronización de salud. La racha se lee del
        // jugador dentro de esta misma transacción: la liquidación previa
        // ([settleElapsedPeriods], en su propia transacción) ya la dejó al
        // día. El XP NO se multiplica por la racha (solo el café lo duplica).
        val streakDays = playerDao.getPlayer()?.streakDays ?: DEFAULT_STREAK_DAYS
        val bonusPercent = Levels.streakBonusPercent(streakDays)
        val baseCoins = GameConfig.rewardCoins(mission.frequency)
        val withStreakBonus = baseCoins * (100 + bonusPercent) / 100
        // BD v10: doble de monedas del objeto propio/de serie con efecto
        // DOUBLE_COINS_TODAY, aplicado TRAS el bonus de racha y solo a las
        // monedas (el XP sigue yendo por su lado con el café, más abajo).
        val nowForBoostsMs = clock.now().toEpochMilli()
        val effectsNow = ensureEffects()
        val coinsBoostActive = effectsNow.coinsBoostUntilEpochMs
            ?.let { boostUntil -> nowForBoostsMs < boostUntil } == true
        val rewardCoins = if (coinsBoostActive) withStreakBonus * 2 else withStreakBonus

        // Decisión pura: lanza IllegalArgumentException si delta <= 0,
        // antes de escribir nada (la transacción no ha persistido aún).
        val outcome = MissionCompletionPolicy.addProgress(
            state = state,
            delta = delta,
            rewardCoins = rewardCoins,
        )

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
                return CompletionOutcome(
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

        // XP al completar (rediseño del Mercado): la de la frecuencia,
        // duplicada si el café está activo en este instante, y el nivel
        // recalculado, todo en la misma transacción que monedas/progreso.
        // El café NO multiplica las monedas. La barrera `alreadyRewarded`
        // manda también aquí: si el periodo ya pagó (o quedó con la barrera
        // cerrada, p. ej. COMPLETE_TODAY_NO_REWARD o un sacrificio) y la
        // sync de salud baja el qty y lo vuelve a cruzar, ni monedas ni XP
        // se pagan dos veces.
        val xpAwarded = if (outcome.justCompleted && !state.alreadyRewarded) {
            val nowMs = clock.now().toEpochMilli()
            val coffeeActive = ensureEffects().xpBoostUntilEpochMs
                ?.let { boostUntil -> nowMs < boostUntil } == true
            GameConfig.xpForFrequency(mission.frequency) * if (coffeeActive) 2 else 1
        } else {
            0
        }
        if (xpAwarded > 0) {
            val currentXp = playerDao.getPlayer()?.xp ?: DEFAULT_XP
            val newLevel = Levels.levelForTotalXp(currentXp + xpAwarded)
            playerDao.addXpAndLevel(
                id = PlayerStateEntity.PLAYER_ID,
                amount = xpAwarded,
                level = newLevel,
            )
        }

        return outcome.copy(xpAwarded = xpAwarded)
    }

    /**
     * Fija el progreso de una misión de salud al [total] verificado del
     * periodo (con tope en el objetivo), dentro de la transacción del
     * llamante. Si el total sube respecto a lo guardado, reutiliza el
     * núcleo [persistProgressDelta] (y su recompensa única al cruzar); si
     * baja o iguala, fija la cantidad sin recompensa y conserva lo ya
     * pagado en este periodo.
     */
    private suspend fun setHealthProgress(
        mission: Mission,
        periodKey: String,
        total: Long,
    ): CompletionOutcome {
        val capped = minOf(total, mission.targetQty.toLong())
            .coerceAtLeast(0L).toInt()
        val existing = completionDao.getCompletion(mission.id, periodKey)
        val current = existing?.qty ?: 0
        if (capped > current) {
            return persistProgressDelta(mission, periodKey, capped - current)
        }
        if (existing != null && capped != current) {
            completionDao.updateCompletion(
                existing.copy(
                    qty = capped,
                    updatedAtEpochMs = clock.now().toEpochMilli(),
                ),
            )
        }
        return CompletionOutcome(newQty = capped, justCompleted = false, coinsAwarded = 0)
    }

    // ------------------------------------------------------------------
    // Temporizador, Health Connect y recordatorios (Fase 4)
    // ------------------------------------------------------------------

    override suspend fun startTimer(missionId: Long): TimerSession {
        settleElapsedPeriods()
        val creada = database.withTransaction {
            ensurePlayer()
            val missionEntity = missionDao.getMission(missionId)
                ?: throw IllegalArgumentException(
                    "No existe una misión con id $missionId.",
                )
            val mission = missionEntity.toDomain()
            if (mission.verifyType != VerifyType.TIMER) {
                throw IllegalArgumentException(
                    "Solo se puede iniciar el temporizador en una misión de temporizador.",
                )
            }
            if (mission.timerMinutes < 1) {
                throw IllegalArgumentException(
                    "La duración del temporizador debe ser al menos 1 minuto.",
                )
            }
            if (timerSessionDao.getRunningSessionForMission(missionId) != null) {
                throw IllegalStateException(
                    "Ya hay un temporizador en curso para esta misión.",
                )
            }
            val nowMs = clock.now().toEpochMilli()
            val endsAtMs = nowMs + mission.timerMinutes * MILLIS_PER_MINUTE
            val endsAtElapsedMs = clock.elapsedRealtimeMs() + mission.timerMinutes * MILLIS_PER_MINUTE
            val bootCount = clock.bootCount()
            val sessionId = timerSessionDao.insertSession(
                TimerSessionEntity(
                    missionId = missionId,
                    startedAtEpochMs = nowMs,
                    endsAtEpochMs = endsAtMs,
                    status = TimerStatus.RUNNING.name,
                    endsAtElapsedRealtimeMs = endsAtElapsedMs,
                    bootCount = bootCount,
                ),
            )
            TimerSession(
                id = sessionId,
                missionId = missionId,
                startedAtEpochMs = nowMs,
                endsAtEpochMs = endsAtMs,
                status = TimerStatus.RUNNING,
                endsAtElapsedRealtimeMs = endsAtElapsedMs,
                bootCount = bootCount,
            )
        }
        // Fuera de la transacción: si esta revierte no queda alarma huérfana.
        reminderScheduler.scheduleTimerFinish(creada.id, creada.endsAtEpochMs)
        return creada
    }

    override suspend fun cancelTimer(sessionId: Long): Boolean {
        settleElapsedPeriods()
        val cancelada = database.withTransaction {
            timerSessionDao.updateStatusIfRunning(sessionId, TimerStatus.CANCELLED.name) == 1
        }
        if (cancelada) {
            reminderScheduler.cancelTimerFinish(sessionId)
        }
        return cancelada
    }

    override suspend fun completeTimerSession(sessionId: Long): Boolean {
        settleElapsedPeriods()
        var huerfanaCancelada = false
        val completada = database.withTransaction {
            val session = timerSessionDao.getSession(sessionId)
                ?: return@withTransaction false
            if (session.status != TimerStatus.RUNNING.name) {
                return@withTransaction false
            }
            val missionEntity = missionDao.getMission(session.missionId)
            val mission = missionEntity?.toDomain()
            if (mission == null || mission.verifyType != VerifyType.TIMER) {
                // Huérfana (misión borrada o ya no temporizador): se cancela
                // la sesión en la misma guarda atómica para que ningún
                // servicio/alarma entre en bucle reintentando completar.
                huerfanaCancelada = timerSessionDao.updateStatusIfRunning(
                    sessionId,
                    TimerStatus.CANCELLED.name,
                ) == 1
                return@withTransaction false
            }
            // Antitrampas B1: en el mismo arranque, adelantar la hora de
            // pared no basta (la alarma de respaldo también pasa por aquí).
            if (session.bootCount == clock.bootCount() &&
                session.endsAtElapsedRealtimeMs > 0 &&
                clock.elapsedRealtimeMs() < session.endsAtElapsedRealtimeMs
            ) {
                return@withTransaction false
            }
            // Antitrampas: antes del fin persistido no hay compleción posible.
            if (clock.now().toEpochMilli() < session.endsAtEpochMs) {
                return@withTransaction false
            }
            // Transición atómica primero: solo quien la gana suma el +1 y
            // paga, todo en esta transacción (repetir no repite nada).
            if (timerSessionDao.updateStatusIfRunning(
                    sessionId,
                    TimerStatus.COMPLETED.name,
                ) != 1
            ) {
                return@withTransaction false
            }
            val periodKey = Periods.periodKey(clock.today(), mission.frequency)
            persistProgressDelta(mission, periodKey, delta = 1)
            true
        }
        if (completada || huerfanaCancelada) {
            reminderScheduler.cancelTimerFinish(sessionId)
        }
        return completada
    }

    override suspend fun refreshHealthProgress(): Int {
        settleElapsedPeriods()
        val healthMissions = missionDao.getMissions()
            .map { it.toDomain() }
            .filter { it.verifyType == VerifyType.HEALTH_CONNECT }
        if (healthMissions.isEmpty()) return 0

        val today = clock.today()
        val permissions = mutableMapOf<HealthKind, Boolean>()
        val samplesCache = mutableMapOf<Triple<HealthKind, Instant, Instant>, List<HealthSample>>()
        var sincronizadas = 0
        for (mission in healthMissions) {
            val kind = mission.healthKind
            val granted = permissions[kind]
                ?: healthDataSource.hasPermission(kind).also { permissions[kind] = it }
            // Sin permiso no se toca nada de esta misión (ni se lee la fuente).
            if (!granted) continue

            val startDate = Periods.periodStart(today, mission.frequency)
            val endDate = Periods.periodEndExclusive(startDate, mission.frequency)
            val from = startDate.atStartOfDay(zoneId).toInstant()
            val to = endDate.atStartOfDay(zoneId).toInstant()
            val cacheKey = Triple(kind, from, to)
            val samples = samplesCache[cacheKey]
                ?: healthDataSource.readSamples(kind, from, to)
                    .also { samplesCache[cacheKey] = it }
            // Fuente vacía: no se fija ningún progreso (podría ser un fallo
            // de lectura; el total verificado «sin datos» no es un cero).
            if (samples.isEmpty()) continue

            val total = HealthTotals.total(samples, kind)
            val periodKey = Periods.periodKey(today, mission.frequency)
            database.withTransaction {
                setHealthProgress(mission, periodKey, total)
            }
            sincronizadas++
        }
        return sincronizadas
    }

    override suspend fun addReminder(missionId: Long?, timeMinutesOfDay: Int): Long {
        require(timeMinutesOfDay in 0 until 24 * 60) {
            "La hora del recordatorio debe estar entre las 00:00 y las 23:59 " +
                "(recibido: $timeMinutesOfDay minutos)."
        }
        settleElapsedPeriods()
        var avisoCreado: Reminder? = null
        val id = database.withTransaction {
            ensurePlayer()
            val missionName = if (missionId != null) {
                missionDao.getMission(missionId)?.name
                    ?: throw IllegalArgumentException(
                        "No existe una misión con id $missionId.",
                    )
            } else {
                null
            }
            val newId = reminderDao.insertReminder(
                ReminderEntity(
                    missionId = missionId,
                    timeMinutesOfDay = timeMinutesOfDay,
                    enabled = true,
                    createdAtEpochMs = clock.now().toEpochMilli(),
                ),
            )
            avisoCreado = Reminder(
                id = newId,
                missionId = missionId,
                missionName = missionName,
                timeMinutesOfDay = timeMinutesOfDay,
                enabled = true,
            )
            newId
        }
        val aviso = avisoCreado ?: error("El recordatorio recién creado no quedó registrado.")
        val triggerMs = ReminderTimes.nextTriggerEpochMs(clock.now(), zoneId, timeMinutesOfDay)
        reminderScheduler.scheduleReminder(aviso, triggerMs)
        return id
    }

    override suspend fun deleteReminder(id: Long): Boolean {
        settleElapsedPeriods()
        val borrado = database.withTransaction {
            reminderDao.deleteReminder(id) == 1
        }
        if (borrado) {
            reminderScheduler.cancelReminder(id)
        }
        return borrado
    }

    override suspend fun setReminderEnabled(id: Long, enabled: Boolean): Boolean {
        settleElapsedPeriods()
        var avisoActualizado: Reminder? = null
        val actualizado = database.withTransaction {
            val existing = reminderDao.getReminder(id) ?: return@withTransaction false
            reminderDao.setReminderEnabled(id, enabled)
            val missionName = existing.missionId?.let { missionId ->
                missionDao.getMission(missionId)?.name
            }
            avisoActualizado = existing.toDomain(missionName).copy(enabled = enabled)
            true
        }
        if (!actualizado) return false
        val aviso = avisoActualizado
            ?: error("El recordatorio actualizado no quedó registrado.")
        if (enabled) {
            val triggerMs = ReminderTimes.nextTriggerEpochMs(
                clock.now(),
                zoneId,
                aviso.timeMinutesOfDay,
            )
            reminderScheduler.scheduleReminder(aviso, triggerMs)
        } else {
            reminderScheduler.cancelReminder(id)
        }
        return true
    }

    override suspend fun consumePunishmentWarning(punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            punishmentDao.markPunishmentWarned(punishmentId) == 1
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
                // Programado: el id real se asigna al aplicar al día siguiente.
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
            // Serie o propio no borrado por clave (propio borrado: false).
            val item = purchasableShopItem(itemKey) ?: return@withTransaction false
            if (player.coins < item.priceCoins) return@withTransaction false

            // Límite del periodo del objeto (semanal ISO o mensual), contado
            // desde purchase_logs dentro de esta misma compra: alcanzado el
            // límite no se cobra.
            if (countPurchasesInPeriod(item.key, item.limitType, clock.today()) >= item.limitCount) {
                return@withTransaction false
            }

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

    // ------------------------------------------------------------------
    // Objetos propios de tienda (BD v10)
    // ------------------------------------------------------------------

    override suspend fun createCustomShopItem(draft: CustomShopItemDraft): String {
        val valido = requireValidCustomDraft(draft)
        val key = "custom_" + UUID.randomUUID()
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    shopItemDefDao.insertShopItemDef(valido.toEntity(key, clock.now().toEpochMilli()))
                    key
                }
                // Programado: la clave ya queda fijada en el borrador; el
                // objeto se inserta al día siguiente con esa misma clave.
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    pendingChangeDao.insertChange(
                        customShopItemChange(
                            kind = PendingConfigChangeEntity.KIND_CREATE_CUSTOM_SHOP_ITEM,
                            shopItemKey = key,
                            draft = valido,
                        ),
                    )
                    key
                }
            }
        }
    }

    override suspend fun updateCustomShopItem(
        key: String,
        draft: CustomShopItemDraft,
    ): ChangeScheduling {
        val valido = requireValidCustomDraft(draft)
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val existing = requireEditableCustomItem(key)
                    shopItemDefDao.updateShopItemDef(valido.toEntity(key, existing.createdAtEpochMs))
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    requireEditableCustomItem(key)
                    pendingChangeDao.insertChange(
                        customShopItemChange(
                            kind = PendingConfigChangeEntity.KIND_UPDATE_CUSTOM_SHOP_ITEM,
                            shopItemKey = key,
                            draft = valido,
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    override suspend fun deleteCustomShopItem(key: String): ChangeScheduling {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: defaultPlayerEntity()
            when (schedulingFor(player)) {
                ChangeScheduling.APPLIED_IMMEDIATELY -> {
                    val existing = requireEditableCustomItem(key)
                    // Soft delete: la definición queda dormida para el Inventario.
                    shopItemDefDao.updateShopItemDef(existing.copy(deleted = true))
                    ChangeScheduling.APPLIED_IMMEDIATELY
                }
                ChangeScheduling.SCHEDULED_TUESDAY -> {
                    requireEditableCustomItem(key)
                    pendingChangeDao.insertChange(
                        customShopItemChange(
                            kind = PendingConfigChangeEntity.KIND_DELETE_CUSTOM_SHOP_ITEM,
                            shopItemKey = key,
                        ),
                    )
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            }
        }
    }

    /**
     * Valida un borrador de objeto propio y lo devuelve recortado (título,
     * descripción e icono sin espacios). La rareza y el efecto son enums del
     * catálogo cerrado: el tipo ya impide valores fuera de la lista.
     */
    private fun requireValidCustomDraft(draft: CustomShopItemDraft): CustomShopItemDraft {
        val trimmedTitle = draft.title.trim()
        require(trimmedTitle.isNotEmpty()) {
            "El nombre del objeto no puede estar vacío."
        }
        require(draft.priceCoins >= 1) {
            "El precio del objeto debe ser al menos 1 moneda (recibido: ${draft.priceCoins})."
        }
        when (draft.limitType) {
            BlackLimitType.WEEKLY -> require(draft.limitCount in 1..5) {
                "El límite semanal del objeto debe estar entre 1 y 5 (recibido: ${draft.limitCount})."
            }
            BlackLimitType.MONTHLY -> require(draft.limitCount in 1..3) {
                "El límite mensual del objeto debe estar entre 1 y 3 (recibido: ${draft.limitCount})."
            }
        }
        val trimmedIcon = draft.iconKey.trim()
        require(trimmedIcon in ShopCatalog.customIconKeys) {
            "El icono del objeto no es válido: elige uno de la galería de iconos."
        }
        return draft.copy(
            title = trimmedTitle,
            description = draft.description.trim(),
            iconKey = trimmedIcon,
        )
    }

    /** Solo los propios vivos se pueden editar o borrar; los de serie, no. */
    private suspend fun requireEditableCustomItem(key: String): ShopItemDefEntity {
        if (ShopCatalog.item(key) != null) {
            throw IllegalArgumentException(
                "Los objetos de serie no se pueden editar ni borrar: «$key» es de serie.",
            )
        }
        val existing = shopItemDefDao.getShopItemDef(key)
            ?: throw IllegalArgumentException("No existe un objeto propio con clave $key.")
        if (existing.deleted) {
            throw IllegalArgumentException("Ese objeto propio ya está borrado.")
        }
        return existing
    }

    private fun CustomShopItemDraft.toEntity(key: String, createdAtEpochMs: Long): ShopItemDefEntity =
        ShopItemDefEntity(
            key = key,
            title = title,
            description = description,
            priceCoins = priceCoins,
            limitType = limitType.name,
            limitCount = limitCount,
            rarity = rarity.name,
            iconKey = iconKey,
            effectType = effectType.name,
            deleted = false,
            createdAtEpochMs = createdAtEpochMs,
        )

    private fun customShopItemChange(
        kind: String,
        shopItemKey: String? = null,
        draft: CustomShopItemDraft? = null,
    ): PendingConfigChangeEntity = PendingConfigChangeEntity(
        kind = kind,
        name = draft?.title,
        iconKey = draft?.iconKey,
        priceCoins = draft?.priceCoins,
        limitType = draft?.limitType?.name,
        applyEpochDay = applyEpochDay(),
        createdAtEpochMs = clock.now().toEpochMilli(),
        shopItemKey = shopItemKey,
        description = draft?.description,
        limitCount = draft?.limitCount,
        rarity = draft?.rarity?.name,
        effectType = draft?.effectType?.name,
    )

    override suspend fun useShieldOnPunishment(punishmentId: Long): Boolean =
        useItemOnPunishment(ShopEffectType.ANNUL_PUNISHMENT, punishmentId)

    override suspend fun useLifeFlaskOnPunishment(punishmentId: Long): Boolean =
        useItemOnPunishment(ShopEffectType.LIFE_OR_ANNUL, punishmentId)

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
            if (!consumeFirstByEffect(ShopEffectType.LIFE_OR_ANNUL, nowMs)) {
                return@withTransaction false
            }
            playerDao.gainLife(PlayerStateEntity.PLAYER_ID, GameConfig.maxLives)
            true
        }
    }

    /**
     * Anula un castigo pendiente consumiendo 1 unidad del primer objeto
     * (serie→propios) con [effect]. Dentro de transacción del llamante.
     */
    private suspend fun useItemOnPunishment(effect: ShopEffectType, punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val pending = punishmentDao.getPendingPunishment(punishmentId)
                ?: return@withTransaction false
            if (pending.status != PunishmentStatus.PENDING.name) return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(effect, nowMs)) return@withTransaction false
            punishmentDao.updatePunishmentStatus(
                id = punishmentId,
                status = PunishmentStatus.ANNULLED.name,
                resolvedAtEpochMs = nowMs,
            )
            true
        }
    }

    // Usos nuevos del rediseño del Mercado. Todos exigen stock, consumen 1
    // solo si el efecto se aplica de verdad y devuelven false sin consumir
    // en caso contrario; el objetivo debe estar PENDING.

    override suspend fun rerollPunishment(punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val pending = pendingPunishmentOrNull(punishmentId) ?: return@withTransaction false
            val definitions = punishmentDao.getPunishmentDefs()
            val alternatives = if (pending.punishmentId != null) {
                definitions.filter { it.id != pending.punishmentId }
            } else {
                definitions.filter { it.name != pending.punishmentName }
            }
            if (alternatives.isEmpty()) return@withTransaction false
            val chosen = alternatives[Random.nextInt(alternatives.size)]

            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.REROLL_PUNISHMENT, nowMs)) return@withTransaction false
            val rows = punishmentDao.updatePunishmentReroll(
                id = punishmentId,
                punishmentId = chosen.id,
                punishmentName = chosen.name,
            )
            if (rows == 0) {
                throw IllegalStateException("No se pudo aplicar el dado al castigo.")
            }
            true
        }
    }

    override suspend fun extendPunishment(punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            pendingPunishmentOrNull(punishmentId) ?: return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.EXTEND_DEADLINE_24H, nowMs)) return@withTransaction false
            val rows = punishmentDao.extendPunishmentDeadline(punishmentId)
            if (rows == 0) {
                throw IllegalStateException("No se pudo aplicar el reloj de arena al castigo.")
            }
            true
        }
    }

    override suspend fun halvePunishment(punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val pending = pendingPunishmentOrNull(punishmentId) ?: return@withTransaction false
            if (pending.reduced) return@withTransaction false // ya reducido: no consume
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.HALVE_PUNISHMENT, nowMs)) return@withTransaction false
            val rows = punishmentDao.markPunishmentReduced(punishmentId)
            if (rows == 0) {
                throw IllegalStateException("No se pudieron aplicar las botas ligeras al castigo.")
            }
            true
        }
    }

    override suspend fun activateCoffee(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val effects = ensureEffects()
            val nowMs = clock.now().toEpochMilli()
            val boostUntil = effects.xpBoostUntilEpochMs
            if (boostUntil != null && boostUntil > nowMs) return@withTransaction false
            if (!consumeFirstByEffect(ShopEffectType.DOUBLE_XP_TODAY, nowMs)) return@withTransaction false
            val startOfTomorrow = clock.today().plusDays(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            effectStateDao.upsertEffects(effects.copy(xpBoostUntilEpochMs = startOfTomorrow))
            true
        }
    }

    override suspend fun armUmbrella(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val effects = ensureEffects()
            if (effects.umbrellaArmed) return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.PROTECT_STREAK, nowMs)) return@withTransaction false
            effectStateDao.upsertEffects(effects.copy(umbrellaArmed = true))
            true
        }
    }

    override suspend fun scheduleCamping(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val effects = ensureEffects()
            if (effects.campingRestEpochDay != null) return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.REST_TOMORROW, nowMs)) return@withTransaction false
            effectStateDao.upsertEffects(
                effects.copy(campingRestEpochDay = clock.today().plusDays(1).toEpochDay()),
            )
            true
        }
    }

    override suspend fun plantSeed(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val effects = ensureEffects()
            if (effects.seedPlantedEpochDay != null) return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            if (!consumeFirstByEffect(ShopEffectType.PLANT_SEED, nowMs)) return@withTransaction false
            effectStateDao.upsertEffects(
                effects.copy(
                    seedPlantedEpochDay = clock.today().toEpochDay(),
                    seedPerfectDays = 0,
                ),
            )
            true
        }
    }

    /** Inicio de mañana según el reloj inyectado (fin de los boosts de hoy). */
    private fun startOfTomorrowMs(): Long = clock.today().plusDays(1)
        .atStartOfDay(zoneId).toInstant().toEpochMilli()

    override suspend fun activateItem(itemKey: String): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            // El objeto elegido (serie o propio, también borrado dormido):
            // sin definición o sin stock no hay activación posible.
            val item = resolveShopItem(itemKey) ?: return@withTransaction false
            val nowMs = clock.now().toEpochMilli()
            val effects = ensureEffects()
            when (item.effectType) {
                ShopEffectType.DOUBLE_XP_TODAY -> {
                    val boostUntil = effects.xpBoostUntilEpochMs
                    if (boostUntil != null && boostUntil > nowMs) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(
                        effects.copy(xpBoostUntilEpochMs = startOfTomorrowMs()),
                    )
                    true
                }
                ShopEffectType.DOUBLE_COINS_TODAY -> {
                    val boostUntil = effects.coinsBoostUntilEpochMs
                    if (boostUntil != null && boostUntil > nowMs) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(
                        effects.copy(coinsBoostUntilEpochMs = startOfTomorrowMs()),
                    )
                    true
                }
                ShopEffectType.PLANT_SEED -> {
                    if (effects.seedPlantedEpochDay != null) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(
                        effects.copy(
                            seedPlantedEpochDay = clock.today().toEpochDay(),
                            seedPerfectDays = 0,
                        ),
                    )
                    true
                }
                ShopEffectType.PROTECT_STREAK -> {
                    if (effects.umbrellaArmed) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(effects.copy(umbrellaArmed = true))
                    true
                }
                ShopEffectType.REST_TOMORROW -> {
                    if (effects.campingRestEpochDay != null) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(
                        effects.copy(campingRestEpochDay = clock.today().plusDays(1).toEpochDay()),
                    )
                    true
                }
                ShopEffectType.PROTECTED_DAY -> {
                    if (effects.protectedEpochDay == clock.today().toEpochDay()) {
                        return@withTransaction false
                    }
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    effectStateDao.upsertEffects(
                        effects.copy(protectedEpochDay = clock.today().toEpochDay()),
                    )
                    true
                }
                ShopEffectType.COMPLETE_TODAY_NO_REWARD -> {
                    val periodKey = Periods.periodKey(clock.today(), MissionFrequency.DAILY)
                    val dailyMissions = missionDao.getMissions()
                        .filter { it.frequency == MissionFrequency.DAILY.name }
                    if (dailyMissions.isEmpty()) return@withTransaction false
                    val incompletas = dailyMissions.filter { entity ->
                        val completion = completionDao.getCompletion(entity.id, periodKey)
                        completion == null || completion.qty < entity.targetQty
                    }
                    // Nada que completar: el efecto no se aplica y no consume.
                    if (incompletas.isEmpty()) return@withTransaction false
                    if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
                    // Barrera de recompensa cerrada (rewarded=true interno con
                    // qty a objetivo; nunca paga): con el qty ya a objetivo
                    // ninguna vía manual/temporizador puede cobrar, y `true`
                    // bloquea también el re-cobro si la sync de Health Connect
                    // baja el progreso y luego vuelve a cruzar el objetivo
                    // (mismo estado que deja una misión completada por sacrificio).
                    for (entity in dailyMissions) {
                        val existing = completionDao.getCompletion(entity.id, periodKey)
                        if (existing == null) {
                            completionDao.insertCompletionIgnore(
                                MissionCompletionEntity(
                                    missionId = entity.id,
                                    periodKey = periodKey,
                                    qty = entity.targetQty,
                                    rewarded = true,
                                    updatedAtEpochMs = nowMs,
                                ),
                            )
                        } else if (existing.qty < entity.targetQty) {
                            completionDao.updateCompletion(
                                existing.copy(
                                    qty = entity.targetQty,
                                    rewarded = true,
                                    updatedAtEpochMs = nowMs,
                                ),
                            )
                        }
                    }
                    true
                }
                // Dirigidos (dado, reloj, botas, anular, frasco, sacrificio):
                // no son activación instantánea; false sin consumir.
                else -> false
            }
        }
    }

    override suspend fun sacrificeCompleteMission(itemKey: String, missionId: Long): Boolean {
        settleElapsedPeriods()
        val runningBefore = timerSessionDao.getRunningSessions()
            .filter { it.missionId == missionId }
            .map { it.id }
        val resultado = database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            // A 0 vidas no se puede usar: ni revive ni consume.
            if (player.lives < 1) return@withTransaction false
            val item = resolveShopItem(itemKey) ?: return@withTransaction false
            if (item.effectType != ShopEffectType.SACRIFICE_LIFE) return@withTransaction false
            val missionEntity = missionDao.getMission(missionId) ?: return@withTransaction false
            val mission = missionEntity.toDomain()
            val periodKey = Periods.periodKey(clock.today(), mission.frequency)
            val currentQty = completionDao.getCompletion(missionId, periodKey)?.qty ?: 0
            if (currentQty >= mission.targetQty) return@withTransaction false

            val nowMs = clock.now().toEpochMilli()
            if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
            playerDao.loseLife(PlayerStateEntity.PLAYER_ID)
            // El sacrificio salta la verificación a propósito (también
            // temporizador/salud); ninguna sesión en curso la completa luego.
            timerSessionDao.cancelRunningForMission(missionId)
            // Recompensa normal una sola vez, vía el núcleo común de completado.
            persistProgressDelta(mission, periodKey, delta = mission.targetQty - currentQty)
            true
        }
        if (resultado) {
            runningBefore.forEach { reminderScheduler.cancelTimerFinish(it) }
        }
        return resultado
    }

    override suspend fun sacrificeAnnulPunishment(itemKey: String, punishmentId: Long): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            if (player.lives < 1) return@withTransaction false
            val item = resolveShopItem(itemKey) ?: return@withTransaction false
            if (item.effectType != ShopEffectType.SACRIFICE_LIFE) return@withTransaction false
            pendingPunishmentOrNull(punishmentId) ?: return@withTransaction false

            val nowMs = clock.now().toEpochMilli()
            if (!consumeInventoryItem(itemKey, nowMs)) return@withTransaction false
            playerDao.loseLife(PlayerStateEntity.PLAYER_ID)
            punishmentDao.updatePunishmentStatus(
                id = punishmentId,
                status = PunishmentStatus.ANNULLED.name,
                resolvedAtEpochMs = nowMs,
            )
            true
        }
    }

    /** Castigo en estado pendiente, o null si no existe o ya no está pendiente. */
    private suspend fun pendingPunishmentOrNull(punishmentId: Long): PendingPunishmentEntity? {
        val pending = punishmentDao.getPendingPunishment(punishmentId) ?: return null
        return if (pending.status == PunishmentStatus.PENDING.name) pending else null
    }

    /** Compras de un objeto en el periodo actual según su [limitType], desde `purchase_logs`. */
    private suspend fun countPurchasesInPeriod(
        itemKey: String,
        limitType: BlackLimitType,
        today: LocalDate,
    ): Int {
        val frequency = limitType.toMissionFrequency()
        val currentKey = Periods.periodKey(today, frequency)
        return purchaseLogDao.getPurchasesByItem(itemKey).count { log ->
            val purchasedDate = Instant.ofEpochMilli(log.purchasedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
            Periods.periodKey(purchasedDate, frequency) == currentKey
        }
    }

    /**
     * Objeto comprable por clave: el de serie o el propio NO borrado.
     * Un propio borrado (soft delete) no es comprable (null), aunque sus
     * copias en Inventario sigan siendo usables vía [resolveShopItem].
     * Debe llamarse dentro de una transacción (lee la tabla de propios).
     */
    private suspend fun purchasableShopItem(itemKey: String): ShopItem? {
        ShopCatalog.item(itemKey)?.let { return it }
        val def = shopItemDefDao.getShopItemDef(itemKey) ?: return null
        if (def.deleted) return null
        return def.toDomain()
    }

    /**
     * Objeto por clave para USAR (serie o propio, también borrado con stock:
     * su definición dormida resuelve efecto/rareza/icono). Dentro de tx.
     */
    private suspend fun resolveShopItem(itemKey: String): ShopItem? {
        ShopCatalog.item(itemKey)?.let { return it }
        return shopItemDefDao.getShopItemDef(itemKey)?.toDomain()
    }

    /**
     * Clave de la primera unidad consumible con [effect] en el orden de
     * consumo por efecto: primero los de serie en orden de catálogo y
     * después los propios en orden de creación (borrados incluidos: su
     * stock sigue usable). Dentro de la transacción del llamante.
     */
    private suspend fun firstStockedKeyByEffect(effect: ShopEffectType): String? {
        val seriesKeys = ShopCatalog.items.filter { it.effectType == effect }.map { it.key }
        val customKeys = shopItemDefDao.getShopItemDefs()
            .filter { ShopEffectType.valueOf(it.effectType) == effect }
            .map { it.key }
        for (key in seriesKeys + customKeys) {
            val stocked = inventoryDao.getInventoryItem(key)
            if (stocked != null && stocked.quantity > 0) return key
        }
        return null
    }

    /** Consume 1 unidad del primer objeto (serie→propios) con [effect]. Dentro de tx. */
    private suspend fun consumeFirstByEffect(effect: ShopEffectType, nowMs: Long): Boolean {
        val key = firstStockedKeyByEffect(effect) ?: return false
        return consumeInventoryItem(key, nowMs)
    }

    /** Asegura la fila singleton de efectos; dentro de la transacción del llamante. */
    private suspend fun ensureEffects(): EffectStateEntity {
        effectStateDao.getEffects()?.let { return it }
        val created = EffectStateEntity()
        effectStateDao.upsertEffects(created)
        return created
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
    // Personalización, calendario y estadísticas (Fase 5)
    // ------------------------------------------------------------------

    override suspend fun buyCosmetic(key: String): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val player = playerDao.getPlayer() ?: return@withTransaction false
            if (player.lives <= 0) return@withTransaction false // mercados cerrados
            val def = CosmeticCatalog.item(key) ?: return@withTransaction false
            if (def.priceCoins <= 0) return@withTransaction false // rogue: inicial, no comprable
            if (player.level < def.requiredLevel) return@withTransaction false
            if (player.coins < def.priceCoins) return@withTransaction false
            // Ya poseído (1 unidad en el inventario): repetir no cobra ni duplica.
            val owned = (inventoryDao.getInventoryItem(def.key)?.quantity ?: 0) > 0
            if (owned) return@withTransaction false

            val nowMs = clock.now().toEpochMilli()
            // Registro idempotente primero, como en el mercado: si la clave
            // ya existía no se descuenta ni se entrega nada.
            val insertedId = purchaseLogDao.insertPurchaseIgnore(
                PurchaseLogEntity(
                    itemKey = def.key,
                    pricePaid = def.priceCoins,
                    idempotencyKey = "cosmetic-${def.key}-${UUID.randomUUID()}",
                    purchasedAtEpochMs = nowMs,
                ),
            )
            if (insertedId == -1L) return@withTransaction false

            val spentRows = playerDao.spendCoins(
                id = PlayerStateEntity.PLAYER_ID,
                price = def.priceCoins,
            )
            if (spentRows == 0) {
                // No debería ocurrir tras las comprobaciones de arriba; si
                // ocurriera, la excepción revierte también el registro.
                throw IllegalStateException("No se pudieron descontar las monedas de la compra.")
            }
            changeInventory(def.key, delta = 1, nowMs = nowMs)
            true
        }
    }

    override suspend fun equipCosmetic(key: String): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val slot = CosmeticCatalog.slotFor(key) ?: return@withTransaction false
            // Propiedad: el atuendo inicial se posee siempre; el resto (y la
            // maceta de la semilla) exige 1 unidad en el inventario.
            val owned = key == CosmeticCatalog.ROGUE ||
                ((inventoryDao.getInventoryItem(key)?.quantity ?: 0) > 0)
            if (!owned) return@withTransaction false

            val current = ensureCosmetics()
            val updated = when (slot) {
                CosmeticSlot.CLOTHES -> current.copy(equippedClothes = key)
                CosmeticSlot.ACCESSORY -> current.copy(equippedAccessory = key)
            }
            cosmeticStateDao.upsertCosmetics(updated)
            true
        }
    }

    override suspend fun unequipAccessory(): Boolean {
        settleElapsedPeriods()
        return database.withTransaction {
            ensurePlayer()
            val current = ensureCosmetics()
            if (current.equippedAccessory == null) return@withTransaction false
            cosmeticStateDao.upsertCosmetics(current.copy(equippedAccessory = null))
            true
        }
    }

    /**
     * Ajuste cosmético sin efecto de juego (la imagen del personaje no toca
     * monedas, vidas ni periodos). Aun así sigue la convención del repo para
     * las mutaciones de estado, como [equipCosmetic]/[unequipAccessory]:
     * liquida primero los periodos vencidos en su propia transacción y luego
     * guarda la ruta (upsert singleton; null quita la imagen) en otra,
     * leyendo la fila completa para no pisar el estado del chequeo de
     * actualización (BD v9) si ya existía.
     */
    override suspend fun setCharacterImagePath(path: String?) {
        settleElapsedPeriods()
        database.withTransaction {
            val current = appSettingsDao.getSettings() ?: AppSettingsEntity()
            appSettingsDao.upsertSettings(
                current.copy(characterImagePath = path),
            )
        }
    }

    /**
     * Estado del chequeo de actualización (BD v9): metadato sin efecto de
     * juego. Aun así sigue la convención del repo para las mutaciones de
     * estado, como [setCharacterImagePath]: liquida primero los periodos
     * vencidos en su propia transacción y luego guarda (upsert singleton;
     * sin fila se crea con la ruta a null y ceros) en otra, leyendo la fila
     * completa para no pisar la otra columna ni la ruta del personaje.
     */
    override suspend fun setLastUpdateCheckEpochMs(value: Long) {
        settleElapsedPeriods()
        database.withTransaction {
            val current = appSettingsDao.getSettings() ?: AppSettingsEntity()
            appSettingsDao.upsertSettings(
                current.copy(lastUpdateCheckEpochMs = value),
            )
        }
    }

    /**
     * Como [setLastUpdateCheckEpochMs] pero para la versión descartada:
     * liquida primero en su propia transacción y guarda el código (upsert
     * singleton) en otra, sin pisar el último chequeo ni la ruta.
     */
    override suspend fun setDismissedUpdateVersionCode(code: Int) {
        settleElapsedPeriods()
        database.withTransaction {
            val current = appSettingsDao.getSettings() ?: AppSettingsEntity()
            appSettingsDao.upsertSettings(
                current.copy(dismissedUpdateVersionCode = code),
            )
        }
    }

    /**
     * Día de edición configurable (BD v11): meta-ajuste que se aplica al
     * momento, sin restricción de día (no pasa por [schedulingFor]). Sigue
     * la convención de liquidación fijada por [setCharacterImagePath] y
     * [setDismissedUpdateVersionCode]: tras validar, liquida primero los
     * periodos vencidos en su propia transacción y luego guarda el día
     * (upsert singleton) en otra, leyendo la fila completa para no pisar
     * la ruta del personaje ni el estado del chequeo de actualización.
     * La validación va ANTES de liquidar (como en
     * [setPlayerDisplayName]): un valor fuera de 1..7 lanza sin tocar la
     * BD, ni siquiera la liquidación previa.
     */
    override suspend fun setEditWeekday(weekday: Int) {
        require(weekday in 1..7) {
            "El día de edición debe estar entre 1 (lunes) y 7 (domingo) " +
                "(recibido: $weekday)."
        }
        settleElapsedPeriods()
        database.withTransaction {
            val current = appSettingsDao.getSettings() ?: AppSettingsEntity()
            appSettingsDao.upsertSettings(
                current.copy(editWeekday = weekday),
            )
        }
    }

    override suspend fun calendarMonth(yearMonth: YearMonth): List<CalendarDay> {
        // Consulta sin liquidar: se valora lo persistido tal cual (los días
        // pasados sin liquidar cuentan como imperfectos). La liquidación
        // previa de cada mutación ya dejó la racha/castigos al día.
        val today = clock.today()
        val missions = missionDao.getMissions()
        val qtyByMissionAndPeriod = completionDao.getCompletions()
            .associate { (it.missionId to it.periodKey) to it.qty }

        fun createdDateOf(entity: MissionEntity): LocalDate =
            Instant.ofEpochMilli(entity.createdAtEpochMs).atZone(zoneId).toLocalDate()

        return (1..yearMonth.lengthOfMonth()).map { dayOfMonth ->
            val date = yearMonth.atDay(dayOfMonth)
            val kind = when {
                date.isAfter(today) -> DayKind.FUTURE
                else -> {
                    val dailyThatDay = missions.filter { entity ->
                        entity.frequency == MissionFrequency.DAILY.name &&
                            !createdDateOf(entity).isAfter(date)
                    }
                    if (dailyThatDay.isEmpty()) {
                        DayKind.NONE
                    } else {
                        val dayKey = Periods.periodKey(date, MissionFrequency.DAILY)
                        val perfect = dailyThatDay.all { entity ->
                            (qtyByMissionAndPeriod[entity.id to dayKey] ?: 0) >= entity.targetQty
                        }
                        if (perfect) DayKind.PERFECT else DayKind.IMPERFECT
                    }
                }
            }
            CalendarDay(date = date, kind = kind)
        }
    }

    override suspend fun statistics(): List<MissionStatistics> {
        val missions = missionDao.getMissions().map { it.toDomain() }
        val records = completionDao.getCompletions().map { entity ->
            CompletionRecord(
                missionId = entity.missionId,
                periodKey = entity.periodKey,
                rewarded = entity.rewarded,
            )
        }
        return missionStatistics(missions, records)
    }

    /** Asegura la fila singleton cosmética; dentro de la transacción del llamante. */
    private suspend fun ensureCosmetics(): CosmeticStateEntity {
        cosmeticStateDao.getCosmetics()?.let { return it }
        val created = CosmeticStateEntity()
        cosmeticStateDao.upsertCosmetics(created)
        return created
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
                limitType = chosen.limitType,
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

            // La foto manda (F3-m1): la oferta se compra tal cual se generó,
            // aunque el capricho se haya editado o borrado después. El límite
            // se re-comprueba dentro de la transacción con el tipo DE LA OFERTA,
            // por si el capricho ya se compró en este periodo por otra vía.
            val limitType = BlackLimitType.valueOf(offer.limitType)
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
                // Programado: el id real se asigna al aplicar al día siguiente.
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
     * Nombre del jugador (BD v8): ajuste sin efecto de juego, como la ruta
     * de la imagen del personaje. Sigue la convención del repo para las
     * mutaciones de estado ([equipCosmetic], [setCharacterImagePath]):
     * valida primero y, si el nombre es válido, liquida los periodos
     * vencidos en su propia transacción y guarda el nombre recortado en
     * otra. Validar antes de liquidar garantiza el «sin tocar la BD» del
     * nombre vacío (el mismo orden que [createMission]/[addPunishment]).
     */
    override suspend fun setPlayerDisplayName(name: String) {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) {
            "El nombre del jugador no puede estar vacío."
        }
        settleElapsedPeriods()
        database.withTransaction {
            ensurePlayer()
            playerDao.setDisplayName(PlayerStateEntity.PLAYER_ID, trimmedName)
        }
    }

    /**
     * Decide cuándo se aplica una edición. Sin setup: inmediato. Con setup:
     * solo el día de edición guardado en `settings.editWeekday` (leído aquí,
     * dentro de la transacción del llamante; sin fila, lunes = 1), programado
     * para el día siguiente (`hoy + 1` a las 00:00; ver enum histórico
     * [ChangeScheduling.SCHEDULED_TUESDAY]). Otro día tras el setup: error
     * en español que nombra el día elegido y el siguiente, para que la UI
     * lo muestre.
     */
    private suspend fun schedulingFor(player: PlayerStateEntity): ChangeScheduling {
        if (!player.setupCompleted) return ChangeScheduling.APPLIED_IMMEDIATELY
        val editWeekday = appSettingsDao.getSettings()?.editWeekday ?: 1
        if (clock.today().dayOfWeek.value == editWeekday) {
            return ChangeScheduling.SCHEDULED_TUESDAY
        }
        val nombreDia = weekdayNameInSpanish(editWeekday)
        val nombreSiguienteDia = weekdayNameInSpanish(editWeekday % 7 + 1)
        throw IllegalStateException(
            "Solo el $nombreDia puedes crear, editar o borrar misiones, retos, caprichos, objetos " +
                "de la tienda y la misión de resurrección; lo que guardes el $nombreDia se aplicará " +
                "el $nombreSiguienteDia a las 00:00.",
        )
    }

    /** Nombre en español de un día ISO (1 = lunes … 7 = domingo). */
    private fun weekdayNameInSpanish(weekday: Int): String = when (weekday) {
        1 -> "lunes"
        2 -> "martes"
        3 -> "miércoles"
        4 -> "jueves"
        5 -> "viernes"
        6 -> "sábado"
        7 -> "domingo"
        else -> "lunes"
    }

    /** Día epoch de aplicación de un borrador hecho hoy (día de edición → día siguiente). */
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

    private fun requireTimerMinutes(verifyType: VerifyType, timerMinutes: Int) {
        require(timerMinutes >= 0) {
            "Los minutos del temporizador no pueden ser negativos (recibido: $timerMinutes)."
        }
        if (verifyType == VerifyType.TIMER) {
            require(timerMinutes >= 1) {
                "La duración del temporizador debe ser al menos 1 minuto " +
                    "(recibido: $timerMinutes)."
            }
        }
    }

    private fun missionChange(
        kind: String,
        missionId: Long? = null,
        name: String? = null,
        iconKey: String? = null,
        frequency: MissionFrequency? = null,
        targetQty: Int? = null,
        punishmentId: Long? = null,
        verifyType: VerifyType? = null,
        timerMinutes: Int? = null,
        healthKind: HealthKind? = null,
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
        verifyType = verifyType?.name,
        timerMinutes = timerMinutes,
        healthKind = healthKind?.name,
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
                        // Borradores de antes de la Fase 4 no traían estos
                        // campos (null): misión manual de siempre.
                        verifyType = change.verifyType ?: VerifyType.MANUAL.name,
                        targetQty = targetQty,
                        createdAtEpochMs = nowMs,
                        punishmentId = change.punishmentId,
                        timerMinutes = change.timerMinutes ?: 0,
                        healthKind = change.healthKind ?: HealthKind.STEPS.name,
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
                        verifyType = change.verifyType ?: existing.verifyType,
                        targetQty = change.targetQty ?: existing.targetQty,
                        punishmentId = change.punishmentId,
                        timerMinutes = change.timerMinutes ?: existing.timerMinutes,
                        healthKind = change.healthKind ?: existing.healthKind,
                    ),
                )
                if ((change.verifyType ?: existing.verifyType) != VerifyType.TIMER.name) {
                    timerSessionDao.cancelRunningForMission(missionId)
                }
            }
            PendingConfigChangeEntity.KIND_DELETE_MISSION -> {
                val missionId = change.missionId ?: return
                missionDao.deleteMission(missionId)
                timerSessionDao.cancelRunningForMission(missionId)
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
            PendingConfigChangeEntity.KIND_CREATE_CUSTOM_SHOP_ITEM -> {
                val key = change.shopItemKey ?: return
                val title = change.name ?: return
                val iconKey = change.iconKey ?: return
                val priceCoins = change.priceCoins ?: return
                val limitType = change.limitType ?: return
                val limitCount = change.limitCount ?: return
                val rarity = change.rarity ?: return
                val effectType = change.effectType ?: return
                shopItemDefDao.insertShopItemDef(
                    ShopItemDefEntity(
                        key = key,
                        title = title,
                        description = change.description.orEmpty(),
                        priceCoins = priceCoins,
                        limitType = limitType,
                        limitCount = limitCount,
                        rarity = rarity,
                        iconKey = iconKey,
                        effectType = effectType,
                        deleted = false,
                        createdAtEpochMs = nowMs,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_UPDATE_CUSTOM_SHOP_ITEM -> {
                val key = change.shopItemKey ?: return
                val existing = shopItemDefDao.getShopItemDef(key) ?: return
                shopItemDefDao.updateShopItemDef(
                    existing.copy(
                        title = change.name ?: existing.title,
                        description = change.description ?: existing.description,
                        priceCoins = change.priceCoins ?: existing.priceCoins,
                        limitType = change.limitType ?: existing.limitType,
                        limitCount = change.limitCount ?: existing.limitCount,
                        rarity = change.rarity ?: existing.rarity,
                        iconKey = change.iconKey ?: existing.iconKey,
                        effectType = change.effectType ?: existing.effectType,
                    ),
                )
            }
            PendingConfigChangeEntity.KIND_DELETE_CUSTOM_SHOP_ITEM -> {
                val key = change.shopItemKey ?: return
                val existing = shopItemDefDao.getShopItemDef(key) ?: return
                shopItemDefDao.updateShopItemDef(existing.copy(deleted = true))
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
        displayName = "",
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
        displayName = "",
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

        /** Días perfectos seguidos que necesita la semilla para florecer. */
        const val PERFECT_DAYS_FOR_SEED: Int = 3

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

        /** Milisegundos de un minuto, para calcular el fin del temporizador. */
        const val MILLIS_PER_MINUTE: Long = 60_000L
    }
}
