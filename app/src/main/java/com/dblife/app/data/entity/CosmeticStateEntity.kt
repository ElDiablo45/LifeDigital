package com.dblife.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila singleton de la personalización equipada (Fase 5, BD v6): el atuendo
 * ([equippedClothes], clave de [com.dblife.app.domain.CosmeticCatalog]) y el
 * accesorio equipado ([equippedAccessory], null si no hay ninguno). Siempre
 * `id = 1`. El `defaultValue` SQL de `equippedClothes` es imprescindible
 * para que la migración 5→6 (`DEFAULT 'rogue'`) coincida con el esquema
 * que Room espera.
 */
@Entity(tableName = "cosmetic_state")
data class CosmeticStateEntity(
    @PrimaryKey val id: Int = COSMETIC_ID,
    @ColumnInfo(defaultValue = "'rogue'") val equippedClothes: String = "rogue",
    val equippedAccessory: String? = null,
) {
    companion object {
        const val COSMETIC_ID: Int = 1
    }
}
