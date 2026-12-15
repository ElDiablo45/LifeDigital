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
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.CalendarDay
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticSlot
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.DayKind
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.HealthSample
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.RecordingKind
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.VerifyType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * Tests de la Fase 5 (Robolectric, Room en memoria y [FakeClock]): bonus de
 * racha aplicado una sola vez en el núcleo común de completado (manual,
 * temporizador y salud), cosméticos por nivel/monedas/propiedad, calendario,
 * estadísticas de repositorio y migraciones 5→6 / cadena 1→…→6 con ficheros
 * reales. El «hoy» lo manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryFase5Test {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var healthSource: FakeHealthDataSource
    private lateinit var repository: RoomGameRepository

    // Lunes 2026-12-07 (la semana ISO es lunes–domingo).
    private val lunes = LocalDate.of(2026, 12, 7)
    private val zona: ZoneId = ZoneId.systemDefault()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(lunes)
        irA(lunes, 8, 0)
        healthSource = FakeHealthDataSource()
        repository = RoomGameRepository(database, clock, healthSource)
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

    private fun dia(offset: Int): LocalDate = lunes.plusDays(offset.toLong())

    private suspend fun crearDiaria(nombre: String, objetivo: Int = 1): Long {
        val resultado = repository.createMission(
            name = nombre,
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = objetivo,
            punishmentId = null,
        )
        return resultado.missionId ?: error("La misión «$nombre» debía crearse de inmediato")
    }

    private suspend fun crearMision(
        nombre: String,
        frecuencia: MissionFrequency,
        objetivo: Int = 1,
        verifyType: VerifyType = VerifyType.MANUAL,
        timerMinutes: Int = 0,
        healthKind: HealthKind = HealthKind.STEPS,
    ): Long {
        val resultado = repository.createMission(
            name = nombre,
            iconKey = "water",
            frequency = frecuencia,
            targetQty = objetivo,
            punishmentId = null,
            verifyType = verifyType,
            timerMinutes = timerMinutes,
            healthKind = healthKind,
        )
        return resultado.missionId ?: error("La misión «$nombre» debía crearse de inmediato")
    }

    /** Fija el jugador (saldo, XP, nivel, vidas y racha) directamente en Room. */
    private suspend fun fijarJugador(
        coins: Int = 0,
        xp: Int = 0,
        level: Int = 1,
        lives: Int = 5,
        streakDays: Int = 0,
    ) {
        database.playerDao().insertPlayer(
            PlayerStateEntity(
                id = PlayerStateEntity.PLAYER_ID,
                coins = coins,
                xp = xp,
                level = level,
                lives = lives,
                streakDays = streakDays,
                setupCompleted = false,
            ),
        )
    }

    private suspend fun darInventario(itemKey: String, cantidad: Int = 1) {
        database.inventoryDao().upsertInventoryItem(
            InventoryItemEntity(
                itemKey = itemKey,
                quantity = cantidad,
                updatedAtEpochMs = clock.now().toEpochMilli(),
            ),
        )
    }

    private suspend fun stock(itemKey: String): Int =
        repository.inventory.first().firstOrNull { it.itemKey == itemKey }?.quantity ?: 0

    /**
     * Crea una diaria el lunes y la completa [cantidad] días perfectos seguidos
     * (días 0..cantidad−1 desde el lunes). Al salir el reloj está en el último
     * día completado; la racha liquidada es cantidad−1 (hoy aún no cerró).
     */
    private suspend fun construirDiasPerfectos(cantidad: Int): Long {
        val misionId = crearDiaria("Beber agua")
        for (offset in 0 until cantidad) {
            irA(dia(offset), 8, 0)
            repository.addProgress(misionId, 1)
        }
        return misionId
    }

    // ------------------------------------------------------------------
    // Catálogo cosmético (valores provisionales del plan de Fase 5)
    // ------------------------------------------------------------------

    @Test
    fun elCatalogoCosmeticoTienePreciosNivelesSlotsYModelosDelPlan() {
        val claves = CosmeticCatalog.items.map { it.key }
        assertEquals(
            listOf("rogue", "knight", "barbarian", "mage", "backpack", "hat"),
            claves,
        )

        val rogue = CosmeticCatalog.item("rogue")!!
        assertEquals(0, rogue.priceCoins)
        assertEquals(1, rogue.requiredLevel)
        assertEquals(CosmeticSlot.CLOTHES, rogue.slot)
        assertEquals("models/Rogue.glb", rogue.modelAsset)

        val knight = CosmeticCatalog.item("knight")!!
        assertEquals(150, knight.priceCoins)
        assertEquals(3, knight.requiredLevel)
        assertEquals(CosmeticSlot.CLOTHES, knight.slot)
        assertEquals("models/Knight.glb", knight.modelAsset)

        val barbarian = CosmeticCatalog.item("barbarian")!!
        assertEquals(250, barbarian.priceCoins)
        assertEquals(4, barbarian.requiredLevel)
        assertEquals("models/Barbarian.glb", barbarian.modelAsset)

        val mage = CosmeticCatalog.item("mage")!!
        assertEquals(350, mage.priceCoins)
        assertEquals(5, mage.requiredLevel)
        assertEquals("models/Mage.glb", mage.modelAsset)

        val backpack = CosmeticCatalog.item("backpack")!!
        assertEquals("Mochila", backpack.title)
        assertEquals(80, backpack.priceCoins)
        assertEquals(2, backpack.requiredLevel)
        assertEquals(CosmeticSlot.ACCESSORY, backpack.slot)
        assertEquals("backpack", backpack.iconKey)
        assertNull(backpack.modelAsset)

        val hat = CosmeticCatalog.item("hat")!!
        assertEquals("Sombrero de explorador", hat.title)
        assertEquals(200, hat.priceCoins)
        assertEquals(4, hat.requiredLevel)
        assertEquals(CosmeticSlot.ACCESSORY, hat.slot)
        assertEquals("hat", hat.iconKey)
        assertNull(hat.modelAsset)

        // La maceta no es comprable: equipable como accesorio si está en el inventario.
        assertNull(CosmeticCatalog.item(ShopCatalog.FLOWER_POT))
    }

    // ------------------------------------------------------------------
    // Bonus de racha en el núcleo común
    // ------------------------------------------------------------------

    @Test
    fun racha7Paga11Yracha35Paga15YElXPNoSeMultiplica() = runBlocking {
        val misionId = crearDiaria("Beber agua")

        for (offset in 0..35) {
            irA(dia(offset), 8, 0)
            val monedasAntes = repository.player.first().coins
            val outcome = repository.addProgress(misionId, 1)
            assertTrue(outcome.justCompleted)
            when (offset) {
                0 -> {
                    assertEquals(10, outcome.coinsAwarded)
                    assertEquals(10, outcome.xpAwarded)
                }
                7 -> {
                    // Al liquidar el día 6 la racha quedó en 7: +10 % ⇒ 11.
                    assertEquals(7, repository.player.first().streakDays)
                    assertEquals(11, outcome.coinsAwarded)
                    assertEquals(10, outcome.xpAwarded) // el XP no se multiplica
                    assertEquals(11, repository.player.first().coins - monedasAntes)
                }
                35 -> {
                    assertEquals(35, repository.player.first().streakDays)
                    assertEquals(15, outcome.coinsAwarded) // +50 % con tope
                    assertEquals(10, outcome.xpAwarded)
                    assertEquals(15, repository.player.first().coins - monedasAntes)
                }
            }
        }
    }

    @Test
    fun elBonusDeRachaTambienPagaEnElTemporizador() = runBlocking {
        construirDiasPerfectos(7)

        irA(dia(7), 8, 0)
        val timerId = crearMision(
            nombre = "Meditar",
            frecuencia = MissionFrequency.DAILY,
            objetivo = 1,
            verifyType = VerifyType.TIMER,
            timerMinutes = 25,
        )
        assertEquals(7, repository.player.first().streakDays)

        val sesion = repository.startTimer(timerId)
        val monedasAntes = repository.player.first().coins
        irA(dia(7), 8, 25)
        assertTrue(repository.completeTimerSession(sesion.id))
        assertEquals(11, repository.player.first().coins - monedasAntes)
        // Y repetir la compleción no vuelve a pagar.
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(11, repository.player.first().coins - monedasAntes)
    }

    @Test
    fun elBonusDeRachaTambienPagaEnSalud() = runBlocking {
        construirDiasPerfectos(7)

        irA(dia(7), 8, 0)
        crearMision(
            nombre = "Caminar",
            frecuencia = MissionFrequency.DAILY,
            objetivo = 10_000,
            verifyType = VerifyType.HEALTH_CONNECT,
            healthKind = HealthKind.STEPS,
        )
        assertEquals(7, repository.player.first().streakDays)
        healthSource.permissions[HealthKind.STEPS] = true
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(10_000, RecordingKind.ACTIVE),
        )

        val monedasAntes = repository.player.first().coins
        val xpAntes = repository.player.first().xp
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(11, repository.player.first().coins - monedasAntes)
        assertEquals(10, repository.player.first().xp - xpAntes)
    }

    // ------------------------------------------------------------------
    // Cosméticos: comprar
    // ------------------------------------------------------------------

    @Test
    fun buyCosmeticSinNivelNoCobraNiEntrega() = runBlocking {
        fijarJugador(coins = 1_000, level = 1)
        assertFalse(repository.buyCosmetic("backpack")) // pide nivel 2
        assertEquals(1_000, repository.player.first().coins)
        assertEquals(0, stock("backpack"))
    }

    @Test
    fun buyCosmeticSinMonedasNoCobraNiEntrega() = runBlocking {
        fijarJugador(coins = 79, level = 5)
        assertFalse(repository.buyCosmetic("backpack")) // cuesta 80
        assertEquals(79, repository.player.first().coins)
        assertEquals(0, stock("backpack"))
    }

    @Test
    fun buyCosmeticCompraUnaVezYRepetirNoDuplicaNiCobra() = runBlocking {
        fijarJugador(coins = 1_000, level = 2)
        assertTrue(repository.buyCosmetic("backpack")) // nivel 2 y 80 monedas justos de nivel
        assertEquals(920, repository.player.first().coins)
        assertEquals(1, stock("backpack"))

        // Repetir no cobra otra vez ni entrega un segundo ejemplar.
        assertFalse(repository.buyCosmetic("backpack"))
        assertEquals(920, repository.player.first().coins)
        assertEquals(1, stock("backpack"))
    }

    @Test
    fun buyCosmeticRechazaRogueLaMacetaYLasClavesDesconocidas() = runBlocking {
        fijarJugador(coins = 1_000, level = 9)
        assertFalse(repository.buyCosmetic("rogue")) // atuendo inicial, no comprable
        assertFalse(repository.buyCosmetic(ShopCatalog.FLOWER_POT)) // solo por la semilla
        assertFalse(repository.buyCosmetic("no-existe"))
        assertEquals(1_000, repository.player.first().coins)
        assertTrue(repository.inventory.first().isEmpty())
    }

    // ------------------------------------------------------------------
    // Cosméticos: equipar y quitar
    // ------------------------------------------------------------------

    @Test
    fun equipCosmeticSinPoseerloDevuelveFalseYNoCambiaElEstado() = runBlocking {
        fijarJugador(coins = 1_000, level = 9)
        assertFalse(repository.equipCosmetic("knight"))
        assertFalse(repository.equipCosmetic("backpack"))
        assertFalse(repository.equipCosmetic(ShopCatalog.FLOWER_POT))
        assertFalse(repository.equipCosmetic("no-existe"))
        assertEquals(CosmeticState(), repository.cosmetics.first())
    }

    @Test
    fun equipCosmeticCambiaElAtuendoYRogueSePuedeVolverAEquiparSinComprarlo() = runBlocking {
        fijarJugador(coins = 1_000, level = 5)
        assertTrue(repository.buyCosmetic("knight"))
        assertTrue(repository.equipCosmetic("knight"))
        assertEquals(
            CosmeticState(equippedClothes = "knight", equippedAccessory = null),
            repository.cosmetics.first(),
        )

        // El atuendo inicial se posee desde el principio: no hace falta comprarlo.
        assertEquals(0, stock("rogue"))
        assertTrue(repository.equipCosmetic("rogue"))
        assertEquals("rogue", repository.cosmetics.first().equippedClothes)
    }

    @Test
    fun equipCosmeticPoneElAccesorioYLaMacetaDeLaSemillaTambienEsEquipable() = runBlocking {
        fijarJugador(coins = 1_000, level = 5)
        assertTrue(repository.buyCosmetic("backpack"))
        assertTrue(repository.equipCosmetic("backpack"))
        assertEquals(
            CosmeticState(equippedClothes = "rogue", equippedAccessory = "backpack"),
            repository.cosmetics.first(),
        )

        // La maceta llega al inventario por la semilla (aquí, inserción directa).
        darInventario(ShopCatalog.FLOWER_POT, cantidad = 1)
        assertTrue(repository.equipCosmetic(ShopCatalog.FLOWER_POT))
        assertEquals(
            CosmeticState(equippedClothes = "rogue", equippedAccessory = ShopCatalog.FLOWER_POT),
            repository.cosmetics.first(),
        )
    }

    @Test
    fun unequipAccessoryLimpiaSoloElAccesorioYSegundaVezDevuelveFalse() = runBlocking {
        fijarJugador(coins = 1_000, level = 5)
        assertTrue(repository.buyCosmetic("knight"))
        assertTrue(repository.buyCosmetic("hat"))
        assertTrue(repository.equipCosmetic("knight"))
        assertTrue(repository.equipCosmetic("hat"))

        assertTrue(repository.unequipAccessory())
        assertEquals(
            CosmeticState(equippedClothes = "knight", equippedAccessory = null),
            repository.cosmetics.first(),
        )
        assertFalse(repository.unequipAccessory())
        assertEquals("knight", repository.cosmetics.first().equippedClothes)
    }

    @Test
    fun elEstadoCosmeticoPorDefectoEsRogueSinAccesorio() = runBlocking {
        assertEquals(
            CosmeticState(equippedClothes = "rogue", equippedAccessory = null),
            repository.cosmetics.first(),
        )
    }

    // ------------------------------------------------------------------
    // Calendario
    // ------------------------------------------------------------------

    @Test
    fun calendarioCombinaPerfectosImperfectosNingunoYFuturos() = runBlocking {
        val misionId = crearDiaria("Beber agua") // creada el lunes 7
        repository.addProgress(misionId, 1) // lunes perfecto
        // Martes sin completar; hoy = miércoles 9.
        irA(dia(2), 8, 0)

        val diciembre = repository.calendarMonth(YearMonth.of(2026, 12))
        assertEquals(31, diciembre.size)
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 1), DayKind.NONE), diciembre[0])
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 6), DayKind.NONE), diciembre[5])
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 7), DayKind.PERFECT), diciembre[6])
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 8), DayKind.IMPERFECT), diciembre[7])
        // Hoy sin completar aún también es imperfecto, no futuro.
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 9), DayKind.IMPERFECT), diciembre[8])
        assertEquals(CalendarDay(LocalDate.of(2026, 12, 10), DayKind.FUTURE), diciembre[9])
        assertEquals(DayKind.FUTURE, diciembre.last().kind)
    }

    @Test
    fun calendarioExigeElObjetivoCompletoDeCadaDiariaDeEseDia() = runBlocking {
        val misionId = crearDiaria("Beber agua", objetivo = 2)
        repository.addProgress(misionId, 1) // a medias: imperfecto
        var diciembre = repository.calendarMonth(YearMonth.of(2026, 12))
        assertEquals(DayKind.IMPERFECT, diciembre[6].kind)

        repository.addProgress(misionId, 1) // objetivo alcanzado: perfecto
        diciembre = repository.calendarMonth(YearMonth.of(2026, 12))
        assertEquals(DayKind.PERFECT, diciembre[6].kind)
    }

    @Test
    fun calendarioSinMisionesEsNoneEnElPasadoYFuturoEnElFuturo() = runBlocking {
        val noviembre = repository.calendarMonth(YearMonth.of(2026, 11))
        assertEquals(30, noviembre.size)
        assertTrue(noviembre.all { it.kind == DayKind.NONE })

        val diciembre = repository.calendarMonth(YearMonth.of(2026, 12))
        // Hoy es el lunes 7: del 1 al 7 NONE (sin diarias creadas), del 8 en adelante FUTURE.
        assertEquals(DayKind.NONE, diciembre[6].kind)
        assertEquals(DayKind.FUTURE, diciembre[7].kind)
    }

    // ------------------------------------------------------------------
    // Estadísticas (integración con el repositorio)
    // ------------------------------------------------------------------

    @Test
    fun estadisticasDelRepoCuentanTotalesRachasYUltimoPeriodo() = runBlocking {
        val diariaId = crearDiaria("Beber agua")
        repository.addProgress(diariaId, 1) // lunes 7
        irA(dia(1), 8, 0)
        repository.addProgress(diariaId, 1) // martes 8
        irA(dia(3), 8, 0) // se salta el miércoles 9
        repository.addProgress(diariaId, 1) // jueves 10

        val mensualId = crearMision(
            nombre = "Viaje del mes",
            frecuencia = MissionFrequency.MONTHLY,
            objetivo = 1,
        )
        repository.addProgress(mensualId, 1)

        val stats = repository.statistics()
        assertEquals(2, stats.size)

        val diaria = stats.single { it.missionId == diariaId }
        assertEquals("Beber agua", diaria.missionName)
        assertEquals(MissionFrequency.DAILY, diaria.frequency)
        assertEquals(3, diaria.totalCompletions)
        assertEquals(1, diaria.currentStreakPeriods) // el hueco del miércoles la corta
        assertEquals(2, diaria.bestStreakPeriods)
        assertEquals("2026-12-10", diaria.lastCompletedPeriodKey)

        val mensual = stats.single { it.missionId == mensualId }
        assertEquals(MissionFrequency.MONTHLY, mensual.frequency)
        assertEquals(1, mensual.totalCompletions)
        assertEquals(1, mensual.currentStreakPeriods)
        assertEquals(1, mensual.bestStreakPeriods)
        assertEquals("2026-12", mensual.lastCompletedPeriodKey)
    }

    @Test
    fun estadisticasDelRepoSinCompletadosSonCerosYUltimoNulo() = runBlocking {
        crearDiaria("Beber agua")
        val stats = repository.statistics()
        assertEquals(1, stats.size)
        assertEquals(0, stats.single().totalCompletions)
        assertEquals(0, stats.single().currentStreakPeriods)
        assertEquals(0, stats.single().bestStreakPeriods)
        assertNull(stats.single().lastCompletedPeriodKey)
    }

    // ------------------------------------------------------------------
    // Migraciones 5→6 y cadena 1→…→6 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV5A6ConservaDatosYCrealaTablaCosmeticaConRoguePorDefecto() {
        val nombreBd = "lifedigital-migracion-5a6-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV5(db)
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
            db.version = 5
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock, healthSource)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(55, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(jugador.setupCompleted)

                val mision = repo.missions.first().single().mission
                assertEquals("Meditar", mision.name)
                assertEquals(25, mision.timerMinutes)
                assertEquals(2, repo.inventory.first().single().quantity)

                // Sin fila cosmética previa: defecto rogue/nulo, sin romper nada.
                assertEquals(CosmeticState(), repo.cosmetics.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: la tabla existe con el defecto 'rogue'.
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
                assertTrue("cosmetic_state" in tablas)

                val columnas = mutableListOf<String>()
                var defectoEquippedClothes: String? = null
                db.rawQuery("PRAGMA table_info(cosmetic_state)", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        columnas += cursor.getString(1)
                        if (cursor.getString(1) == "equippedClothes") {
                            defectoEquippedClothes = cursor.getString(4)
                        }
                    }
                }
                assertEquals(listOf("id", "equippedClothes", "equippedAccessory"), columnas)
                assertTrue(defectoEquippedClothes.orEmpty().contains("rogue"))
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A6ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a6-test.db"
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
            val repo = RoomGameRepository(migrada, clock, healthSource)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(77, jugador.coins)
                assertEquals(4, jugador.lives)
                assertFalse(jugador.setupCompleted)
                assertEquals("Beber agua", repo.missions.first().single().mission.name)
                assertEquals(0, repo.missions.first().single().mission.timerMinutes)
                assertEquals(CosmeticState(), repo.cosmetics.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v5 exacto (v4 + columnas/tablas de la Fase 4), sin datos. */
    private fun crearEsquemaV5(db: android.database.sqlite.SQLiteDatabase) {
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
    }

    /** Fuente de salud falsa: permisos y muestras por tipo. */
    private class FakeHealthDataSource : HealthDataSource {

        val permissions: MutableMap<HealthKind, Boolean> = mutableMapOf()
        val samplesByKind: MutableMap<HealthKind, List<HealthSample>> = mutableMapOf()

        override suspend fun hasPermission(kind: HealthKind): Boolean =
            permissions[kind] ?: false

        override suspend fun readSamples(
            kind: HealthKind,
            from: Instant,
            to: Instant,
        ): List<HealthSample> = samplesByKind[kind].orEmpty()
    }
}
