package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Reto castigo configurable por el usuario (Fase 2, tabla nueva en v2). */
@Entity(tableName = "punishment_defs")
data class PunishmentDefEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtEpochMs: Long,
)
