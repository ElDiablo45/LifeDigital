package com.dblife.app.data.repository

import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import com.dblife.app.data.entity.ResurrectionStateEntity
import com.dblife.app.domain.InventoryItem
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.CompletionOutcome
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Player
import com.dblife.app.domain.PunishmentDef
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.ResurrectionMission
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

/** Resultado de progreso de la misión de resurrección (nunca paga monedas). */
internal fun resurrectionOutcome(newQty: Int, justCompleted: Boolean): CompletionOutcome =
    CompletionOutcome(newQty = newQty, justCompleted = justCompleted, coinsAwarded = 0)
