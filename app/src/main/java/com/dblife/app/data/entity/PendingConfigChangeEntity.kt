package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Borrador de edición hecho el día de edición tras el setup (Fase 2; Fase 3
 * añade los caprichos del mercado negro): se aplica al día siguiente
 * (`applyEpochDay` = día siguiente en día epoch). [kind] decide qué campos usar:
 * CREATE_MISSION/UPDATE_MISSION llevan misión completa; DELETE_MISSION solo
 * `missionId`; ADD_PUNISHMENT solo `name`; DELETE_PUNISHMENT solo
 * `punishmentId`; SAVE_RESURRECTION lleva `name`/`iconKey`/`targetQty`;
 * ADD_BLACK_ITEM/UPDATE_BLACK_ITEM llevan `name`/`iconKey`/`priceCoins`/
 * `limitType` (UPDATE además `blackItemId`); DELETE_BLACK_ITEM solo
 * `blackItemId`.
 *
 * Las columnas de capricho van al final a propósito: la migración 2→3 las
 * añade con `ALTER TABLE ... ADD COLUMN` (quedan al final también en las BD
 * migradas) y Room valida el esquema contra las BD migradas.
 */
@Entity(tableName = "pending_config_changes")
data class PendingConfigChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val missionId: Long? = null,
    val name: String? = null,
    val iconKey: String? = null,
    val frequency: String? = null,
    val targetQty: Int? = null,
    val punishmentId: Long? = null,
    val applyEpochDay: Long,
    val createdAtEpochMs: Long,
    /** Fase 3: capricho afectado por ADD/UPDATE/DELETE_BLACK_ITEM. */
    val blackItemId: Long? = null,
    /** Fase 3: precio del capricho en ADD/UPDATE_BLACK_ITEM (dato del usuario). */
    val priceCoins: Int? = null,
    /** Fase 3: límite del capricho (WEEKLY/MONTHLY) en ADD/UPDATE_BLACK_ITEM. */
    val limitType: String? = null,
    /**
     * Fase 4: cómo se comprueba la misión en CREATE/UPDATE_MISSION
     * (MANUAL/TIMER/HEALTH_CONNECT); null en borradores antiguos = MANUAL.
     * Como las de la Fase 3, van al final y anulables, sin valor por
     * defecto: la migración 4→5 las añade con ALTER TABLE.
     */
    val verifyType: String? = null,
    /** Fase 4: duración del temporizador en CREATE/UPDATE_MISSION. */
    val timerMinutes: Int? = null,
    /** Fase 4: tipo de salud (STEPS/EXERCISE) en CREATE/UPDATE_MISSION. */
    val healthKind: String? = null,
    /**
     * BD v10: objeto propio afectado por CREATE/UPDATE/DELETE_CUSTOM_SHOP_ITEM
     * (en CREATE es la clave `custom_<uuid>` pregenerada que se insertará al
     * día siguiente). Van al final y anulables, sin valor por defecto: la migración
     * 9→10 las añade con ALTER TABLE y los borradores antiguos quedan en null.
     */
    val shopItemKey: String? = null,
    /** BD v10: descripción del objeto propio en CREATE/UPDATE. */
    val description: String? = null,
    /** BD v10: nº de límite del objeto propio en CREATE/UPDATE (1..5 semanal / 1..3 mensual). */
    val limitCount: Int? = null,
    /** BD v10: rareza del objeto propio (nombre del enum de dominio). */
    val rarity: String? = null,
    /** BD v10: efecto del objeto propio (nombre del enum de dominio). */
    val effectType: String? = null,
) {
    companion object {
        const val KIND_CREATE_MISSION: String = "CREATE_MISSION"
        const val KIND_UPDATE_MISSION: String = "UPDATE_MISSION"
        const val KIND_DELETE_MISSION: String = "DELETE_MISSION"
        const val KIND_ADD_PUNISHMENT: String = "ADD_PUNISHMENT"
        const val KIND_DELETE_PUNISHMENT: String = "DELETE_PUNISHMENT"
        const val KIND_SAVE_RESURRECTION: String = "SAVE_RESURRECTION"
        const val KIND_ADD_BLACK_ITEM: String = "ADD_BLACK_ITEM"
        const val KIND_UPDATE_BLACK_ITEM: String = "UPDATE_BLACK_ITEM"
        const val KIND_DELETE_BLACK_ITEM: String = "DELETE_BLACK_ITEM"
        const val KIND_CREATE_CUSTOM_SHOP_ITEM: String = "CREATE_CUSTOM_SHOP_ITEM"
        const val KIND_UPDATE_CUSTOM_SHOP_ITEM: String = "UPDATE_CUSTOM_SHOP_ITEM"
        const val KIND_DELETE_CUSTOM_SHOP_ITEM: String = "DELETE_CUSTOM_SHOP_ITEM"
    }
}
