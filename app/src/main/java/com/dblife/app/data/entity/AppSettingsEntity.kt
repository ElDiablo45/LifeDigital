package com.dblife.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila singleton de ajustes de la app (BD v7; columnas del chequeo de
 * actualización en la v9): la ruta absoluta en almacenamiento interno de la
 * imagen que el usuario coloca como personaje en Inicio
 * ([characterImagePath], null si no ha puesto ninguna o la quitó) y el
 * estado del chequeo de actualización ([lastUpdateCheckEpochMs],
 * [dismissedUpdateVersionCode], 0 si aún no se ha comprobado o descartado
 * ninguna versión). Siempre `id = 1`, igual que [CosmeticStateEntity]. La
 * fila puede no existir todavía: en ese caso la ruta se entiende null y el
 * estado del chequeo, cero.
 *
 * Los `defaultValue` SQL (`0`) son imprescindibles para que la migración
 * 8→9 (`DEFAULT 0`) coincida con el esquema que Room espera en la v9.
 */
@Entity(tableName = "settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SETTINGS_ID,
    val characterImagePath: String? = null,
    @ColumnInfo(defaultValue = "0") val lastUpdateCheckEpochMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val dismissedUpdateVersionCode: Int = 0,
) {
    companion object {
        const val SETTINGS_ID: Int = 1
    }
}
