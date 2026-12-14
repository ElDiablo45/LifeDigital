package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila singleton de ajustes de la app (BD v7): la ruta absoluta en
 * almacenamiento interno de la imagen que el usuario coloca como personaje
 * en Inicio ([characterImagePath], null si no ha puesto ninguna o la quitó).
 * Siempre `id = 1`, igual que [CosmeticStateEntity]. La fila puede no
 * existir todavía: en ese caso la ruta se entiende null.
 */
@Entity(tableName = "settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SETTINGS_ID,
    val characterImagePath: String? = null,
) {
    companion object {
        const val SETTINGS_ID: Int = 1
    }
}
