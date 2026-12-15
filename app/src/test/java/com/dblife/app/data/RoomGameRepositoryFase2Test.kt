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
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.PunishmentStatus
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests del repositorio Fase 2 (Robolectric, Room en memoria y [FakeClock]):
 * liquidación idempotente de periodos, castigos y vidas, mercado e inventario,
 * resurrección y edición de lunes→martes. El «hoy» lo manda siempre el reloj
 * falso: ningún test lee la hora del sistema para decidir el resultado.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryFase2Test {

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
     * Al salir: jueves 2026-12-10, 5 vidas → 0, y quedan 3 castigos pendientes.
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
    fun liquidarLaDiariaFallidaDeAyerCreaCastigoConDeadlineCorrecto() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        crearDiaria("Beber agua", punishmentId = retoId)

        irA(dia(1)) // martes
        repository.settleElapsedPeriods()

        val castigos = repository.punishments.first()
        assertEquals(1, castigos.size)
        val castigo = castigos.single()
        assertEquals("Beber agua", castigo.missionName)
        assertEquals("Caminar 1 km", castigo.punishmentName)
        assertEquals(MissionFrequency.DAILY, castigo.sourceFrequency)
        assertEquals("2026-12-07", castigo.sourcePeriodKey)
        // Diaria del lunes: gracia el martes; el fin exclusivo es el miércoles.
        assertEquals(LocalDate.of(2026, 12, 9), castigo.deadlineEndExclusive)
        assertEquals(PunishmentStatus.PENDING, castigo.status)
        assertEquals(5, repository.player.first().lives)

        // Repetir la liquidación el mismo día no duplica el castigo.
        repository.settleElapsedPeriods()
        assertEquals(1, repository.punishments.first().size)
    }

    @Test
    fun sinRetosConfiguradosElCastigoSeLlamaRetoSinConfigurar() = runBlocking {
        crearDiaria("Leer un rato")
        irA(dia(1))
        repository.settleElapsedPeriods()
        assertEquals("Reto sin configurar", repository.punishments.first().single().punishmentName)
    }

    @Test
    fun perderVariosDiasGeneraCastigosVencidosQueYaQuitanVidaYDejaElDeGracia() = runBlocking {
        crearDiaria("Beber agua")

        // No se abre la app martes ni miércoles; se vuelve el jueves.
        irA(dia(3))
        repository.settleElapsedPeriods()

        // Lunes (vencía el miércoles) y martes (vencía el jueves): ya expirados
        // al generarse → −1 vida cada uno sin ocupar hueco. El del miércoles
        // aún tiene gracia hasta el viernes → único pendiente.
        assertEquals(3, repository.player.first().lives)
        val castigos = repository.punishments.first()
        assertEquals(1, castigos.size)
        assertEquals("2026-12-09", castigos.single().sourcePeriodKey)
        assertEquals(LocalDate.of(2026, 12, 11), castigos.single().deadlineEndExclusive)

        repository.settleElapsedPeriods()
        assertEquals(3, repository.player.first().lives)
        assertEquals(1, repository.punishments.first().size)
    }

    @Test
    fun alCaboDeTresPendientesElCuartoFalloNoCreaCastigo() = runBlocking {
        repeat(4) { indice -> crearDiaria("Diaria ${indice + 1}") }

        irA(dia(1))
        repository.settleElapsedPeriods()

        assertEquals(3, repository.punishments.first().size)
        assertEquals(5, repository.player.first().lives)
    }

    @Test
    fun expirarUnCastigoSinCumplirQuitaUnaVidaUnaSolaVez() = runBlocking {
        crearDiaria("Beber agua")
        irA(dia(1))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.punishments.first().size)

        irA(dia(2)) // miércoles: vence el castigo del lunes
        repository.settleElapsedPeriods()
        assertEquals(4, repository.player.first().lives)
        // El del lunes ya expiró; el único pendiente es el del martes (en gracia).
        assertEquals(
            listOf("2026-12-08"),
            repository.punishments.first().map { it.sourcePeriodKey },
        )

        // Repetir settle no resta otra vida por el mismo castigo.
        repository.settleElapsedPeriods()
        repository.settleElapsedPeriods()
        assertEquals(4, repository.player.first().lives)
    }

    @Test
    fun completarUnCastigoPendienteLoCierraSinPerderVida() = runBlocking {
        crearDiaria("Beber agua")
        irA(dia(1))
        repository.settleElapsedPeriods()
        val castigo = repository.punishments.first().single()

        assertTrue(repository.completePunishment(castigo.id))
        assertTrue(repository.punishments.first().isEmpty())
        assertEquals(5, repository.player.first().lives)
        assertFalse(repository.completePunishment(castigo.id))
    }

    @Test
    fun elCastigoDeUnaSemanalTieneDeGraciaHastaElDomingoSiguiente() = runBlocking {
        val resultado = repository.createMission(
            name = "Salir a correr",
            iconKey = "walk",
            frequency = MissionFrequency.WEEKLY,
            targetQty = 1,
        )
        val id = resultado.missionId ?: fail("La misión semanal debía crearse de inmediato")

        irA(LocalDate.of(2026, 12, 14)) // lunes siguiente: la semana ya cerró
        repository.settleElapsedPeriods()
        val castigo = repository.punishments.first().single()
        assertEquals(id, castigo.missionId)
        assertEquals("2026-W50", castigo.sourcePeriodKey)
        // Semana del 7 al 13 + gracia hasta el domingo 20; exclusivo el lunes 21.
        assertEquals(LocalDate.of(2026, 12, 21), castigo.deadlineEndExclusive)

        irA(LocalDate.of(2026, 12, 21))
        repository.settleElapsedPeriods()
        assertEquals(4, repository.player.first().lives)
    }

    @Test
    fun comprarSinMonedasSuficientesNoDescuentaNiEntregaObjeto() = runBlocking {
        assertFalse(repository.buyItem(ShopCatalog.SHIELD))
        assertFalse(repository.buyItem("objeto-que-no-existe"))
        assertEquals(0, repository.player.first().coins)
        assertTrue(repository.inventory.first().isEmpty())
    }

    @Test
    fun elEscudoAnulaUnCastigoYConsumeStock() = runBlocking {
        ganarMonedas()
        assertEquals(200, repository.player.first().coins)
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertEquals(160, repository.player.first().coins)
        assertEquals(1, repository.inventory.first().single().quantity)

        crearDiaria("Beber agua")
        irA(dia(1))
        repository.settleElapsedPeriods()
        val castigo = repository.punishments.first().single()

        assertTrue(repository.useShieldOnPunishment(castigo.id))
        assertTrue(repository.punishments.first().isEmpty())
        assertNull(repository.inventory.first().firstOrNull { it.itemKey == ShopCatalog.SHIELD })
        assertFalse(repository.useShieldOnPunishment(castigo.id))

        // Al vencer el castigo anulado ya no quita vida.
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(5, repository.player.first().lives)
    }

    @Test
    fun elFrascoAnulaUnCastigoConsumiendoStock() = runBlocking {
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.LIFE_FLASK))

        crearDiaria("Beber agua")
        irA(dia(1))
        repository.settleElapsedPeriods()
        val castigo = repository.punishments.first().single()

        assertTrue(repository.useLifeFlaskOnPunishment(castigo.id))
        assertTrue(repository.punishments.first().isEmpty())
        assertNull(repository.inventory.first().firstOrNull { it.itemKey == ShopCatalog.LIFE_FLASK })
        assertEquals(5, repository.player.first().lives)
    }

    @Test
    fun elFrascoSumaVidaHastaElMaximoYNoSeConsumeEstandoACinco() = runBlocking {
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.LIFE_FLASK))
        assertFalse(repository.useLifeFlaskForLife()) // ya está a 5: no lo consume
        assertEquals(1, repository.inventory.first().single().quantity)

        crearDiaria("Beber agua")
        irA(dia(1))
        repository.settleElapsedPeriods()
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(4, repository.player.first().lives)

        assertTrue(repository.useLifeFlaskForLife())
        assertEquals(5, repository.player.first().lives)
        assertTrue(repository.inventory.first().isEmpty())
        assertFalse(repository.useLifeFlaskForLife())
    }

    @Test
    fun elFrascoNoResucitaDesdeCeroVidas() = runBlocking {
        dejarSinVidas()
        assertEquals(1, repository.inventory.first().single().quantity)

        assertFalse(repository.useLifeFlaskForLife())
        assertEquals(0, repository.player.first().lives)
        assertEquals(1, repository.inventory.first().single().quantity)
    }

    @Test
    fun resucitarCompletaReviveConTresVidasYReabreLosMercados() = runBlocking {
        dejarSinVidas(resurrectionTarget = 2)
        val jugador = repository.player.first()
        assertEquals(0, jugador.lives)
        assertTrue(jugador.coins > 0)

        // Con 0 vidas el mercado está cerrado aunque haya monedas.
        assertFalse(repository.buyItem(ShopCatalog.SHIELD))
        val monedasAntes = jugador.coins

        val parcial = repository.addResurrectionProgress(1)
        assertFalse(parcial.justCompleted)
        assertEquals(1, parcial.newQty)
        assertEquals(0, parcial.coinsAwarded)
        assertEquals(0, repository.player.first().lives)

        val final = repository.addResurrectionProgress(1)
        assertTrue(final.justCompleted)
        assertEquals(0, final.coinsAwarded)
        assertEquals(3, repository.player.first().lives)

        val resurreccion = repository.resurrection.first()
        assertEquals("Levantarme a la primera", resurreccion.name)
        assertEquals(2, resurreccion.targetQty)
        assertEquals(0, resurreccion.currentQty) // progreso listo para la próxima vez

        // Los mercados vuelven a abrir: la compra ya funciona.
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertEquals(monedasAntes - 40, repository.player.first().coins)
    }

    @Test
    fun elProgresoDeResurreccionConVidasNoAvanza() = runBlocking {
        try {
            repository.addResurrectionProgress(1)
            fail("Con vidas el progreso de resurrección debe rechazarse")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("0 vidas"))
        }
        assertEquals(0, repository.resurrection.first().currentQty)
    }

    @Test
    fun bajarElObjetivoDeResurreccionPorDebajoDelProgresoNoBloquea() = runBlocking {
        // Regresión B1: progreso 2/3, objetivo guardado a 2 → el siguiente
        // toque debe revivir (antes quedaba a 0 vidas sin salida).
        dejarSinVidas(resurrectionTarget = 3)
        val parcial = repository.addResurrectionProgress(2)
        assertFalse(parcial.justCompleted)
        assertEquals(2, repository.resurrection.first().currentQty)
        val monedasAntes = repository.player.first().coins

        repository.saveResurrectionConfig("Levantarme a la primera", "heart", 2)
        assertEquals(2, repository.resurrection.first().targetQty)
        assertEquals(0, repository.player.first().lives)

        val final = repository.addResurrectionProgress(1)
        assertTrue(final.justCompleted)
        assertEquals(0, final.coinsAwarded)
        assertEquals(3, repository.player.first().lives)
        assertEquals(monedasAntes, repository.player.first().coins)
        assertEquals(0, repository.resurrection.first().currentQty)
    }

    @Test
    fun sinConfiguracionInicialLaEdicionEsInmediataCualquierDia() = runBlocking {
        irA(LocalDate.of(2026, 12, 9)) // miércoles, pero sin setup manda lo inmediato
        val retoId = repository.addPunishment("Caminar 1 km")
        val id = crearDiaria("Beber agua", punishmentId = retoId)
        assertEquals(retoId, repository.missions.first().single().mission.punishmentId)

        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.updateMission(id, "Beber dos vasos", "water", MissionFrequency.DAILY, 2, retoId),
        )
        assertEquals("Beber dos vasos", repository.missions.first().single().mission.name)

        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.saveResurrectionConfig("Resucitar corriendo", "heart", 3),
        )
        assertEquals(3, repository.resurrection.first().targetQty)

        assertEquals(ChangeScheduling.APPLIED_IMMEDIATELY, repository.deletePunishment(retoId))
        assertTrue(repository.punishmentDefs.first().isEmpty())

        assertEquals(ChangeScheduling.APPLIED_IMMEDIATELY, repository.deleteMission(id))
        assertTrue(repository.missions.first().isEmpty())
    }

    @Test
    fun trasElSetupElLunesLaEdicionSeProgramaParaElMartes() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        val baseId = crearDiaria("Beber agua", punishmentId = retoId)
        val retoMartes = "Nadar 20 minutos"

        repository.completeInitialSetup()
        assertTrue(repository.player.first().setupCompleted)
        assertEquals(DayOfWeek.MONDAY, clock.today().dayOfWeek)

        val creada = repository.createMission(
            name = "Misión del martes",
            iconKey = "leaf",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
        )
        assertNull(creada.missionId)
        assertTrue(creada.scheduledTuesday)
        assertEquals(-1L, repository.addPunishment(retoMartes))
        assertEquals(
            ChangeScheduling.SCHEDULED_TUESDAY,
            repository.updateMission(baseId, "Beber tres vasos", "water", MissionFrequency.DAILY, 3, retoId),
        )
        assertEquals(
            ChangeScheduling.SCHEDULED_TUESDAY,
            repository.saveResurrectionConfig("Resucitar nadando", "water", 4),
        )

        // El mismo lunes nada de eso es visible todavía.
        val misionesLunes = repository.missions.first()
        assertEquals(listOf("Beber agua"), misionesLunes.map { it.mission.name })
        assertEquals(listOf("Caminar 1 km"), repository.punishmentDefs.first().map { it.name })
        assertEquals(1, repository.resurrection.first().targetQty)

        irA(dia(1)) // martes 00:00: lo programado se aplica al liquidar
        repository.settleElapsedPeriods()

        val misionesMartes = repository.missions.first().map { it.mission.name }
        assertTrue("Beber agua" in misionesMartes || "Beber tres vasos" in misionesMartes)
        assertTrue("Misión del martes" in misionesMartes)
        val actualizada = repository.missions.first().single { it.mission.id == baseId }
        assertEquals("Beber tres vasos", actualizada.mission.name)
        assertEquals(3, actualizada.mission.targetQty)
        assertTrue(repository.punishmentDefs.first().map { it.name }.contains(retoMartes))
        assertEquals(4, repository.resurrection.first().targetQty)
        assertEquals("Resucitar nadando", repository.resurrection.first().name)
    }

    @Test
    fun trasElSetupUnMiercolesLaEdicionFallaConMensajeEnEspanol() = runBlocking {
        val id = crearDiaria("Beber agua")
        repository.completeInitialSetup()

        irA(LocalDate.of(2026, 12, 9)) // miércoles
        try {
            repository.createMission(
                name = "Nope",
                iconKey = "leaf",
                frequency = MissionFrequency.DAILY,
                targetQty = 1,
            )
            fail("Crear tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(
                "El mensaje debe explicar lo del lunes: ${e.message}",
                e.message.orEmpty().contains("lunes"),
            )
        }
        try {
            repository.updateMission(id, "Otro", "leaf", MissionFrequency.DAILY, 1, null)
            fail("Editar tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("lunes"))
        }
        try {
            repository.deleteMission(id)
            fail("Borrar tras el setup un miércoles debe fallar")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("lunes"))
        }
        // La misión sigue ahí con su nombre original.
        assertEquals("Beber agua", repository.missions.first().single().mission.name)
    }

    @Test
    fun laMigracionDeLaV1ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-test.db"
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
            // Rediseño del Mercado: la BD es v4, la cadena completa es 1 → 2 → 3 → 4.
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
                assertNotNull(repo.resurrection.first())
                assertTrue(repo.punishmentDefs.first().isEmpty())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }
}
