package com.dblife.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dblife.app.core.FakeClock
import com.dblife.app.core.GameConfig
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
import com.dblife.app.domain.Levels
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.PlayerEffects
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests del rediseño del Mercado (Robolectric, Room en memoria y [FakeClock]):
 * catálogo de 9 objetos con límite semanal ISO, efectos de uso idempotentes
 * (dado, reloj, botas, café, paraguas, camping y semilla), XP/niveles con el
 * café y la liquidación cronológica de racha/semilla/camping. El «hoy» lo
 * manda siempre el reloj falso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryMercadoTest {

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

    private fun dia(offset: Int): LocalDate = lunes.plusDays(offset.toLong())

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

    private suspend fun stock(itemKey: String): Int =
        repository.inventory.first().firstOrNull { it.itemKey == itemKey }?.quantity ?: 0

    /** Crea una diaria, salta al día siguiente y liquida: devuelve el castigo generado. */
    private suspend fun castigoDeAyer(nombre: String, punishmentId: Long? = null) =
        crearDiaria(nombre, punishmentId).also {
            irA(dia(1))
            repository.settleElapsedPeriods()
        }

    @Test
    fun elCatalogoTieneLos9ObjetosEnOrdenConPreciosYLimitesDelUsuario() {
        val items = ShopCatalog.items
        assertEquals(9, items.size)
        assertEquals(
            listOf(
                "dice", "hourglass", "coffee", "light_boots", "mystery_seed",
                "shield", "streak_umbrella", "life_flask", "camping_day",
            ),
            items.map { it.key },
        )
        assertEquals(listOf(15, 20, 25, 25, 35, 40, 50, 60, 80), items.map { it.priceCoins })
        assertEquals(listOf(2, 2, 2, 2, 1, 2, 1, 2, 1), items.map { it.weeklyLimit })
        assertEquals(items.map { it.key }, items.map { it.iconKey })
        // Los dos objetos existentes conservan su precio de GameConfig.
        assertEquals(GameConfig.shieldPriceCoins, ShopCatalog.item(ShopCatalog.SHIELD)?.priceCoins)
        assertEquals(GameConfig.lifeFlaskPriceCoins, ShopCatalog.item(ShopCatalog.LIFE_FLASK)?.priceCoins)
        // La maceta es un adorno que se gana con la semilla: no se compra.
        assertEquals("flower_pot", ShopCatalog.FLOWER_POT)
        assertNull(ShopCatalog.item(ShopCatalog.FLOWER_POT))
    }

    @Test
    fun limiteSemanalTercerEscudoMismaSemanaFalseYSiguienteSemanaTrue() = runBlocking {
        ganarMonedas()
        assertEquals(200, repository.player.first().coins)

        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertEquals(120, repository.player.first().coins)
        assertEquals(2, stock(ShopCatalog.SHIELD))
        assertEquals(2, repository.weeklyPurchaseCounts.first()[ShopCatalog.SHIELD])

        // Tercer escudo en la misma semana ISO: bloqueado, sin cargo ni entrega.
        assertFalse(repository.buyItem(ShopCatalog.SHIELD))
        assertEquals(120, repository.player.first().coins)
        assertEquals(2, stock(ShopCatalog.SHIELD))

        // El adorno no está en el catálogo: tampoco se puede comprar.
        assertFalse(repository.buyItem(ShopCatalog.FLOWER_POT))

        irA(LocalDate.of(2026, 12, 14)) // lunes siguiente: semana ISO nueva
        assertEquals(0, repository.weeklyPurchaseCounts.first()[ShopCatalog.SHIELD] ?: 0)
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertEquals(80, repository.player.first().coins)
        assertEquals(3, stock(ShopCatalog.SHIELD))
        assertEquals(1, repository.weeklyPurchaseCounts.first()[ShopCatalog.SHIELD])
    }

    @Test
    fun elDadoCambiaElCastigoPorOtroRetoYConsumeStock() = runBlocking {
        val caminarId = repository.addPunishment("Caminar 1 km")
        val nadarId = repository.addPunishment("Nadar 20 minutos")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.DICE))

        castigoDeAyer("Beber agua", punishmentId = caminarId)
        val castigo = repository.punishments.first().single()
        assertEquals("Caminar 1 km", castigo.punishmentName)
        val deadlineOriginal = castigo.deadlineEndExclusive

        assertTrue(repository.rerollPunishment(castigo.id))

        val cambiado = repository.punishments.first().single()
        assertEquals("Nadar 20 minutos", cambiado.punishmentName)
        assertEquals(deadlineOriginal, cambiado.deadlineEndExclusive)
        assertEquals(PunishmentStatus.PENDING, cambiado.status)
        assertEquals(0, stock(ShopCatalog.DICE))
    }

    @Test
    fun elDadoSinAlternativaDevuelveFalseSinConsumir() = runBlocking {
        val unicoId = repository.addPunishment("Caminar 1 km")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.DICE))

        castigoDeAyer("Beber agua", punishmentId = unicoId)
        val castigo = repository.punishments.first().single()

        // Solo hay un reto en la lista: no hay alternativa distinta.
        assertFalse(repository.rerollPunishment(castigo.id))
        assertEquals(1, stock(ShopCatalog.DICE))
        val intacto = repository.punishments.first().single()
        assertEquals("Caminar 1 km", intacto.punishmentName)

        // Un castigo inexistente tampoco consume.
        assertFalse(repository.rerollPunishment(9999L))
        assertEquals(1, stock(ShopCatalog.DICE))
    }

    @Test
    fun elRelojDeArenaSumaUnDiaYRetrasaLaExpiracion() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.HOURGLASS))

        castigoDeAyer("Beber agua", punishmentId = retoId)
        val castigo = repository.punishments.first().single()
        assertEquals(LocalDate.of(2026, 12, 9), castigo.deadlineEndExclusive)

        assertTrue(repository.extendPunishment(castigo.id))
        assertEquals(0, stock(ShopCatalog.HOURGLASS))
        assertEquals(
            LocalDate.of(2026, 12, 10),
            repository.punishments.first().single().deadlineEndExclusive,
        )
        // Sin stock ya no se puede extender otra vez.
        assertFalse(repository.extendPunishment(castigo.id))
        assertEquals(
            LocalDate.of(2026, 12, 10),
            repository.punishments.first().single().deadlineEndExclusive,
        )

        irA(dia(2)) // miércoles: sin el reloj el castigo del lunes habría expirado hoy
        repository.settleElapsedPeriods()
        assertEquals(5, repository.player.first().lives)
        assertTrue(
            repository.punishments.first().any { it.sourcePeriodKey == "2026-12-07" },
        )
        // Se cierra el castigo del martes para aislar la expiración del lunes.
        val delMartes = repository.punishments.first().single { it.sourcePeriodKey == "2026-12-08" }
        assertTrue(repository.completePunishment(delMartes.id))

        irA(dia(3)) // jueves: ahora sí vence el castigo del lunes (−1 vida)
        repository.settleElapsedPeriods()
        assertEquals(4, repository.player.first().lives)
        assertTrue(
            repository.punishments.first().none { it.sourcePeriodKey == "2026-12-07" },
        )
    }

    @Test
    fun lasBotasMarcanReducedUnaSolaVezSinConsumirLaSegunda() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.LIGHT_BOOTS))
        assertTrue(repository.buyItem(ShopCatalog.LIGHT_BOOTS))

        castigoDeAyer("Beber agua", punishmentId = retoId)
        val castigo = repository.punishments.first().single()
        assertFalse(castigo.reduced)

        assertTrue(repository.halvePunishment(castigo.id))
        assertEquals(1, stock(ShopCatalog.LIGHT_BOOTS))
        assertTrue(repository.punishments.first().single().reduced)

        // Ya reducido: false y el stock no se toca.
        assertFalse(repository.halvePunishment(castigo.id))
        assertEquals(1, stock(ShopCatalog.LIGHT_BOOTS))
    }

    @Test
    fun losNivelesUsanUmbralesAcumuladosDe100PorNivelElevadoA15() {
        assertEquals(1, Levels.levelForTotalXp(0))
        assertEquals(1, Levels.levelForTotalXp(99))
        assertEquals(2, Levels.levelForTotalXp(100)) // 100·1^1,5
        assertEquals(2, Levels.levelForTotalXp(382))
        assertEquals(3, Levels.levelForTotalXp(383)) // +283 (100·2^1,5 redondeado)
        assertEquals(3, Levels.levelForTotalXp(902))
        assertEquals(4, Levels.levelForTotalXp(903)) // +520 (100·3^1,5 redondeado)
    }

    @Test
    fun completarUnaMisionSumaXpDeSuFrecuenciaYRecalculaElNivel() = runBlocking {
        val resultado = repository.createMission(
            name = "Meditar un rato",
            iconKey = "moon",
            frequency = MissionFrequency.MONTHLY,
            targetQty = 1,
        )
        val id = resultado.missionId ?: error("La misión mensual debía crearse de inmediato")

        val outcome = repository.addProgress(id, 1)

        assertTrue(outcome.justCompleted)
        assertEquals(200, outcome.coinsAwarded)
        assertEquals(GameConfig.xpMonthly, outcome.xpAwarded)
        val jugador = repository.player.first()
        assertEquals(100, jugador.xp)
        assertEquals(2, jugador.level) // 100 XP acumulados alcanzan el nivel 2

        // Repetir no duplica ni monedas ni XP.
        val repetido = repository.addProgress(id, 1)
        assertFalse(repetido.justCompleted)
        assertEquals(0, repetido.coinsAwarded)
        assertEquals(0, repetido.xpAwarded)
        assertEquals(100, repository.player.first().xp)
    }

    @Test
    fun elCafeDuplicaXpHoySinTocarMonedasYExpiraAMedianoche() = runBlocking {
        // Tres diarias para ganar 30 monedas y 30 XP sin contaminar el total.
        val ids = (1..4).map { crearDiaria("Diaria $it") }
        ids.take(3).forEach { repository.addProgress(it, 1) }
        assertEquals(30, repository.player.first().coins)
        assertEquals(30, repository.player.first().xp)

        assertTrue(repository.buyItem(ShopCatalog.COFFEE))
        assertTrue(repository.activateCoffee())
        assertEquals(0, stock(ShopCatalog.COFFEE))
        // El boost dura hasta el inicio de mañana (martes 00:00).
        val inicioManana = dia(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(inicioManana, repository.effects.first().xpBoostUntilEpochMs)

        // La cuarta diaria, completada hoy con el café activo: ×2 XP, mismas monedas.
        val conCafe = repository.addProgress(ids[3], 1)
        assertTrue(conCafe.justCompleted)
        assertEquals(GameConfig.dailyRewardCoins, conCafe.coinsAwarded)
        assertEquals(2 * GameConfig.xpDaily, conCafe.xpAwarded)
        assertEquals(50, repository.player.first().xp)

        irA(dia(1)) // martes: el boost ya expiró a medianoche
        val sinCafe = repository.addProgress(ids[0], 1)
        assertTrue(sinCafe.justCompleted)
        assertEquals(GameConfig.dailyRewardCoins, sinCafe.coinsAwarded)
        assertEquals(GameConfig.xpDaily, sinCafe.xpAwarded)
        assertEquals(60, repository.player.first().xp)
    }

    @Test
    fun elCafeYaActivoDevuelveFalseSinConsumirOtro() = runBlocking {
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.COFFEE))
        assertTrue(repository.buyItem(ShopCatalog.COFFEE))

        assertTrue(repository.activateCoffee())
        assertEquals(1, stock(ShopCatalog.COFFEE))

        // Ya está activo hasta mañana: reactivar no consume.
        assertFalse(repository.activateCoffee())
        assertEquals(1, stock(ShopCatalog.COFFEE))
    }

    @Test
    fun laRachaSubeConDiasPerfectosYCaeConUnFallo() = runBlocking {
        val id = crearDiaria("Beber agua")

        repository.addProgress(id, 1) // lunes completado
        irA(dia(1))
        repository.settleElapsedPeriods() // liquida el lunes perfecto
        assertEquals(1, repository.player.first().streakDays)

        repository.addProgress(id, 1) // martes completado
        irA(dia(2))
        repository.settleElapsedPeriods() // liquida el martes perfecto
        assertEquals(2, repository.player.first().streakDays)

        // El miércoles no se hace nada: al liquidar, la racha cae a 0.
        irA(dia(3))
        repository.settleElapsedPeriods()
        assertEquals(0, repository.player.first().streakDays)

        // Repetir la liquidación no resucita ni duplica la racha.
        repository.settleElapsedPeriods()
        assertEquals(0, repository.player.first().streakDays)
    }

    @Test
    fun elParaguasConservaLaRachaEnUnDiaFallidoConCastigoGenerado() = runBlocking {
        val id = crearDiaria("Beber agua")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.STREAK_UMBRELLA))
        assertTrue(repository.armUmbrella())
        assertEquals(0, stock(ShopCatalog.STREAK_UMBRELLA))
        assertTrue(repository.effects.first().umbrellaArmed)
        // Ya armado: un segundo intento no consume (sin stock, pero tampoco debe armar otro día).
        assertFalse(repository.armUmbrella())

        repository.addProgress(id, 1) // lunes completado
        irA(dia(1))
        repository.settleElapsedPeriods() // lunes perfecto: racha 1 y paraguas intacto
        assertEquals(1, repository.player.first().streakDays)
        assertTrue(repository.effects.first().umbrellaArmed)

        // El martes se falla: se genera su castigo, pero el paraguas salva la racha.
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertFalse(repository.effects.first().umbrellaArmed)
        val castigos = repository.punishments.first()
        assertTrue(castigos.any { it.sourcePeriodKey == "2026-12-08" })
        assertEquals(5, repository.player.first().lives)

        // Repetir settle no vuelve a consumir el paraguas ni a tocar la racha.
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertEquals(castigos.size, repository.punishments.first().size)
    }

    @Test
    fun elCampingReservaMananaSinCastigoNiCaidaDeRachaEseDia() = runBlocking {
        val id = crearDiaria("Beber agua")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.CAMPING_DAY))
        assertTrue(repository.scheduleCamping())
        assertEquals(0, stock(ShopCatalog.CAMPING_DAY))
        assertEquals(dia(1).toEpochDay(), repository.effects.first().campingRestEpochDay)
        // Ya hay reserva para mañana: no se puede reservar otra.
        assertFalse(repository.scheduleCamping())

        repository.addProgress(id, 1) // lunes completado
        irA(dia(1))
        repository.settleElapsedPeriods() // lunes perfecto
        assertEquals(1, repository.player.first().streakDays)
        assertEquals(dia(1).toEpochDay(), repository.effects.first().campingRestEpochDay)

        // El martes (día de camping) no se hace la diaria: al liquidar no hay
        // castigo del martes, la racha se conserva y la reserva se consume.
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertNull(repository.effects.first().campingRestEpochDay)
        assertTrue(repository.punishments.first().none { it.sourcePeriodKey == "2026-12-08" })
        assertEquals(5, repository.player.first().lives)

        // Repetir settle no reabre nada ni duplica efectos.
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertTrue(repository.punishments.first().isEmpty())

        // Al día siguiente la vida normal sigue: miércoles perfecto suma racha.
        repository.addProgress(id, 1)
        irA(dia(3))
        repository.settleElapsedPeriods()
        assertEquals(2, repository.player.first().streakDays)
    }

    @Test
    fun laSemillaFloreceTrasTresDiasPerfectosSeguidosYDaaFlowerPot() = runBlocking {
        val id = crearDiaria("Beber agua")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.MYSTERY_SEED))
        assertTrue(repository.plantSeed())
        assertEquals(0, stock(ShopCatalog.MYSTERY_SEED))
        assertEquals(lunes.toEpochDay(), repository.effects.first().seedPlantedEpochDay)
        assertEquals(0, repository.effects.first().seedPerfectDays)
        // Ya hay planta: plantar otra vez no consume (y sin stock tampoco).
        assertFalse(repository.plantSeed())

        repository.addProgress(id, 1) // lunes (día de la planta: no cuenta)
        irA(dia(1))
        repository.settleElapsedPeriods()
        assertEquals(0, repository.effects.first().seedPerfectDays)

        repository.addProgress(id, 1) // martes perfecto (1)
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.effects.first().seedPerfectDays)

        repository.addProgress(id, 1) // miércoles perfecto (2)
        irA(dia(3))
        repository.settleElapsedPeriods()
        assertEquals(2, repository.effects.first().seedPerfectDays)

        repository.addProgress(id, 1) // jueves perfecto (3): florece
        irA(dia(4))
        repository.settleElapsedPeriods()

        val efectos = repository.effects.first()
        assertNull(efectos.seedPlantedEpochDay)
        assertEquals(0, efectos.seedPerfectDays)
        assertEquals(1, stock(ShopCatalog.FLOWER_POT))

        // Repetir settle no duplica la maceta.
        repository.settleElapsedPeriods()
        assertEquals(1, stock(ShopCatalog.FLOWER_POT))
    }

    @Test
    fun laSemillaReseteaSuContadorConUnFalloIntermedio() = runBlocking {
        val id = crearDiaria("Beber agua")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.MYSTERY_SEED))
        assertTrue(repository.plantSeed())

        repository.addProgress(id, 1) // lunes: planta (no cuenta)
        irA(dia(1))
        repository.settleElapsedPeriods()
        repository.addProgress(id, 1) // martes perfecto (1)
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.effects.first().seedPerfectDays)

        // El miércoles se falla: el contador se resetea y NO hay maceta.
        irA(dia(3))
        repository.settleElapsedPeriods()
        val trasFallo = repository.effects.first()
        assertEquals(0, trasFallo.seedPerfectDays)
        assertEquals(lunes.toEpochDay(), trasFallo.seedPlantedEpochDay)
        assertEquals(0, stock(ShopCatalog.FLOWER_POT))
        assertEquals(0, repository.player.first().streakDays)

        repository.addProgress(id, 1) // jueves perfecto (vuelve a contar desde 0)
        irA(dia(4))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.effects.first().seedPerfectDays)
        assertEquals(1, repository.player.first().streakDays)
        assertEquals(0, stock(ShopCatalog.FLOWER_POT))
    }

    @Test
    fun elCampingPausaLaSemillaSinSumarNiResetear() = runBlocking {
        val id = crearDiaria("Beber agua")
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.MYSTERY_SEED))
        assertTrue(repository.buyItem(ShopCatalog.CAMPING_DAY))
        assertTrue(repository.plantSeed())
        assertTrue(repository.scheduleCamping()) // reserva el martes

        repository.addProgress(id, 1) // lunes: planta (no cuenta)
        irA(dia(1))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)

        // Martes de camping sin hacer la diaria: ni suma ni resetea la semilla.
        irA(dia(2))
        repository.settleElapsedPeriods()
        assertEquals(0, repository.effects.first().seedPerfectDays)
        assertEquals(1, repository.player.first().streakDays)

        repository.addProgress(id, 1) // miércoles perfecto: primer día que cuenta
        irA(dia(3))
        repository.settleElapsedPeriods()
        assertEquals(1, repository.effects.first().seedPerfectDays)
        assertEquals(2, repository.player.first().streakDays)
    }

    @Test
    fun efectosPorDefectoEnUnaBdNueva() = runBlocking {
        assertEquals(PlayerEffects(), repository.effects.first())
        assertTrue(repository.weeklyPurchaseCounts.first().isEmpty())
    }

    @Test
    fun migracionDeLaV3A4ConservaJugadorYCastigosYAnadeReducedYEffectState() {
        val nombreBd = "lifedigital-migracion-3a4-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV3(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, setupCompleted) " +
                    "VALUES (1, 55, 3, 1, 4, 2, 1)",
            )
            db.execSQL(
                "INSERT INTO punishment_defs (name, createdAtEpochMs) VALUES ('Caminar 1 km', 1796342400000)",
            )
            db.execSQL(
                "INSERT INTO pending_punishments (missionId, punishmentId, missionName, punishmentName, " +
                    "sourceFrequency, sourcePeriodKey, deadlineEndExclusiveEpochDay, status, generatedAtEpochMs) " +
                    "VALUES (1, 1, 'Beber agua', 'Caminar 1 km', 'DAILY', '2026-12-07', 20884, 'PENDING', 1796342400000)",
            )
            db.version = 3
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

                val castigo = repo.punishments.first().single()
                assertEquals("Caminar 1 km", castigo.punishmentName)
                assertFalse(castigo.reduced)
                assertEquals(PunishmentStatus.PENDING, castigo.status)

                // La tabla de efectos nace vacía: efectos por defecto.
                assertEquals(PlayerEffects(), repo.effects.first())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: `reduced` vale 0 y existe effect_state. En la
        // v5 (Fase 4) la migración 4→5 añade `warned` y `warningScheduled`
        // después, así que ya no es la última columna.
        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                val columnas = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(pending_punishments)", null).use { cursor ->
                    while (cursor.moveToNext()) columnas += cursor.getString(1)
                }
                assertEquals(listOf("reduced", "warned", "warningScheduled"), columnas.takeLast(3))
                db.rawQuery("SELECT reduced FROM pending_punishments", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                }

                val tablas = mutableSetOf<String>()
                db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
                    while (cursor.moveToNext()) tablas += cursor.getString(0)
                }
                assertTrue("effect_state" in tablas)
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionDeLaV1A4EnCadenaConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a4-test.db"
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
                assertEquals(PlayerEffects(), repo.effects.first())
                assertNotNull(repo.punishments.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v3 exacto (Fase 1 migrada + Fase 2 + mercado negro), sin datos. */
    private fun crearEsquemaV3(db: android.database.sqlite.SQLiteDatabase) {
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
                "`createdAtEpochMs` INTEGER NOT NULL, `blackItemId` INTEGER, `priceCoins` INTEGER, `limitType` TEXT)",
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
    }
}
