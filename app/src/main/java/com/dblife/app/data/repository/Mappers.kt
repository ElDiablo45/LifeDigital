package com.dblife.app.data.repository

import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.Player
import com.dblife.app.domain.VerifyType

/** Mapping entidad Room → dominio. */
internal fun PlayerStateEntity.toDomain(): Player = Player(
    coins = coins,
    xp = xp,
    level = level,
    lives = lives,
    streakDays = streakDays,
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
)
