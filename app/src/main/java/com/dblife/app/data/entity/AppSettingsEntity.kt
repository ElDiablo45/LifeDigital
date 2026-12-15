package com.dblife.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila singleton de ajustes de la app (BD v7; columnas del chequeo de
 * actualización en la v9; día de edición configurable en la v11): la ruta
 * absoluta en almacenamiento interno de la imagen que el usuario coloca
 * como personaje en Inicio ([characterImagePath], null si no ha puesto
 * ninguna o la quitó), el estado del chequeo de actualización
 * ([lastUpdateCheckEpochMs], [dismissedUpdateVersionCode], 0 si aún no se
 * ha comprobado o descartado ninguna versión) y el día de la semana en
 * que se pueden hacer cambios de configuración ([editWeekday], ISO
 * 1 = lunes … 7 = domingo; 1 por defecto). Siempre `id = 1`, igual que
 * [CosmeticStateEntity]. La fila puede no existir todavía: en ese caso la
 * ruta se entiende null, el estado del chequeo cero y el día de edición,
 * lunes (1).
 *
 * Los `defaultValue` SQL (`0` en la v9, `1` en la v11) son imprescindibles
 * para que las migraciones 8→9 (`DEFAULT 0`) y 10→11 (`DEFAULT 1`)
 * coincidan con el esquema que Room espera en la v9 y en la v11.
 */
@Entity(tableName = "settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SETTINGS_ID,
    val characterImagePath: String? = null,
    @ColumnInfo(defaultValue = "0") val lastUpdateCheckEpochMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val dismissedUpdateVersionCode: Int = 0,
    @ColumnInfo(defaultValue = "1") val editWeekday: Int = 1,
) {
    companion object {
        const val SETTINGS_ID: Int = 1
    }
}
