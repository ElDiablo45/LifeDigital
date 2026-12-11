package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Borrador de edición hecho un lunes tras el setup (Fase 2): se aplica el
 * martes (`applyEpochDay` = martes en día epoch). [kind] decide qué campos
 * usar: CREATE_MISSION/UPDATE_MISSION llevan misión completa; DELETE_MISSION
 * solo `missionId`; ADD_PUNISHMENT solo `name`; DELETE_PUNISHMENT solo
 * `punishmentId`; SAVE_RESURRECTION lleva `name`/`iconKey`/`targetQty`.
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
) {
    companion object {
        const val KIND_CREATE_MISSION: String = "CREATE_MISSION"
        const val KIND_UPDATE_MISSION: String = "UPDATE_MISSION"
        const val KIND_DELETE_MISSION: String = "DELETE_MISSION"
        const val KIND_ADD_PUNISHMENT: String = "ADD_PUNISHMENT"
        const val KIND_DELETE_PUNISHMENT: String = "DELETE_PUNISHMENT"
        const val KIND_SAVE_RESURRECTION: String = "SAVE_RESURRECTION"
    }
}
