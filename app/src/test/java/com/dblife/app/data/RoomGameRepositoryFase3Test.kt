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
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.ShopCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests del mercado negro Fase 3 (Robolectric, Room en memoria y [FakeClock]):
 * oferta diaria determinista persistida con foto, compra idempotente con vale,
 * límite 1/semana o 1/mes por capricho, gating lunes→martes y migraciones 1→3 / 2→3.
 * El «hoy» lo manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryFase3Test {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var repository: RoomGameRepository

    // Lunes 2026-12-07 (la semana ISO es lunes–domingo).
    private val lunes = LocalDate.of(2026, 12, 7)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(lunes)
        irA(lunes)
        repository = RoomGameRepository(database, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** Mueve el reloj falso al día indicado (fecha e instante en coherencia). */
    private fun irA(fecha: LocalDate) {
        clock.date = fecha
        clock.instant = fecha.atStartOfDay(ZoneId.systemDefault()).toInstant()
    }

    private fun dia(horario: Int): LocalDate = lunes.plusDays(horario.toLong())

    private suspend fun crearDiaria(nombre: String, punishmentId: Long? = null): Long {
        val resultado = repository.createMission(
            name = nombre,
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = punishmentId,
        )
        return resultado.missionId ?: error("La misión «$nombre» debía crearse de inmediato")
    }

    /** Completa una misión mensual para tener 200 monedas sin fallar ningún periodo. */
    private suspend fun ganarMonedas(): Long {
        val resultado = repository.createMission(
            name = "Meditar un rato",
            iconKey = "moon",
            frequency = MissionFrequency.MONTHLY,
            targetQty = 1,
        )
        val id = resultado.missionId ?: error("La misión mensual debía crearse de inmediato")
        repository.addProgress(id, 1)
        return id
    }

    /**
     * Deja al jugador a 0 vidas: 5 diarias sin hacer los lunes, martes y
     * miércoles (con el máximo de 3 pendientes, la 4.ª y 5.ª ni siquiera
     * generan castigo: pierden una vida cada tres expiraciones).
     * Al salir: jueves 2026-12-10, 5 vidas → 0.
     */
    private suspend fun dejarSinVidas(resurrectionTarget: Int = 1) {
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.LIFE_FLASK))
        repository.saveResurrectionConfig(
            name = "Levantarme a la primera",
            iconKey = "heart",
            targetQty = resurrectionTarget,
        )
        repeat(5) { indice -> crearDiaria("Diaria ${indice + 1}") }

        irA(dia(1)) // martes: se generan los castigos del lunes (máx. 3)
        repository.settleElapsedPeriods()
        irA(dia(2)) // miércoles: expiran (−3 vidas) y se generan los del martes
        repository.settleElapsedPeriods()
        irA(dia(3)) // jueves: expiran los del martes (−3 vidas, suelo 0)
        repository.settleElapsedPeriods()
        assertEquals(0, repository.player.first().lives)
    }

    @Test
    fun sinCaprichosNoHayOfertaHoy() = runBlocking {
        assertNull(repository.ensureTodayBlackOffer())
        assertNull(repository.blackOffer.first())
        assertTrue(repository.blackItemDefs.first().isEmpty())
        // Tampoco surge una oferta fantasma al volver a preguntar.
        assertNull(repository.ensureTodayBlackOffer())
        assertTrue(repository.blackCoupons.first().isEmpty())
    }

    @Test
    fun ofertaEstableTodoElDiaConMismoIdYFotoPersistida() = runBlocking {
        repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        repository.addBlackItem("Hamburguesa", "star", 7, BlackLimitType.WEEKLY)

        val primera = repository.ensureTodayBlackOffer()
        assertNotNull(primera)

        // Regenerar el mismo día devuelve la misma fila.
        val segunda = repository.ensureTodayBlackOffer()
        assertEquals(primera, segunda)

        // Otro repositorio sobre la misma BD ve la misma oferta (no hay re-tiro).
        val otroRepo = RoomGameRepository(database, clock)
        assertEquals(primera, otroRepo.ensureTodayBlackOffer())
        assertEquals(primera, repository.blackOffer.first())

        // La oferta es una foto: editar el capricho no cambia la oferta de hoy.
        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.updateBlackItem(
                primera!!.blackItemId, "Nombre cambiado", "moon", 99, BlackLimitType.MONTHLY,
            ),
        )
        assertEquals(primera, repository.ensureTodayBlackOffer())
        assertEquals(primera.itemName, repository.blackOffer.first()?.itemName)
        assertEquals(primera.priceCoins, repository.blackOffer.first()?.priceCoins)
    }

    @Test
    fun comprarDescuentaUnaVezYDejaValePendiente() = runBlocking {
        ganarMonedas()
        assertEquals(200, repository.player.first().coins)
        repository.addBlackItem("Pizza", "heart", 30, BlackLimitType.WEEKLY)

        val oferta = repository.ensureTodayBlackOffer()
        assertNotNull(oferta)
        assertEquals("2026-12-07", oferta!!.dateKey)
        assertEquals("Pizza", oferta.itemName)
        assertEquals(30, oferta.priceCoins)

        assertTrue(repository.buyBlackOffer(oferta.id))
        assertEquals(170, repository.player.first().coins)

        val vale = repository.blackCoupons.first().single()
        assertEquals(oferta.id, vale.offerId)
        assertEquals(oferta.blackItemId, vale.blackItemId)
        assertEquals("Pizza", vale.itemName)
        assertEquals("heart", vale.iconKey)
        assertEquals(30, vale.priceCoins)
        assertEquals(clock.instant.toEpochMilli(), vale.purchasedAtEpochMs)
        assertNull(vale.enjoyedAtEpochMs)
        assertTrue(vale.pending)
    }

    @Test
    fun comprarDosVecesElMismoDiaNoCobraDosVeces() = runBlocking {
        ganarMonedas()
        repository.addBlackItem("Pizza", "heart", 30, BlackLimitType.WEEKLY)
        val oferta = repository.ensureTodayBlackOffer()!!

        assertTrue(repository.buyBlackOffer(oferta.id))
        assertFalse(repository.buyBlackOffer(oferta.id))
        assertEquals(170, repository.player.first().coins)
        assertEquals(1, repository.blackCoupons.first().size)
    }

    @Test
    fun marcarDisfrutadoSoloLaPrimeraVez() = runBlocking {
        ganarMonedas()
        repository.addBlackItem("Pizza", "heart", 30, BlackLimitType.WEEKLY)
        val oferta = repository.ensureTodayBlackOffer()!!
        assertTrue(repository.buyBlackOffer(oferta.id))
        val vale = repository.blackCoupons.first().single()

        assertTrue(repository.markCouponEnjoyed(vale.id))
        val disfrutado = repository.blackCoupons.first().single()
        assertFalse(disfrutado.pending)
        assertEquals(clock.instant.toEpochMilli(), disfrutado.enjoyedAtEpochMs)

        // Al día siguiente, repetir no mueve la marca de disfrutado.
        irA(dia(1))
        assertFalse(repository.markCouponEnjoyed(vale.id))
        assertEquals(
            disfrutado.enjoyedAtEpochMs,
            repository.blackCoupons.first().single().enjoyedAtEpochMs,
        )
        // Un vale inexistente tampoco se marca.
        assertFalse(repository.markCouponEnjoyed(9999L))
    }

    @Test
    fun limiteSemanalExcluyeLoCompradoHastaLaSemanaSiguiente() = runBlocking {
        ganarMonedas()
        val pizzaId = repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        val hamburguesaId = repository.addBlackItem("Hamburguesa", "star", 5, BlackLimitType.WEEKLY)

        val ofertaLunes = repository.ensureTodayBlackOffer()!!
        assertTrue(repository.buyBlackOffer(ofertaLunes.id))
        val compradoId = ofertaLunes.blackItemId
        val otroId = if (compradoId == pizzaId) hamburguesaId else pizzaId

        // El martes (misma semana ISO) el capricho comprado ya no sale.
        irA(dia(1))
        val ofertaMartes = repository.ensureTodayBlackOffer()
        assertNotNull(ofertaMartes)
        assertEquals(otroId, ofertaMartes!!.blackItemId)

        // La semana siguiente vuelve a ser elegible: hay oferta de uno de los dos.
        irA(LocalDate.of(2026, 12, 14))
        val ofertaSemanaSiguiente = repository.ensureTodayBlackOffer()
        assertNotNull(ofertaSemanaSiguiente)
        assertTrue(ofertaSemanaSiguiente!!.blackItemId == pizzaId || ofertaSemanaSiguiente.blackItemId == hamburguesaId)
    }

    @Test
    fun limiteMensualExcluyeHastaElMesSiguienteAunqueCambieLaSemana() = runBlocking {
        ganarMonedas()
        val mensualId = repository.addBlackItem("Masaje", "leaf", 5, BlackLimitType.MONTHLY)

        val oferta = repository.ensureTodayBlackOffer()!!
        assertEquals(mensualId, oferta.blackItemId)
        assertTrue(repository.buyBlackOffer(oferta.id))

        // Dos semanas después, mismo mes: sigue excluido (no es un límite semanal).
        irA(LocalDate.of(2026, 12, 21))
        assertNull(repository.ensureTodayBlackOffer())
        assertNull(repository.blackOffer.first())

        // Al mes siguiente vuelve a ser elegible.
        irA(LocalDate.of(2027, 1, 1))
        val ofertaEnero = repository.ensureTodayBlackOffer()
        assertNotNull(ofertaEnero)
        assertEquals(mensualId, ofertaEnero!!.blackItemId)
    }

    @Test
    fun laFotoDeLaOfertaMandaSiElCaprichoSeBorraTrasGenerarla() = runBlocking {
        // Regresión F3-m1: la oferta guarda foto completa (incl. limitType);
        // borrar el capricho después no impide comprar la oferta de hoy.
        ganarMonedas()
        val caprichoId = repository.addBlackItem("Pizza", "heart", 30, BlackLimitType.WEEKLY)
        val oferta = repository.ensureTodayBlackOffer()!!
        assertEquals(BlackLimitType.WEEKLY, oferta.limitType)

        assertEquals(ChangeScheduling.APPLIED_IMMEDIATELY, repository.deleteBlackItem(caprichoId))
        assertTrue(repository.blackItemDefs.first().isEmpty())

        // La compra usa la foto: precio de la oferta y vale con su offerId.
        assertTrue(repository.buyBlackOffer(oferta.id))
        assertEquals(170, repository.player.first().coins)
        val vale = repository.blackCoupons.first().single()
        assertEquals(oferta.id, vale.offerId)
        assertEquals(caprichoId, vale.blackItemId)
        assertEquals("Pizza", vale.itemName)
        assertEquals(30, vale.priceCoins)
        assertTrue(vale.pending)
    }

    @Test
    fun comprarSinMonedasNoDescuentaNiDejaVale() = runBlocking {
        repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        val oferta = repository.ensureTodayBlackOffer()!!

        assertFalse(repository.buyBlackOffer(oferta.id))
        assertEquals(0, repository.player.first().coins)
        assertTrue(repository.blackCoupons.first().isEmpty())
    }

    @Test
    fun comprarA150VidasNoDescuentaAunqueLaOfertaExista() = runBlocking {
        repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        dejarSinVidas()
        assertEquals(0, repository.player.first().lives)

        // La oferta del día existe, pero el mercado negro está cerrado sin vidas.
        val oferta = repository.ensureTodayBlackOffer()
        assertNotNull(oferta)
        val monedasAntes = repository.player.first().coins
        assertTrue(monedasAntes >= 5)

        assertFalse(repository.buyBlackOffer(oferta!!.id))
        assertEquals(monedasAntes, repository.player.first().coins)
        assertTrue(repository.blackCoupons.first().isEmpty())
    }

    @Test
    fun comprarOfertaDeOtroDiaNoCobra() = runBlocking {
        ganarMonedas()
        repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        repository.addBlackItem("Hamburguesa", "star", 5, BlackLimitType.WEEKLY)

        val ofertaLunes = repository.ensureTodayBlackOffer()!!
        assertTrue(repository.buyBlackOffer(ofertaLunes.id))
        val monedasTrasComprar = repository.player.first().coins

        irA(dia(1))
        assertNotNull(repository.ensureTodayBlackOffer())
        assertFalse(repository.buyBlackOffer(ofertaLunes.id)) // oferta de ayer: caducada
        assertFalse(repository.buyBlackOffer(9999L)) // oferta inexistente
        assertEquals(monedasTrasComprar, repository.player.first().coins)
        assertEquals(1, repository.blackCoupons.first().size)
    }

    @Test
    fun nombreVacioOPrecioMenorQueUnoLanzanEnEspanol() = runBlocking {
        val validoId = repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)

        try {
            repository.addBlackItem("   ", "heart", 5, BlackLimitType.WEEKLY)
            fail("Un capricho sin nombre debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("vacío"))
        }
        try {
            repository.addBlackItem("Pizza", "heart", 0, BlackLimitType.WEEKLY)
            fail("Un capricho con precio 0 debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("precio"))
        }
        try {
            repository.addBlackItem("Pizza", "heart", -3, BlackLimitType.WEEKLY)
            fail("Un capricho con precio negativo debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("precio"))
        }
        try {
            repository.updateBlackItem(validoId, "Pizza", "heart", 0, BlackLimitType.WEEKLY)
            fail("Editar un capricho a precio 0 debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("precio"))
        }

        // Nada inválido llegó a la lista.
        val defs = repository.blackItemDefs.first()
        assertEquals(1, defs.size)
        assertEquals(5, defs.single().priceCoins)
    }

    @Test
    fun sinSetupLaEdicionDeCaprichosEsInmediataEIconoDesconocidoCaeAEstrella() = runBlocking {
        irA(LocalDate.of(2026, 12, 9)) // miércoles, pero sin setup manda lo inmediato

        val id = repository.addBlackItem("  Hamburguesa  ", "icono-inventado", 12, BlackLimitType.MONTHLY)
        val creado = repository.blackItemDefs.first().single()
        assertEquals(id, creado.id)
        assertEquals("Hamburguesa", creado.name)
        assertEquals("star", creado.iconKey)
        assertEquals(12, creado.priceCoins)
        assertEquals(BlackLimitType.MONTHLY, creado.limitType)

        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.updateBlackItem(id, "Hamburguesa doble", "sun", 20, BlackLimitType.WEEKLY),
        )
        val editado = repository.blackItemDefs.first().single()
        assertEquals("Hamburguesa doble", editado.name)
        assertEquals("sun", editado.iconKey)
        assertEquals(20, editado.priceCoins)
        assertEquals(BlackLimitType.WEEKLY, editado.limitType)

        assertEquals(ChangeScheduling.APPLIED_IMMEDIATELY, repository.deleteBlackItem(id))
        assertTrue(repository.blackItemDefs.first().isEmpty())
    }

    @Test
    fun trasElSetupUnMiercolesEditarCaprichosFallaConMensajeEnEspanol() = runBlocking {
        val id = repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        repository.completeInitialSetup()

        irA(LocalDate.of(2026, 12, 9)) // miércoles
        try {
            repository.addBlackItem("Hamburguesa", "star", 5, BlackLimitType.WEEKLY)
            fail("Crear un capricho tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("lunes"))
        }
        try {
            repository.updateBlackItem(id, "Pizza familiar", "heart", 9, BlackLimitType.MONTHLY)
            fail("Editar un capricho tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("lunes"))
        }
        try {
            repository.deleteBlackItem(id)
            fail("Borrar un capricho tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("lunes"))
        }

        val defs = repository.blackItemDefs.first()
        assertEquals(1, defs.size)
        assertEquals("Pizza", defs.single().name)
        assertEquals(5, defs.single().priceCoins)
    }

    @Test
    fun trasElSetupElLunesLosCaprichosSeAplicanElMartes() = runBlocking {
        val pizzaId = repository.addBlackItem("Pizza", "heart", 5, BlackLimitType.WEEKLY)
        val ensaladaId = repository.addBlackItem("Ensalada", "leaf", 3, BlackLimitType.WEEKLY)
        repository.completeInitialSetup()

        assertEquals(-1L, repository.addBlackItem("Hamburguesa", "star", 7, BlackLimitType.MONTHLY))
        assertEquals(
            ChangeScheduling.SCHEDULED_TUESDAY,
            repository.updateBlackItem(pizzaId, "Pizza familiar", "sun", 9, BlackLimitType.MONTHLY),
        )
        assertEquals(ChangeScheduling.SCHEDULED_TUESDAY, repository.deleteBlackItem(ensaladaId))

        // El mismo lunes nada de eso es visible todavía.
        val delLunes = repository.blackItemDefs.first()
        assertEquals(listOf("Pizza", "Ensalada"), delLunes.map { it.name })
        assertEquals(5, delLunes.first { it.id == pizzaId }.priceCoins)

        irA(dia(1)) // martes 00:00: lo programado se aplica al liquidar
        repository.settleElapsedPeriods()

        val delMartes = repository.blackItemDefs.first()
        assertEquals(setOf("Pizza familiar", "Hamburguesa"), delMartes.map { it.name }.toSet())
        val pizza = delMartes.single { it.id == pizzaId }
        assertEquals("sun", pizza.iconKey)
        assertEquals(9, pizza.priceCoins)
        assertEquals(BlackLimitType.MONTHLY, pizza.limitType)
        assertTrue(delMartes.none { it.id == ensaladaId })
    }

    @Test
    fun migracionDeLaV1A3ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a3-test.db"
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
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(77, jugador.coins)
                assertEquals(4, jugador.lives)
                assertFalse(jugador.setupCompleted)

                val mision = repo.missions.first().single()
                assertEquals("Beber agua", mision.mission.name)
                assertNull(mision.mission.punishmentId)

                // Las tablas del mercado negro nacen vacías y consultables.
                assertTrue(repo.blackItemDefs.first().isEmpty())
                assertTrue(repo.blackCoupons.first().isEmpty())
                assertNull(repo.blackOffer.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    @Test
    fun migracionDeLaV2A3ConservaDatosYAnadeTablasDelNegro() {
        val nombreBd = "lifedigital-migracion-2a3-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            // Esquema v2 exacto (tablas de Fase 1 ya migradas + tablas de Fase 2).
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
                    "`createdAtEpochMs` INTEGER NOT NULL, `punishmentId` INTEGER)",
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
                    "`generatedAtEpochMs` INTEGER NOT NULL, `resolvedAtEpochMs` INTEGER)",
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
                    "`createdAtEpochMs` INTEGER NOT NULL)",
            )
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, setupCompleted) " +
                    "VALUES (1, 55, 3, 1, 4, 2, 1)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, createdAtEpochMs, punishmentId) " +
                    "VALUES ('Beber agua', 'water', 'DAILY', 'MANUAL', 2, 1796342400000, NULL)",
            )
            // Borrador de Fase 2 aún sin aplicar (lejos en el futuro): debe sobrevivir.
            db.execSQL(
                "INSERT INTO pending_config_changes (kind, name, applyEpochDay, createdAtEpochMs) " +
                    "VALUES ('ADD_PUNISHMENT', 'Nadar 20 minutos', 99999, 1796342400000)",
            )
            db.version = 2
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(55, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(jugador.setupCompleted)

                val mision = repo.missions.first().single()
                assertEquals("Beber agua", mision.mission.name)
                assertNull(mision.mission.punishmentId)

                assertTrue(repo.blackItemDefs.first().isEmpty())
                assertTrue(repo.blackCoupons.first().isEmpty())
                assertNull(repo.blackOffer.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: columnas nuevas, tablas nuevas y borrador conservado.
        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                val columnas = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(pending_config_changes)", null).use { cursor ->
                    while (cursor.moveToNext()) columnas += cursor.getString(1)
                }
                assertTrue("blackItemId" in columnas)
                assertTrue("priceCoins" in columnas)
                assertTrue("limitType" in columnas)

                val tablas = mutableSetOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table'", null,
                ).use { cursor ->
                    while (cursor.moveToNext()) tablas += cursor.getString(0)
                }
                assertTrue("black_item_defs" in tablas)
                assertTrue("black_offers" in tablas)
                assertTrue("black_coupons" in tablas)

                db.rawQuery("SELECT COUNT(*) FROM pending_config_changes", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
            }
        } finally {
            fichero.delete()
        }
    }
}
