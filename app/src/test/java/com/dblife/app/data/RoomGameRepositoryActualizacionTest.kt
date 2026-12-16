package com.dblife.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dblife.app.core.FakeClock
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
import com.dblife.app.domain.MissionFrequency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tests del estado del chequeo de actualización (BD v9): columnas
 * `settings.lastUpdateCheckEpochMs` y `settings.dismissedUpdateVersionCode`
 * (Robolectric, Room en memoria y [FakeClock]). Sin fila todavía ambos
 * valores son 0; guardar hace upsert singleton sin pisar la otra columna ni
 * `characterImagePath`. Los setters liquidan primero, como
 * `setCharacterImagePath`. Migraciones 8→9 y cadena 1→…→9 con ficheros
 * reales. El «hoy» lo manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryActualizacionTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var repository: RoomGameRepository

    // Lunes 2026-12-07 (la semana ISO es lunes–domingo).
    private val lunes = LocalDate.of(2026, 12, 7)
    private val zona: ZoneId = ZoneId.systemDefault()

    private val rutaImagen =
        "/data/user/0/com.dblife.app/files/character_image.png"
    private val otraRuta =
        "/data/user/0/com.dblife.app/files/character_image.jpg"

    private val timestampChequeo = 1_796_342_400_000L
    private val otroTimestampChequeo = 1_796_428_800_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(lunes)
        irA(lunes, 8, 0)
        repository = RoomGameRepository(database, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** Mueve el reloj falso a la fecha y hora indicadas, en la zona de los tests. */
    private fun irA(fecha: LocalDate, hora: Int = 8, minuto: Int = 0) {
        clock.date = fecha
        clock.instant = LocalDateTime.of(fecha, LocalTime.of(hora, minuto))
            .atZone(zona).toInstant()
    }

    // ------------------------------------------------------------------
    // Defectos y guardado (BD en memoria)
    // ------------------------------------------------------------------

    @Test
    fun porDefectoSinFilaAmbosValoresDelChequeoSonCero() = runBlocking {
        assertEquals(0L, repository.lastUpdateCheckEpochMs.first())
        assertEquals(0, repository.dismissedUpdateVersionCode.first())
    }

    @Test
    fun guardarTimestampDelChequeoPersisteYSeRelee() = runBlocking {
        repository.setLastUpdateCheckEpochMs(timestampChequeo)
        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())

        // Un repositorio nuevo sobre la MISMA base ve el valor persistido.
        val relectura = RoomGameRepository(database, clock)
        assertEquals(timestampChequeo, relectura.lastUpdateCheckEpochMs.first())
        // La otra columna sigue a 0 y la ruta del personaje sigue null.
        assertEquals(0, relectura.dismissedUpdateVersionCode.first())
        assertNull(relectura.characterImagePath.first())
    }

    @Test
    fun guardarVersionDescartadaPersisteYSeRelee() = runBlocking {
        repository.setDismissedUpdateVersionCode(2)
        assertEquals(2, repository.dismissedUpdateVersionCode.first())

        // Un repositorio nuevo sobre la MISMA base ve el valor persistido.
        val relectura = RoomGameRepository(database, clock)
        assertEquals(2, relectura.dismissedUpdateVersionCode.first())
        // La otra columna sigue a 0 y la ruta del personaje sigue null.
        assertEquals(0L, relectura.lastUpdateCheckEpochMs.first())
        assertNull(relectura.characterImagePath.first())
    }

    @Test
    fun sobrescribirAmbosSinPerderLaRutaDelPersonajeGuardadaAntes() = runBlocking {
        repository.setCharacterImagePath(rutaImagen)
        repository.setLastUpdateCheckEpochMs(timestampChequeo)
        repository.setDismissedUpdateVersionCode(2)

        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(2, repository.dismissedUpdateVersionCode.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())

        // Sobrescribir el timestamp no pisa ni el descartado ni la ruta.
        repository.setLastUpdateCheckEpochMs(otroTimestampChequeo)
        assertEquals(otroTimestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(2, repository.dismissedUpdateVersionCode.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())

        // Sobrescribir el descartado no pisa ni el timestamp ni la ruta.
        repository.setDismissedUpdateVersionCode(3)
        assertEquals(otroTimestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(3, repository.dismissedUpdateVersionCode.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())

        // Y un repositorio nuevo sobre la misma base lo ve todo igual.
        val relectura = RoomGameRepository(database, clock)
        assertEquals(otroTimestampChequeo, relectura.lastUpdateCheckEpochMs.first())
        assertEquals(3, relectura.dismissedUpdateVersionCode.first())
        assertEquals(rutaImagen, relectura.characterImagePath.first())
    }

    @Test
    fun cambiarLaRutaDelPersonajeNoPisaElEstadoDelChequeo() = runBlocking {
        repository.setLastUpdateCheckEpochMs(timestampChequeo)
        repository.setDismissedUpdateVersionCode(2)

        repository.setCharacterImagePath(otraRuta)

        assertEquals(otraRuta, repository.characterImagePath.first())
        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(2, repository.dismissedUpdateVersionCode.first())
    }

    /**
     * Decisión de liquidación: los setters del chequeo siguen la convención
     * de `setCharacterImagePath` (y `equipCosmetic`): liquidan los periodos
     * vencidos ANTES de guardar, aunque el estado del chequeo no tenga
     * efecto de juego. Aquí el lunes cerrado sin completar genera su
     * castigo pendiente al guardar el timestamp.
     */
    @Test
    fun guardarTimestampDelChequeoLiquidaLosPeriodosVencidosAntes() = runBlocking {
        val resultado = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
        )
        assertTrue(resultado.missionId != null)

        irA(lunes.plusDays(1), 8, 0) // martes: el lunes ya cerró sin completar
        repository.setLastUpdateCheckEpochMs(timestampChequeo)

        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(1, repository.punishments.first().size)
    }

    // ------------------------------------------------------------------
    // Migración 8→9 y cadena 1→…→9 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV8A9ConservaDatosYLasColumnasNuevasNacenACero() {
        val nombreBd = "lifedigital-migracion-8a9-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV8(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, " +
                    "setupCompleted, displayName) " +
                    "VALUES (1, 66, 20, 2, 4, 5, 1, 'Alex')",
            )
            db.execSQL(
                "INSERT INTO settings (id, characterImagePath) " +
                    "VALUES (1, '/data/user/0/com.dblife.app/files/character_image.png')",
            )
            db.version = 8
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(66, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(jugador.setupCompleted)
                assertEquals("Alex", jugador.displayName)

                assertEquals(rutaImagen, repo.characterImagePath.first())
                // Las columnas nuevas nacen a 0 en las partidas anteriores.
                assertEquals(0L, repo.lastUpdateCheckEpochMs.first())
                assertEquals(0, repo.dismissedUpdateVersionCode.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: `settings` gana las dos columnas INTEGER
        // NOT NULL DEFAULT 0 del chequeo (y `editWeekday` en la v11) al
        // final y la fila conserva la ruta con ceros.
        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                val nombres = mutableListOf<String>()
                val tipos = mutableMapOf<String, String>()
                val noNulos = mutableMapOf<String, Int>()
                val defectos = mutableMapOf<String, String?>()
                db.rawQuery("PRAGMA table_info(settings)", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val nombre = cursor.getString(1)
                        nombres += nombre
                        tipos[nombre] = cursor.getString(2)
                        noNulos[nombre] = cursor.getInt(3)
                        defectos[nombre] =
                            if (cursor.isNull(4)) null else cursor.getString(4)
                    }
                }
                assertEquals(
                    listOf(
                        "id", "characterImagePath",
                        "lastUpdateCheckEpochMs", "dismissedUpdateVersionCode",
                        "editWeekday",
                    ),
                    nombres,
                )
                assertEquals("INTEGER", tipos["lastUpdateCheckEpochMs"])
                assertEquals(1, noNulos["lastUpdateCheckEpochMs"])
                assertEquals("0", defectos["lastUpdateCheckEpochMs"])
                assertEquals("INTEGER", tipos["dismissedUpdateVersionCode"])
                assertEquals(1, noNulos["dismissedUpdateVersionCode"])
                assertEquals("0", defectos["dismissedUpdateVersionCode"])

                db.rawQuery(
                    "SELECT characterImagePath, lastUpdateCheckEpochMs, " +
                        "dismissedUpdateVersionCode FROM settings WHERE id = 1",
                    null,
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(rutaImagen, cursor.getString(0))
                    assertEquals(0L, cursor.getLong(1))
                    assertEquals(0, cursor.getInt(2))
                }
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A9ConservaJugadorYMisionesYElChequeoACero() {
        val nombreBd = "lifedigital-migracion-1a9-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            // Esquema v1 exacto (el que generó la Fase 1).
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `player_state` (`id` INTEGER NOT NULL, " +
                    "`coins` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                    "`lives` INTEGER NOT NULL, `streakDays` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `missions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                    "`verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mission_completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `qty` INTEGER NOT NULL, " +
                    "`rewarded` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_mission_completions_missionId_periodKey` " +
                    "ON `mission_completions` (`missionId`, `periodKey`)",
            )
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays) " +
                    "VALUES (1, 77, 12, 2, 4, 3)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, createdAtEpochMs) " +
                    "VALUES ('Beber agua', 'water', 'DAILY', 'MANUAL', 2, 1796342400000)",
            )
            db.version = 1
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(77, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(!jugador.setupCompleted)
                assertEquals("", jugador.displayName)
                assertEquals("Beber agua", repo.missions.first().single().mission.name)
                assertNull(repo.characterImagePath.first())
                assertEquals(0L, repo.lastUpdateCheckEpochMs.first())
                assertEquals(0, repo.dismissedUpdateVersionCode.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v8 exacto (v7 + `player_state.displayName` de la v8), sin datos. */
    private fun crearEsquemaV8(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `player_state` (`id` INTEGER NOT NULL, " +
                "`coins` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                "`lives` INTEGER NOT NULL, `streakDays` INTEGER NOT NULL, " +
                "`setupCompleted` INTEGER NOT NULL DEFAULT 0, " +
                "`displayName` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `missions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                "`verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, `punishmentId` INTEGER, " +
                "`timerMinutes` INTEGER NOT NULL DEFAULT 0, " +
                "`healthKind` TEXT NOT NULL DEFAULT 'STEPS')",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `mission_completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `qty` INTEGER NOT NULL, " +
                "`rewarded` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_mission_completions_missionId_periodKey` " +
                "ON `mission_completions` (`missionId`, `periodKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `punishment_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_punishments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `punishmentId` INTEGER, `missionName` TEXT NOT NULL, " +
                "`punishmentName` TEXT NOT NULL, `sourceFrequency` TEXT NOT NULL, `sourcePeriodKey` TEXT NOT NULL, " +
                "`deadlineEndExclusiveEpochDay` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`generatedAtEpochMs` INTEGER NOT NULL, `resolvedAtEpochMs` INTEGER, " +
                "`reduced` INTEGER NOT NULL DEFAULT 0, `warned` INTEGER NOT NULL DEFAULT 0, " +
                "`warningScheduled` INTEGER NOT NULL DEFAULT 0)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `period_settlements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `settledAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_settlements_missionId_periodKey` " +
                "ON `period_settlements` (`missionId`, `periodKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inventory_items` (`itemKey` TEXT NOT NULL, " +
                "`quantity` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`itemKey`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`itemKey` TEXT NOT NULL, `pricePaid` INTEGER NOT NULL, `idempotencyKey` TEXT NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_logs_idempotencyKey` " +
                "ON `purchase_logs` (`idempotencyKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `resurrection_state` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, " +
                "`currentQty` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_config_changes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`kind` TEXT NOT NULL, `missionId` INTEGER, `name` TEXT, `iconKey` TEXT, `frequency` TEXT, " +
                "`targetQty` INTEGER, `punishmentId` INTEGER, `applyEpochDay` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, `blackItemId` INTEGER, `priceCoins` INTEGER, " +
                "`limitType` TEXT, `verifyType` TEXT, `timerMinutes` INTEGER, `healthKind` TEXT)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_item_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`limitType` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_offers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`dateKey` TEXT NOT NULL, `blackItemId` INTEGER NOT NULL, `itemName` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, `limitType` TEXT NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_offers_dateKey` ON `black_offers` (`dateKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_coupons` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`offerId` INTEGER NOT NULL, `purchaseLogId` INTEGER NOT NULL, `blackItemId` INTEGER NOT NULL, " +
                "`itemName` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL, `enjoyedAtEpochMs` INTEGER)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_coupons_offerId` ON `black_coupons` (`offerId`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `effect_state` (`id` INTEGER NOT NULL, " +
                "`xpBoostUntilEpochMs` INTEGER, `umbrellaArmed` INTEGER NOT NULL, " +
                "`campingRestEpochDay` INTEGER, `seedPlantedEpochDay` INTEGER, " +
                "`seedPerfectDays` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `timer_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `startedAtEpochMs` INTEGER NOT NULL, " +
                "`endsAtEpochMs` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`endsAtElapsedRealtimeMs` INTEGER NOT NULL, `bootCount` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER, `timeMinutesOfDay` INTEGER NOT NULL, " +
                "`enabled` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cosmetic_state` (`id` INTEGER NOT NULL, " +
                "`equippedClothes` TEXT NOT NULL DEFAULT 'rogue', " +
                "`equippedAccessory` TEXT, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, " +
                "`characterImagePath` TEXT, PRIMARY KEY(`id`))",
        )
    }
}
