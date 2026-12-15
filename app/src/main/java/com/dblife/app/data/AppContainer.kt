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
import com.dblife.app.data.db.MIGRATION_5_6
import com.dblife.app.data.db.MIGRATION_6_7
import com.dblife.app.data.db.MIGRATION_7_8
import com.dblife.app.data.db.MIGRATION_8_9
import com.dblife.app.data.db.MIGRATION_9_10
import com.dblife.app.data.db.MIGRATION_10_11
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.NoOpHealthDataSource
import com.dblife.app.domain.NoOpReminderScheduler
import com.dblife.app.domain.ReminderScheduler

/**
 * Contenedor manual de dependencias de datos/dominio (Fase 1: sin Hilt).
 *
 * El agente principal lo conectará en `LifeDigitalApp`:
 * `AppContainer.create(applicationContext)`.
 *
 * Fase 4: la fuente de salud y el programador de alarmas se inyectan con
 * defaults NoOp (tests y humos sin sistema real). La app real pasa las
 * implementaciones de `system/` desde `LifeDigitalApp`; sus constructores
 * son ligeros (el cliente de Health Connect es perezoso), así que crear el
 * contenedor sigue siendo seguro en Robolectric.
 */
class AppContainer private constructor(
    val repository: GameRepository,
) {

    companion object {
        fun create(
            context: Context,
            clock: Clock = SystemClock(context),
            healthDataSource: HealthDataSource = NoOpHealthDataSource,
            reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
        ): AppContainer {
            val database = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
                MIGRATION_10_11,
            )
                .build()
            return AppContainer(
                RoomGameRepository(database, clock, healthDataSource, reminderScheduler),
            )
        }

        private const val DATABASE_NAME: String = "lifedigital.db"
    }
}
