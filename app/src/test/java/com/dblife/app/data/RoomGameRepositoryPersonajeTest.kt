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
import com.dblife.app.domain.CosmeticState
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
 * Tests de la imagen del personaje (BD v7): tabla singleton `settings` con la
 * ruta `characterImagePath` (Robolectric, Room en memoria y [FakeClock]).
 * Sin fila todavía el Flow emite null; guardar hace upsert y `null` quita la
 * imagen. El setter liquida primero, como `equipCosmetic`. Migraciones 6→7
 * y cadena 1→…→7 con ficheros reales. El «hoy» lo manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryPersonajeTest {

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
    // Guardar / quitar la ruta (BD en memoria)
    // ------------------------------------------------------------------

    @Test
    fun porDefectoSinFilaLaRutaDelPersonajeEsNull() = runBlocking {
        assertNull(repository.characterImagePath.first())
    }

    @Test
    fun guardarRutaPersisteYSeReleeYSobrescribe() = runBlocking {
        repository.setCharacterImagePath(rutaImagen)
        assertEquals(rutaImagen, repository.characterImagePath.first())

        // Un repositorio nuevo sobre la MISMA base ve la ruta persistida.
        val relectura = RoomGameRepository(database, clock)
        assertEquals(rutaImagen, relectura.characterImagePath.first())

        // Guardar otra ruta sobrescribe la singleton (upsert, una sola fila).
        repository.setCharacterImagePath(otraRuta)
        assertEquals(otraRuta, repository.characterImagePath.first())
    }

    @Test
    fun quitarImagenConNullPersisteYSeReleeNull() = runBlocking {
        repository.setCharacterImagePath(rutaImagen)
        assertEquals(rutaImagen, repository.characterImagePath.first())

        repository.setCharacterImagePath(null)
        assertNull(repository.characterImagePath.first())

        // Y la relectura con un repositorio nuevo también es null.
        val relectura = RoomGameRepository(database, clock)
        assertNull(relectura.characterImagePath.first())
    }

    /**
     * Decisión de liquidación: `setCharacterImagePath` sigue la convención de
     * las demás mutaciones de estado (p. ej. `equipCosmetic`): liquida los
     * periodos vencidos ANTES de aplicar, aunque la ruta no tenga efecto de
     * juego. Aquí el lunes cerrado sin completar genera su castigo pendiente.
     */
    @Test
    fun guardarRutaLiquidaLosPeriodosVencidosAntes() = runBlocking {
        val resultado = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
        )
        assertTrue(resultado.missionId != null)

        irA(lunes.plusDays(1), 8, 0) // martes: el lunes ya cerró sin completar
        repository.setCharacterImagePath(rutaImagen)

        assertEquals(rutaImagen, repository.characterImagePath.first())
        assertEquals(1, repository.punishments.first().size)
    }

    // ------------------------------------------------------------------
    // Migraciones 6→7 y cadena 1→…→7 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV6A7ConservaDatosYLaRutaQuedaNull() {
        val nombreBd = "lifedigital-migracion-6a7-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV6(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, setupCompleted) " +
                    "VALUES (1, 55, 3, 1, 4, 2, 1)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, " +
                    "createdAtEpochMs, punishmentId, timerMinutes, healthKind) " +
                    "VALUES ('Meditar', 'moon', 'DAILY', 'TIMER', 2, 1796342400000, NULL, 25, 'STEPS')",
            )
            db.execSQL(
                "INSERT INTO inventory_items (itemKey, quantity, updatedAtEpochMs) " +
                    "VALUES ('shield', 2, 1796342400000)",
            )
            db.execSQL(
                "INSERT INTO cosmetic_state (id, equippedClothes, equippedAccessory) " +
                    "VALUES (1, 'knight', 'hat')",
            )
            db.version = 6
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
                assertEquals(55, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(jugador.setupCompleted)

                val mision = repo.missions.first().single().mission
                assertEquals("Meditar", mision.name)
                assertEquals(25, mision.timerMinutes)
                assertEquals(2, repo.inventory.first().single().quantity)
                assertEquals(
                    CosmeticState(equippedClothes = "knight", equippedAccessory = "hat"),
                    repo.cosmetics.first(),
                )

                // Sin fila en `settings`: la ruta es null tras migrar, sin romper nada.
                assertNull(repo.characterImagePath.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: la tabla `settings` existe con sus columnas.
        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                val tablas = mutableSetOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table'", null,
                ).use { cursor ->
                    while (cursor.moveToNext()) tablas += cursor.getString(0)
                }
                assertTrue("settings" in tablas)

                val columnas = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(settings)", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        columnas += cursor.getString(1)
                    }
                }
                // La cadena llega hasta la v11: `settings` gana al final las
                // columnas del chequeo de actualización (v9) y el día de
                // edición `editWeekday` (v11).
                assertEquals(
                    listOf(
                        "id", "characterImagePath",
                        "lastUpdateCheckEpochMs", "dismissedUpdateVersionCode",
                        "editWeekday",
                    ),
                    columnas,
                )
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A7ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a7-test.db"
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
                assertEquals("Beber agua", repo.missions.first().single().mission.name)
                assertEquals(0, repo.missions.first().single().mission.timerMinutes)
                assertEquals(CosmeticState(), repo.cosmetics.first())
                assertNull(repo.characterImagePath.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v6 exacto (v5 + `cosmetic_state` de la Fase 5), sin datos. */
    private fun crearEsquemaV6(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `player_state` (`id` INTEGER NOT NULL, " +
                "`coins` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                "`lives` INTEGER NOT NULL, `streakDays` INTEGER NOT NULL, " +
                "`setupCompleted` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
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
    }
}
