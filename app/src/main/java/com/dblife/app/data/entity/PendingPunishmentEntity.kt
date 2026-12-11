package com.dblife.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Castigo generado por fallar un periodo (Fase 2).
 *
 * Guarda foto del nombre de la misión y del reto (`missionName`,
 * `punishmentName`): aunque luego se edite o borre la misión o el reto,
 * el castigo ya generado conserva su título. El plazo se guarda como día
 * epoch (`deadlineEndExclusiveEpochDay`), sin conversores.
 */
@Entity(tableName = "pending_punishments")
data class PendingPunishmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val punishmentId: Long?,
    val missionName: String,
    val punishmentName: String,
    val sourceFrequency: String,
    val sourcePeriodKey: String,
    val deadlineEndExclusiveEpochDay: Long,
    val status: String,
    val generatedAtEpochMs: Long,
    val resolvedAtEpochMs: Long? = null,
    /**
     * Rediseño del Mercado (v4): botas ligeras aplicadas. Última columna y
     * con `defaultValue` SQL para que la migración 3→4 (`DEFAULT 0`)
     * coincida con el esquema que Room espera.
     */
    @ColumnInfo(defaultValue = "0") val reduced: Boolean = false,
    /**
     * Fase 4: el aviso de «castigo a punto de vencer» ya se consumió (lo
     * marca `consumePunishmentWarning`, y la liquidación al programar un
     * aviso inmediato). Última columna junto a [warningScheduled]: la
     * migración 4→5 las añade en este orden con `DEFAULT 0`.
     */
    @ColumnInfo(defaultValue = "0") val warned: Boolean = false,
    /**
     * Fase 4 (interno, no expuesto en el dominio): el aviso ya se programó
     * en el scheduler. Evita duplicar la programación al repetir la
     * liquidación mientras el aviso futuro aún no se consumió (`warned`
     * sigue a false hasta que el receiver lo consume).
     */
    @ColumnInfo(defaultValue = "0") val warningScheduled: Boolean = false,
)
