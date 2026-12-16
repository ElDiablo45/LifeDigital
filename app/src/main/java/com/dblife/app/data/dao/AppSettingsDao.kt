package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.AppSettingsEntity
import kotlinx.coroutines.flow.Flow

/**
 * Ajustes singleton de la app: la ruta de la imagen del personaje (BD v7),
 * el estado del chequeo de actualización (BD v9) y el día de edición
 * configurable (BD v11).
 */
@Dao
interface AppSettingsDao {

    @Query("SELECT * FROM settings WHERE id = :id")
    fun observeSettings(id: Int = AppSettingsEntity.SETTINGS_ID): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = :id")
    suspend fun getSettings(id: Int = AppSettingsEntity.SETTINGS_ID): AppSettingsEntity?

    /** Crea o sustituye la fila singleton (usar dentro de una transacción). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)
}
