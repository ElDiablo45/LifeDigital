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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tests del día de edición configurable (BD v11): columna
 * `settings.editWeekday` (ISO 1 = lunes … 7 = domingo, defecto lunes)
 * (Robolectric, Room en memoria y [FakeClock]). Sin fila el Flow emite 1;
 * guardar es un meta-ajuste inmediato cualquier día (upsert singleton sin
 * pisar la ruta del personaje ni el chequeo de actualización, liquidando
 * primero como `setCharacterImagePath`); los valores fuera de 1..7 lanzan
 * antes de tocar la BD. Tras el setup solo se puede editar en el día
 * guardado y lo guardado se aplica al día siguiente a las 00:00, con
 * mensajes que nombran el día elegido. Migraciones 10→11 y cadena 1→…→11
 * con ficheros reales. El «hoy» lo manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryDiaEdicionTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var repository: RoomGameRepository

    // Semana del 2026-12-07 (lunes): miércoles 9, viernes 11, sábado 12.
    private val lunes = LocalDate.of(2026, 12, 7)
    private val miercoles = LocalDate.of(2026, 12, 9)
    private val viernes = LocalDate.of(2026, 12, 11)
    private val sabado = LocalDate.of(2026, 12, 12)
    private val zona: ZoneId = ZoneId.systemDefault()

    private val rutaImagen =
        "/data/user/0/com.dblife.app/files/character_image.png"
    private val timestampChequeo = 1_796_342_400_000L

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
    // Defecto y guardado (BD en memoria)
    // ------------------------------------------------------------------

    @Test
    fun porDefectoSinFilaElDiaDeEdicionEsLunes() = runBlocking {
        assertEquals(1, repository.editWeekday.first())
    }

    @Test
    fun guardarDiaDeEdicionPersisteSeReleeYSobrescribeSinPisarPersonajeNiChequeo() = runBlocking {
        repository.setCharacterImagePath(rutaImagen)
        repository.setLastUpdateCheckEpochMs(timestampChequeo)
        repository.setDismissedUpdateVersionCode(2)

        repository.setEditWeekday(5) // viernes
        assertEquals(5, repository.editWeekday.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())
        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(2, repository.dismissedUpdateVersionCode.first())

        // Un repositorio nuevo sobre la MISMA base ve todo igual.
        val relectura = RoomGameRepository(database, clock)
        assertEquals(5, relectura.editWeekday.first())
        assertEquals(rutaImagen, relectura.characterImagePath.first())
        assertEquals(timestampChequeo, relectura.lastUpdateCheckEpochMs.first())
        assertEquals(2, relectura.dismissedUpdateVersionCode.first())

        // Sobrescribir el día tampoco pisa personaje ni chequeo.
        repository.setEditWeekday(3) // miércoles
        assertEquals(3, repository.editWeekday.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())
        assertEquals(timestampChequeo, repository.lastUpdateCheckEpochMs.first())
        assertEquals(2, repository.dismissedUpdateVersionCode.first())
    }

    /**
     * Valores fuera de 1..7: [IllegalArgumentException] en español y sin
     * tocar la BD — ni siquiera la liquidación previa llega a ejecutarse
     * (el lunes sin completar no genera su castigo al intentarlo).
     */
    @Test
    fun valoresFueraDeRangoLanzanSinTocarLaBd() = runBlocking {
        repository.setCharacterImagePath(rutaImagen)
        repository.setEditWeekday(5)
        val creada = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
        )
        assertTrue(creada.missionId != null)

        irA(lunes.plusDays(1), 8, 0) // martes: el lunes cerró sin completar
        for (valorInvalido in listOf(0, 8, -1)) {
            try {
                repository.setEditWeekday(valorInvalido)
                fail("El día de edición $valorInvalido debe fallar")
            } catch (e: IllegalArgumentException) {
                assertTrue(
                    "El mensaje debe explicar el rango en español: ${e.message}",
                    e.message.orEmpty().contains("entre 1 (lunes) y 7 (domingo)"),
                )
            }
        }

        // Ni el día guardado cambió ni se liquidó el lunes (sin castigo aún).
        assertEquals(5, repository.editWeekday.first())
        assertEquals(rutaImagen, repository.characterImagePath.first())
        assertTrue(repository.punishments.first().isEmpty())
    }

    /**
     * Decisión de liquidación (como en `setCharacterImagePath` /
     * `setDismissedUpdateVersionCode`): un valor válido liquida primero los
     * periodos vencidos, aunque el meta-ajuste no tenga efecto de juego.
     * Aquí el lunes cerrado sin completar genera su castigo al guardar.
     */
    @Test
    fun guardarDiaDeEdicionValidoLiquidaLosPeriodosVencidosAntes() = runBlocking {
        val creada = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
        )
        assertTrue(creada.missionId != null)

        irA(lunes.plusDays(1), 8, 0) // martes: el lunes ya cerró sin completar
        repository.setEditWeekday(6) // sábado

        assertEquals(6, repository.editWeekday.first())
        assertEquals(1, repository.punishments.first().size)
    }

    // ------------------------------------------------------------------
    // Scheduling con el día elegido (tras el setup)
    // ------------------------------------------------------------------

    @Test
    fun trasElSetupConDiaViernesCrearUnViernesSeAplicaElSabado() = runBlocking {
        repository.completeInitialSetup()
        repository.setEditWeekday(5) // viernes (meta-ajuste: cualquier día)

        irA(viernes, 8, 0)
        assertEquals(DayOfWeek.FRIDAY, clock.today().dayOfWeek)
        val creada = repository.createMission(
            name = "Misión del sábado",
            iconKey = "leaf",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
        )
        assertNull(creada.missionId)
        assertTrue(creada.scheduledTuesday)
        // El mismo viernes aún no es visible.
        assertTrue(repository.missions.first().isEmpty())

        irA(sabado, 8, 0)
        assertEquals(DayOfWeek.SATURDAY, clock.today().dayOfWeek)
        repository.settleElapsedPeriods()

        assertEquals(
            listOf("Misión del sábado"),
            repository.missions.first().map { it.mission.name },
        )
    }

    @Test
    fun trasElSetupConDiaViernesUnMiercolesFallaNombrandoElViernes() = runBlocking {
        val base = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
        )
        assertTrue(base.missionId != null)
        repository.completeInitialSetup()
        repository.setEditWeekday(5) // viernes

        irA(miercoles, 8, 0)
        assertEquals(DayOfWeek.WEDNESDAY, clock.today().dayOfWeek)
        try {
            repository.createMission(
                name = "Nope",
                iconKey = "leaf",
                frequency = MissionFrequency.DAILY,
                targetQty = 1,
            )
            fail("Crear tras el setup un miércoles (día elegido: viernes) debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(
                "El mensaje debe nombrar el viernes: ${e.message}",
                e.message.orEmpty().contains("Solo el viernes puedes crear, editar o borrar"),
            )
            assertTrue(
                "El mensaje debe decir cuándo se aplica: ${e.message}",
                e.message.orEmpty().contains(
                    "lo que guardes el viernes se aplicará el sábado a las 00:00.",
                ),
            )
        }
        // La misión base sigue ahí con su nombre original.
        assertEquals("Beber agua", repository.missions.first().single().mission.name)
    }

    @Test
    fun conDiaDomingoElMensajeNombraElDomingoYElLunesSiguiente() = runBlocking {
        repository.completeInitialSetup()
        repository.setEditWeekday(7) // domingo

        irA(miercoles, 8, 0)
        try {
            repository.createMission(
                name = "Nope",
                iconKey = "leaf",
                frequency = MissionFrequency.DAILY,
                targetQty = 1,
            )
            fail("Crear tras el setup un miércoles (día elegido: domingo) debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(
                "El mensaje debe nombrar el domingo: ${e.message}",
                e.message.orEmpty().contains("Solo el domingo puedes crear, editar o borrar"),
            )
            assertTrue(
                "El mensaje debe decir cuándo se aplica: ${e.message}",
                e.message.orEmpty().contains(
                    "lo que guardes el domingo se aplicará el lunes a las 00:00.",
                ),
            )
        }
    }

    // ------------------------------------------------------------------
    // Migración 10→11 y cadena 1→…→11 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV10A11ConservaRutaChequeoYJugadorYElDiaNaceEnLunes() {
        val nombreBd = "lifedigital-migracion-10a11-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV10(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, " +
                    "setupCompleted, displayName) " +
                    "VALUES (1, 66, 20, 2, 4, 5, 1, 'Alex')",
            )
            db.execSQL(
                "INSERT INTO settings (id, characterImagePath, lastUpdateCheckEpochMs, " +
                    "dismissedUpdateVersionCode) VALUES (1, '/tmp/personaje.png', 1234, 2)",
            )
            db.version = 10
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                MIGRATION_9_10, MIGRATION_10_11,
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

                assertEquals("/tmp/personaje.png", repo.characterImagePath.first())
                assertEquals(1234L, repo.lastUpdateCheckEpochMs.first())
                assertEquals(2, repo.dismissedUpdateVersionCode.first())
                // La columna nueva nace en lunes (1) en las partidas anteriores.
                assertEquals(1, repo.editWeekday.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: `editWeekday` va al final de `settings`,
        // INTEGER NOT NULL DEFAULT 1, y la fila conserva sus valores.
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
                        "id", "characterImagePath", "lastUpdateCheckEpochMs",
                        "dismissedUpdateVersionCode", "editWeekday",
                    ),
                    nombres,
                )
                assertEquals("INTEGER", tipos["editWeekday"])
                assertEquals(1, noNulos["editWeekday"])
                assertEquals("1", defectos["editWeekday"])

                db.rawQuery(
                    "SELECT characterImagePath, lastUpdateCheckEpochMs, " +
                        "dismissedUpdateVersionCode, editWeekday FROM settings WHERE id = 1",
                    null,
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("/tmp/personaje.png", cursor.getString(0))
                    assertEquals(1234L, cursor.getLong(1))
                    assertEquals(2, cursor.getInt(2))
                    assertEquals(1, cursor.getInt(3))
                }
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A11ConservaJugadorYMisionesYElDiaEsLunes() {
        val nombreBd = "lifedigital-migracion-1a11-test.db"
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
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                MIGRATION_9_10, MIGRATION_10_11,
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
                assertEquals(1, repo.editWeekday.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v10 exacto (v9 + `shop_item_defs` y columnas nuevas), sin datos. */
    private fun crearEsquemaV10(db: android.database.sqlite.SQLiteDatabase) {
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
                "`verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, " +
                "`punishmentId` INTEGER, `timerMinutes` INTEGER NOT NULL DEFAULT 0, " +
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
                "`limitType` TEXT, `verifyType` TEXT, `timerMinutes` INTEGER, `healthKind` TEXT, " +
                "`shopItemKey` TEXT, `description` TEXT, `limitCount` INTEGER, `rarity` TEXT, " +
                "`effectType` TEXT)",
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
                "`seedPerfectDays` INTEGER NOT NULL, `coinsBoostUntilEpochMs` INTEGER, " +
                "`protectedEpochDay` INTEGER, PRIMARY KEY(`id`))",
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
                "`characterImagePath` TEXT, `lastUpdateCheckEpochMs` INTEGER NOT NULL DEFAULT 0, " +
                "`dismissedUpdateVersionCode` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shop_item_defs` (`key` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                "`priceCoins` INTEGER NOT NULL, `limitType` TEXT NOT NULL, " +
                "`limitCount` INTEGER NOT NULL, `rarity` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `effectType` TEXT NOT NULL, " +
                "`deleted` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`key`))",
        )
    }
}
