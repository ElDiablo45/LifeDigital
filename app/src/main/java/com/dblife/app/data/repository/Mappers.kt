package com.dblife.app.data.repository

import com.dblife.app.data.entity.BlackCouponEntity
import com.dblife.app.data.entity.BlackItemDefEntity
import com.dblife.app.data.entity.BlackOfferEntity
import com.dblife.app.data.entity.CosmeticStateEntity
import com.dblife.app.data.entity.EffectStateEntity
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import com.dblife.app.data.entity.ReminderEntity
import com.dblife.app.data.entity.ResurrectionStateEntity
import com.dblife.app.data.entity.ShopItemDefEntity
import com.dblife.app.data.entity.TimerSessionEntity
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackItemDef
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.InventoryItem
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.CompletionOutcome
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Player
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.PunishmentDef
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopItem
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.domain.TimerSession
import com.dblife.app.domain.TimerStatus
import com.dblife.app.domain.VerifyType
import java.time.LocalDate

/** Mapping entidad Room → dominio. */
internal fun PlayerStateEntity.toDomain(): Player = Player(
    coins = coins,
    xp = xp,
    level = level,
    lives = lives,
    streakDays = streakDays,
    setupCompleted = setupCompleted,
    displayName = displayName,
)

/** Mapping entidad Room → dominio. */
internal fun MissionEntity.toDomain(): Mission = Mission(
    id = id,
    name = name,
    iconKey = iconKey,
    frequency = MissionFrequency.valueOf(frequency),
    targetQty = targetQty,
    verifyType = VerifyType.valueOf(verifyType),
    createdAtEpochMs = createdAtEpochMs,
    punishmentId = punishmentId,
    timerMinutes = timerMinutes,
    healthKind = HealthKind.valueOf(healthKind),
)

/** Mapping entidad Room → dominio. */
internal fun PunishmentDefEntity.toDomain(): PunishmentDef = PunishmentDef(
    id = id,
    name = name,
)

/** Mapping entidad Room → dominio. */
internal fun PendingPunishmentEntity.toDomain(): PendingPunishment = PendingPunishment(
    id = id,
    missionId = missionId,
    missionName = missionName,
    punishmentName = punishmentName,
    sourceFrequency = MissionFrequency.valueOf(sourceFrequency),
    sourcePeriodKey = sourcePeriodKey,
    deadlineEndExclusive = LocalDate.ofEpochDay(deadlineEndExclusiveEpochDay),
    status = PunishmentStatus.valueOf(status),
    reduced = reduced,
    warned = warned,
)

/** Mapping entidad Room → dominio (efectos de objetos del mercado). */
internal fun EffectStateEntity.toDomain(): PlayerEffects = PlayerEffects(
    xpBoostUntilEpochMs = xpBoostUntilEpochMs,
    umbrellaArmed = umbrellaArmed,
    campingRestEpochDay = campingRestEpochDay,
    seedPlantedEpochDay = seedPlantedEpochDay,
    seedPerfectDays = seedPerfectDays,
    coinsBoostUntilEpochMs = coinsBoostUntilEpochMs,
    protectedEpochDay = protectedEpochDay,
)

/**
 * Mapping entidad Room → dominio (objeto propio de tienda, BD v10). Para una
 * clave mensual, `weeklyLimit` refleja `limitCount` por compatibilidad; la
 * compra manda con [ShopItem.limitType]/[ShopItem.limitCount].
 */
internal fun ShopItemDefEntity.toDomain(): ShopItem = ShopItem(
    key = key,
    title = title,
    description = description,
    priceCoins = priceCoins,
    weeklyLimit = limitCount,
    iconKey = iconKey,
    rarity = ShopRarity.valueOf(rarity),
    effectType = ShopEffectType.valueOf(effectType),
    limitType = BlackLimitType.valueOf(limitType),
    limitCount = limitCount,
)

/** Mapping entidad Room → dominio. */
internal fun InventoryItemEntity.toDomain(): InventoryItem = InventoryItem(
    itemKey = itemKey,
    quantity = quantity,
)

/** Mapping entidad Room → dominio. */
internal fun ResurrectionStateEntity.toDomain(): ResurrectionMission = ResurrectionMission(
    name = name,
    iconKey = iconKey,
    targetQty = targetQty,
    verifyType = VerifyType.valueOf(verifyType),
    currentQty = currentQty,
)

/** Mapping entidad Room → dominio (capricho del mercado negro). */
internal fun BlackItemDefEntity.toDomain(): BlackItemDef = BlackItemDef(
    id = id,
    name = name,
    iconKey = iconKey,
    priceCoins = priceCoins,
    limitType = BlackLimitType.valueOf(limitType),
)

/** Mapping entidad Room → dominio (oferta diaria del mercado negro). */
internal fun BlackOfferEntity.toDomain(): BlackOffer = BlackOffer(
    id = id,
    dateKey = dateKey,
    blackItemId = blackItemId,
    itemName = itemName,
    iconKey = iconKey,
    priceCoins = priceCoins,
    limitType = BlackLimitType.valueOf(limitType),
)

/** Mapping entidad Room → dominio (vale del mercado negro). */
internal fun BlackCouponEntity.toDomain(): BlackCoupon = BlackCoupon(
    id = id,
    offerId = offerId,
    blackItemId = blackItemId,
    itemName = itemName,
    iconKey = iconKey,
    priceCoins = priceCoins,
    purchasedAtEpochMs = purchasedAtEpochMs,
    enjoyedAtEpochMs = enjoyedAtEpochMs,
)

/** Mapping entidad Room → dominio (sesión de temporizador, Fase 4). */
internal fun TimerSessionEntity.toDomain(): TimerSession = TimerSession(
    id = id,
    missionId = missionId,
    startedAtEpochMs = startedAtEpochMs,
    endsAtEpochMs = endsAtEpochMs,
    status = TimerStatus.valueOf(status),
    endsAtElapsedRealtimeMs = endsAtElapsedRealtimeMs,
    bootCount = bootCount,
)

/** Mapping entidad Room → dominio (recordatorio, Fase 4; el nombre se resuelve en vivo). */
internal fun ReminderEntity.toDomain(missionName: String?): Reminder = Reminder(
    id = id,
    missionId = missionId,
    missionName = missionName,
    timeMinutesOfDay = timeMinutesOfDay,
    enabled = enabled,
)

/** Mapping entidad Room → dominio (personalización equipada, Fase 5). */
internal fun CosmeticStateEntity.toDomain(): CosmeticState = CosmeticState(
    equippedClothes = equippedClothes,
    equippedAccessory = equippedAccessory,
)

/** Resultado de progreso de la misión de resurrección (nunca paga monedas). */
internal fun resurrectionOutcome(newQty: Int, justCompleted: Boolean): CompletionOutcome =
    CompletionOutcome(newQty = newQty, justCompleted = justCompleted, coinsAwarded = 0)
