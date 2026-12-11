package com.dblife.app.data

import android.content.Context
import androidx.room.Room
import com.dblife.app.core.Clock
import com.dblife.app.core.SystemClock
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.db.MIGRATION_1_2
import com.dblife.app.data.db.MIGRATION_2_3
import com.dblife.app.data.db.MIGRATION_3_4
import com.dblife.app.data.db.MIGRATION_4_5
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.GameRepository

/**
 * Contenedor manual de dependencias de datos/dominio (Fase 1: sin Hilt).
 *
 * El agente principal lo conectará en `LifeDigitalApp`:
 * `AppContainer.create(applicationContext)`.
 */
class AppContainer private constructor(
    val repository: GameRepository,
) {

    companion object {
        fun create(context: Context, clock: Clock = SystemClock()): AppContainer {
            val database = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
            return AppContainer(RoomGameRepository(database, clock))
        }

        private const val DATABASE_NAME: String = "lifedigital.db"
    }
}
