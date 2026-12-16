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
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.HealthSample
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.RecordingKind
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.domain.VerifyType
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests de objetos personalizados de tienda (BD v10, Robolectric, Room en
 * memoria y [FakeClock]): catálogo de serie con rareza/efecto, CRUD propio
 * (inmediato en inicial, lunes→martes tras el setup), validaciones, compra
 * con límite semanal/mensual, soft delete usable, consumo por efecto
 * (serie primero, luego propios; `activateItem` consume el objeto elegido),
 * efectos nuevos (doble monedas, protegido, día completado sin recompensa
 * y sacrificio) y migración 9→10 / cadena 1→10 con ficheros reales.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryObjetosPropiosTest {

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

    private fun draft(
        title: String = "Objeto propio",
        description: String = "Descripción propia",
        priceCoins: Int = 10,
        limitType: BlackLimitType = BlackLimitType.WEEKLY,
        limitCount: Int = 2,
        rarity: ShopRarity = ShopRarity.RARA,
        iconKey: String = "gem",
        effectType: ShopEffectType = ShopEffectType.ANNUL_PUNISHMENT,
    ): CustomShopItemDraft = CustomShopItemDraft(
        title = title,
        description = description,
        priceCoins = priceCoins,
        limitType = limitType,
        limitCount = limitCount,
        rarity = rarity,
        iconKey = iconKey,
        effectType = effectType,
    )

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

    /** Completa una misión mensual para tener 200 monedas. */
    private suspend fun ganarMonedas() {
        val resultado = repository.createMission(
            name = "Meditar un rato",
            iconKey = "moon",
            frequency = MissionFrequency.MONTHLY,
            targetQty = 1,
        )
        val id = resultado.missionId ?: error("La misión mensual debía crearse de inmediato")
        repository.addProgress(id, 1)
    }

    private suspend fun stock(itemKey: String): Int =
        repository.inventory.first().firstOrNull { it.itemKey == itemKey }?.quantity ?: 0

    /** Crea una diaria, salta al día siguiente y liquida: devuelve su id. */
    private suspend fun castigoDeAyer(nombre: String, punishmentId: Long? = null): Long {
        val id = crearDiaria(nombre, punishmentId)
        irA(clock.today().plusDays(1))
        repository.settleElapsedPeriods()
        return id
    }

    private suspend fun assertIA(bloque: suspend () -> Unit) {
        try {
            bloque()
            fail("Debía lanzar IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(
                "El mensaje debe venir en español: ${e.message}",
                !e.message.isNullOrBlank(),
            )
        }
    }

    private suspend fun assertEstadoLunes(bloque: suspend () -> Unit) {
        try {
            bloque()
            fail("Debía lanzar IllegalStateException por no ser lunes tras el setup")
        } catch (e: IllegalStateException) {
            assertTrue(
                "El mensaje debe explicar lo del lunes: ${e.message}",
                e.message.orEmpty().contains("lunes"),
            )
        }
    }

    // ------------------------------------------------------------------
    // Catálogo de serie: rareza y efecto (spec §2/§3)
    // ------------------------------------------------------------------

    @Test
    fun elCatalogoDeSerieLlevaRarezaYEfectoDelSpec() {
        val porClave = ShopCatalog.items.associateBy { it.key }
        fun esperado(key: String, rarity: ShopRarity, effect: ShopEffectType) {
            val item = porClave.getValue(key)
            assertEquals("$key rareza", rarity, item.rarity)
            assertEquals("$key efecto", effect, item.effectType)
            assertEquals(BlackLimitType.WEEKLY, item.limitType)
            assertEquals(item.weeklyLimit, item.limitCount)
        }
        esperado(ShopCatalog.DICE, ShopRarity.BASICO, ShopEffectType.REROLL_PUNISHMENT)
        esperado(ShopCatalog.HOURGLASS, ShopRarity.BASICO, ShopEffectType.EXTEND_DEADLINE_24H)
        esperado(ShopCatalog.COFFEE, ShopRarity.COMUN, ShopEffectType.DOUBLE_XP_TODAY)
        esperado(ShopCatalog.LIGHT_BOOTS, ShopRarity.COMUN, ShopEffectType.HALVE_PUNISHMENT)
        esperado(ShopCatalog.MYSTERY_SEED, ShopRarity.RARA, ShopEffectType.PLANT_SEED)
        esperado(ShopCatalog.SHIELD, ShopRarity.RARA, ShopEffectType.ANNUL_PUNISHMENT)
        esperado(ShopCatalog.STREAK_UMBRELLA, ShopRarity.EPICA, ShopEffectType.PROTECT_STREAK)
        esperado(ShopCatalog.LIFE_FLASK, ShopRarity.EPICA, ShopEffectType.LIFE_OR_ANNUL)
        esperado(ShopCatalog.CAMPING_DAY, ShopRarity.LEGENDARIA, ShopEffectType.REST_TOMORROW)
        assertEquals(13, ShopEffectType.entries.size)
        assertEquals(5, ShopRarity.entries.size)
    }

    @Test
    fun shopItemsSinPropiosEsElCatalogoDeSerieEnOrden() = runBlocking {
        assertEquals(ShopCatalog.items, repository.shopItems.first())
        assertEquals(ShopCatalog.items, repository.shopItemsIncludingDeleted.first())
    }

    // ------------------------------------------------------------------
    // CRUD propio en inicial (inmediato) y validaciones
    // ------------------------------------------------------------------

    @Test
    fun crearPropioEnInicialEsInmediatoYVisibleTrasLaSerie() = runBlocking {
        val key = repository.createCustomShopItem(
            draft(
                title = "Escudo casero",
                description = "Anula como el de serie",
                priceCoins = 33,
                limitCount = 3,
                rarity = ShopRarity.EPICA,
                effectType = ShopEffectType.DOUBLE_COINS_TODAY,
            ),
        )
        assertTrue("key propia: $key", key.startsWith("custom_"))

        val visibles = repository.shopItems.first()
        assertEquals(10, visibles.size)
        assertEquals(ShopCatalog.items, visibles.dropLast(1))
        val propio = visibles.last()
        assertEquals(key, propio.key)
        assertEquals("Escudo casero", propio.title)
        assertEquals("Anula como el de serie", propio.description)
        assertEquals(33, propio.priceCoins)
        assertEquals(BlackLimitType.WEEKLY, propio.limitType)
        assertEquals(3, propio.limitCount)
        assertEquals(ShopRarity.EPICA, propio.rarity)
        assertEquals("gem", propio.iconKey)
        assertEquals(ShopEffectType.DOUBLE_COINS_TODAY, propio.effectType)

        // Editar y borrar en inicial: inmediato.
        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.updateCustomShopItem(key, draft(title = "Escudo renombrado", priceCoins = 44)),
        )
        val editado = repository.shopItems.first().single { it.key == key }
        assertEquals("Escudo renombrado", editado.title)
        assertEquals(44, editado.priceCoins)

        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.deleteCustomShopItem(key),
        )
        assertTrue(repository.shopItems.first().none { it.key == key })
        // La definición borrada se conserva dormida para el Inventario.
        assertTrue(repository.shopItemsIncludingDeleted.first().any { it.key == key })
        assertEquals(ShopCatalog.items.size + 1, repository.shopItemsIncludingDeleted.first().size)
    }

    @Test
    fun lasValidacionesDelPropioLanzanEnEspanolSinCrearNada() = runBlocking {
        assertIA { repository.createCustomShopItem(draft(title = "   ")) }
        assertIA { repository.createCustomShopItem(draft(priceCoins = 0)) }
        assertIA { repository.createCustomShopItem(draft(priceCoins = -5)) }
        assertIA { repository.createCustomShopItem(draft(limitCount = 0)) }
        assertIA {
            repository.createCustomShopItem(
                draft(limitType = BlackLimitType.WEEKLY, limitCount = 6),
            )
        }
        assertIA {
            repository.createCustomShopItem(
                draft(limitType = BlackLimitType.MONTHLY, limitCount = 0),
            )
        }
        assertIA {
            repository.createCustomShopItem(
                draft(limitType = BlackLimitType.MONTHLY, limitCount = 4),
            )
        }
        assertIA { repository.createCustomShopItem(draft(iconKey = "icono_inventado_xyz")) }
        // Solo caben los 9 de serie: ninguna validación creó nada.
        assertEquals(ShopCatalog.items, repository.shopItemsIncludingDeleted.first())

        // Los extremos válidos sí se aceptan.
        repository.createCustomShopItem(draft(title = "Semanal 5", limitCount = 5))
        repository.createCustomShopItem(
            draft(title = "Mensual 3", limitType = BlackLimitType.MONTHLY, limitCount = 3),
        )
        assertEquals(ShopCatalog.items.size + 2, repository.shopItems.first().size)

        // Los de serie no se editan ni se borran; claves inexistentes tampoco.
        assertIA { repository.updateCustomShopItem(ShopCatalog.SHIELD, draft()) }
        assertIA { repository.deleteCustomShopItem(ShopCatalog.SHIELD) }
        assertIA { repository.updateCustomShopItem("custom_no_existe", draft()) }
        assertIA { repository.deleteCustomShopItem("custom_no_existe") }
        assertEquals(ShopCatalog.items.size + 2, repository.shopItems.first().size)
    }

    @Test
    fun trasElSetupElLunesElCrudPropioSeProgramaParaElMartes() = runBlocking {
        val keyA = repository.createCustomShopItem(draft(title = "Objeto A"))
        repository.completeInitialSetup()
        assertTrue(repository.player.first().setupCompleted)

        // Lunes tras el setup: crear/editar quedan programados, invisibles hoy.
        val keyB = repository.createCustomShopItem(draft(title = "Objeto B"))
        assertTrue(keyB.startsWith("custom_"))
        assertEquals(
            ChangeScheduling.SCHEDULED_TUESDAY,
            repository.updateCustomShopItem(keyA, draft(title = "Objeto A editado")),
        )
        assertTrue(repository.shopItems.first().none { it.key == keyB })
        assertEquals(
            "Objeto A",
            repository.shopItems.first().single { it.key == keyA }.title,
        )

        irA(dia(1)) // martes: al liquidar se aplica lo programado
        repository.settleElapsedPeriods()
        assertTrue(repository.shopItems.first().any { it.key == keyB })
        assertEquals(
            "Objeto A editado",
            repository.shopItems.first().single { it.key == keyA }.title,
        )

        // El borrado también sigue lunes→martes (siguiente lunes).
        irA(LocalDate.of(2026, 12, 14))
        assertEquals(
            ChangeScheduling.SCHEDULED_TUESDAY,
            repository.deleteCustomShopItem(keyB),
        )
        assertTrue(repository.shopItems.first().any { it.key == keyB })

        irA(LocalDate.of(2026, 12, 15))
        repository.settleElapsedPeriods()
        assertTrue(repository.shopItems.first().none { it.key == keyB })
        assertFalse(repository.buyItem(keyB))
    }

    @Test
    fun trasElSetupUnMiercolesElCrudPropioFallaExplicandoLoDelLunes() = runBlocking {
        val key = repository.createCustomShopItem(draft())
        repository.completeInitialSetup()
        irA(LocalDate.of(2026, 12, 9)) // miércoles

        assertEstadoLunes { repository.createCustomShopItem(draft(title = "Otro")) }
        assertEstadoLunes { repository.updateCustomShopItem(key, draft(title = "Tarde")) }
        assertEstadoLunes { repository.deleteCustomShopItem(key) }

        // Nada cambió.
        assertEquals("Objeto propio", repository.shopItems.first().single { it.key == key }.title)
    }

    // ------------------------------------------------------------------
    // Compra de propios: límites semanal y mensual, borrado no comprable
    // ------------------------------------------------------------------

    @Test
    fun compraDePropioRespetaLimiteSemanalYMReservaElSaldo() = runBlocking {
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, limitType = BlackLimitType.WEEKLY, limitCount = 2),
        )
        ganarMonedas()
        assertEquals(200, repository.player.first().coins)

        assertTrue(repository.buyItem(key))
        assertTrue(repository.buyItem(key))
        assertEquals(180, repository.player.first().coins)
        assertEquals(2, stock(key))
        assertEquals(2, repository.weeklyPurchaseCounts.first()[key])

        // Tercero en la misma semana: false, sin cargo ni entrega.
        assertFalse(repository.buyItem(key))
        assertEquals(180, repository.player.first().coins)
        assertEquals(2, stock(key))

        irA(LocalDate.of(2026, 12, 14)) // lunes siguiente
        assertEquals(0, repository.weeklyPurchaseCounts.first()[key] ?: 0)
        assertTrue(repository.buyItem(key))
        assertEquals(3, stock(key))
    }

    @Test
    fun compraDePropioRespetaLimiteMensualContadoDesdePurchaseLogs() = runBlocking {
        val key = repository.createCustomShopItem(
            draft(
                priceCoins = 10,
                limitType = BlackLimitType.MONTHLY,
                limitCount = 2,
                effectType = ShopEffectType.DOUBLE_XP_TODAY,
            ),
        )
        ganarMonedas()

        assertTrue(repository.buyItem(key))
        assertTrue(repository.buyItem(key))
        assertEquals(2, repository.monthlyPurchaseCounts.first()[key])
        assertFalse(repository.buyItem(key)) // tercero en diciembre: bloqueado
        assertEquals(180, repository.player.first().coins)
        assertEquals(2, stock(key))

        irA(LocalDate.of(2027, 1, 4)) // lunes de enero: mes nuevo
        assertEquals(0, repository.monthlyPurchaseCounts.first()[key] ?: 0)
        assertTrue(repository.buyItem(key))
        assertEquals(3, stock(key))
    }

    @Test
    fun borradoConStockSigueUsableYComprarBorradoEsFalse() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        val key = repository.createCustomShopItem(draft(priceCoins = 10))
        ganarMonedas()
        assertTrue(repository.buyItem(key))
        repository.deleteCustomShopItem(key)
        assertTrue(repository.shopItems.first().none { it.key == key })
        assertFalse(repository.buyItem(key))

        castigoDeAyer("Beber agua", punishmentId = retoId)
        val castigo = repository.punishments.first().single()

        // El stock del borrado anula consumiendo el propio.
        assertTrue(repository.useShieldOnPunishment(castigo.id))
        assertTrue(repository.punishments.first().isEmpty())
        assertEquals(0, stock(key))
        // Sin stock desaparece del inventario (la def queda dormida).
        assertTrue(repository.inventory.first().none { it.itemKey == key })
        assertTrue(repository.shopItemsIncludingDeleted.first().any { it.key == key })
    }

    // ------------------------------------------------------------------
    // Consumo por efecto: serie primero, luego propios por creación
    // ------------------------------------------------------------------

    @Test
    fun elGestoGenericoConsumePrimeroElDeSerieYSoloDespuesElPropio() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        val keyPropia = repository.createCustomShopItem(draft(priceCoins = 10))
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        assertTrue(repository.buyItem(keyPropia))

        val primeraDiaria = castigoDeAyer("Beber agua", punishmentId = retoId)
        val primerCastigo = repository.punishments.first().single()
        assertTrue(repository.useShieldOnPunishment(primerCastigo.id))
        assertEquals(0, stock(ShopCatalog.SHIELD)) // primero el de serie
        assertEquals(1, stock(keyPropia))

        // Segundo fallo (martes): ahora consume el propio tipo escudo. La
        // primera diaria se completa hoy para que solo falle la segunda.
        repository.addProgress(primeraDiaria, 1)
        crearDiaria("Beber agua otra vez", punishmentId = retoId)
        irA(dia(2))
        repository.settleElapsedPeriods()
        val segundoCastigo = repository.punishments.first().single()
        assertTrue(repository.useShieldOnPunishment(segundoCastigo.id))
        assertEquals(0, stock(keyPropia))
        assertTrue(repository.punishments.first().isEmpty())
    }

    @Test
    fun activateItemConsumeElObjetoElegidoSinTocarElDeSerie() = runBlocking {
        val keyPropia = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.DOUBLE_XP_TODAY),
        )
        val keyDirigida = repository.createCustomShopItem(
            draft(title = "Anula propio", priceCoins = 10),
        )
        ganarMonedas()
        assertTrue(repository.buyItem(ShopCatalog.COFFEE))
        assertTrue(repository.buyItem(keyPropia))
        assertTrue(repository.buyItem(keyDirigida))

        // Un efecto dirigido no se activa en genérico: false sin consumir.
        assertFalse(repository.activateItem(keyDirigida))
        assertEquals(1, stock(keyDirigida))

        // Con el propio elegido como café: consume el propio, no el de serie.
        assertTrue(repository.activateItem(keyPropia))
        assertEquals(0, stock(keyPropia))
        assertEquals(1, stock(ShopCatalog.COFFEE))
        assertNotNull(repository.effects.first().xpBoostUntilEpochMs)

        // Ya activo no consume nada; al día siguiente el método dedicado
        // `activateCoffee` (serie) sí consume el café de serie.
        assertFalse(repository.activateItem(ShopCatalog.COFFEE))
        assertEquals(1, stock(ShopCatalog.COFFEE))
        irA(dia(1))
        assertTrue(repository.activateCoffee())
        assertEquals(0, stock(ShopCatalog.COFFEE))
    }

    // ------------------------------------------------------------------
    // Efectos nuevos
    // ------------------------------------------------------------------

    @Test
    fun dobleMonedasMultiplicaSoloMonedasTrasLaRachaYCaducaAlCambiarDeDia() = runBlocking {
        val diariaId = crearDiaria("Beber agua")
        val key = repository.createCustomShopItem(
            draft(
                priceCoins = 10,
                limitCount = 3,
                effectType = ShopEffectType.DOUBLE_COINS_TODAY,
            ),
        )
        ganarMonedas() // 200 monedas, 100 XP (antes del boost)
        assertTrue(repository.buyItem(key))
        assertTrue(repository.buyItem(key))

        assertTrue(repository.activateItem(key))
        assertEquals(1, stock(key))
        val inicioManana = dia(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(inicioManana, repository.effects.first().coinsBoostUntilEpochMs)
        // Segunda activación el mismo día: false sin consumir.
        assertFalse(repository.activateItem(key))
        assertEquals(1, stock(key))

        val conBoost = repository.addProgress(diariaId, 1)
        assertTrue(conBoost.justCompleted)
        assertEquals(2 * GameConfig.dailyRewardCoins, conBoost.coinsAwarded)
        assertEquals(GameConfig.xpDaily, conBoost.xpAwarded) // el XP no se multiplica
        assertEquals(200 - 20 + 20, repository.player.first().coins)
        assertEquals(110, repository.player.first().xp)

        irA(dia(1)) // martes: el boost expiró a medianoche
        val sinBoost = repository.addProgress(diariaId, 1)
        assertTrue(sinBoost.justCompleted)
        assertEquals(GameConfig.dailyRewardCoins, sinBoost.coinsAwarded)
        assertEquals(GameConfig.xpDaily, sinBoost.xpAwarded)
    }

    @Test
    fun diaProtegidoSuprimeElCastigoYConservaLaRachaComoElDescanso() = runBlocking {
        val diariaId = crearDiaria("Beber agua")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.PROTECTED_DAY),
        )
        ganarMonedas()
        assertTrue(repository.buyItem(key))

        repository.addProgress(diariaId, 1) // lunes perfecto
        irA(dia(1)) // martes
        assertTrue(repository.activateItem(key)) // protege HOY (martes)
        assertEquals(0, stock(key))
        assertEquals(dia(1).toEpochDay(), repository.effects.first().protectedEpochDay)
        // Repetir protegido hoy: false sin consumir (sin stock, pero tampoco debe fallar).
        assertFalse(repository.activateItem(key))

        irA(dia(2)) // miércoles: liquida el martes protegido y fallado
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays) // racha conservada
        assertEquals(5, repository.player.first().lives)
        assertTrue(
            repository.punishments.first().none { it.sourcePeriodKey == "2026-12-08" },
        )
        assertNull(repository.effects.first().protectedEpochDay)

        // Repetir la liquidación no reabre nada.
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertTrue(repository.punishments.first().isEmpty())
    }

    @Test
    fun diaCompletadoSinRecompensaNoPagaAhoraNiAlLiquidar() = runBlocking {
        val diaria1 = crearDiaria("Beber agua")
        val diaria2 = crearDiaria("Leer")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.COMPLETE_TODAY_NO_REWARD),
        )
        ganarMonedas() // 200 monedas, 100 XP
        assertTrue(repository.buyItem(key))
        assertEquals(190, repository.player.first().coins)

        assertTrue(repository.activateItem(key))
        assertEquals(0, stock(key))

        val misiones = repository.missions.first()
        assertTrue(misiones.all { it.completed && it.currentQty == it.mission.targetQty })
        assertEquals(190, repository.player.first().coins)
        assertEquals(100, repository.player.first().xp)

        // Marcarlas a mano ya no paga (barrera cerrada: rewarded=true interno).
        val repetido = repository.addProgress(diaria1, 1)
        assertFalse(repetido.justCompleted)
        assertEquals(0, repetido.coinsAwarded)
        assertEquals(0, repetido.xpAwarded)
        assertEquals(190, repository.player.first().coins)

        irA(dia(1)) // martes: liquida el lunes «perfecto»
        repository.settleElapsedPeriods()
        assertEquals(1, repository.player.first().streakDays)
        assertTrue(repository.punishments.first().isEmpty())
        assertEquals(190, repository.player.first().coins) // sin doble cobro al liquidar
        assertEquals(100, repository.player.first().xp)

        // El martes la vida normal sigue: completar paga de nuevo.
        val martes = repository.addProgress(diaria2, 1)
        assertTrue(martes.justCompleted)
        assertEquals(GameConfig.dailyRewardCoins, martes.coinsAwarded)
    }

    /**
     * Regresión B1: el día completado sin recompensa sobre una misión de
     * salud nunca paga, ni siquiera si Health Connect baja el progreso por
     * debajo del objetivo y luego lo vuelve a cruzar (barrera de recompensa
     * cerrada: `rewarded=true` interno con el qty a objetivo al activar).
     */
    @Test
    fun diaCompletadoSinRecompensaEnSaludNuncaPagaTrasBajadaYRecruceDeHC() = runBlocking {
        val fakeSalud = FakeHealthDataSource().apply {
            permissions[HealthKind.STEPS] = true
            samplesByKind[HealthKind.STEPS] = listOf(HealthSample(3_000, RecordingKind.ACTIVE))
        }
        val repoSalud = RoomGameRepository(database, clock, fakeSalud)

        val resultado = repository.createMission(
            name = "Caminar 10000 pasos",
            iconKey = "walk",
            frequency = MissionFrequency.DAILY,
            targetQty = 10_000,
            verifyType = VerifyType.HEALTH_CONNECT,
            healthKind = HealthKind.STEPS,
        )
        val saludId = resultado.missionId ?: error("la misión de salud debía crearse de inmediato")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.COMPLETE_TODAY_NO_REWARD),
        )
        ganarMonedas() // 200 monedas, 100 XP (compra previa al efecto)
        assertTrue(repository.buyItem(key))
        assertEquals(190, repository.player.first().coins)
        assertEquals(100, repository.player.first().xp)

        assertTrue(repository.activateItem(key))
        val trasActivar = repository.missions.first().single { it.mission.id == saludId }
        assertTrue(trasActivar.completed)
        assertEquals(10_000, trasActivar.currentQty)
        assertEquals(190, repository.player.first().coins) // sin cobro al activar
        assertEquals(100, repository.player.first().xp)

        // El total verificado (3000) está por debajo del objetivo: la sync
        // fija el progreso al total (puede quedar incompleta) pero no paga.
        assertEquals(1, repoSalud.refreshHealthProgress())
        assertEquals(190, repository.player.first().coins)
        assertEquals(100, repository.player.first().xp)
        assertEquals(3_000, repository.missions.first().single { it.mission.id == saludId }.currentQty)

        // El total alcanza el objetivo: la barrera cerrada impide el cobro
        // que daría `rewarded=false` al re-cruzar el objetivo.
        fakeSalud.samplesByKind[HealthKind.STEPS] = listOf(HealthSample(10_000, RecordingKind.ACTIVE))
        assertEquals(1, repoSalud.refreshHealthProgress())
        assertEquals(190, repository.player.first().coins)
        assertEquals(100, repository.player.first().xp)
        assertTrue(repository.missions.first().single { it.mission.id == saludId }.completed)

        // La liquidación trata el lunes como completado: sin castigo ni pago.
        irA(dia(1))
        repository.settleElapsedPeriods()
        assertTrue(
            repository.punishments.first().none { it.sourcePeriodKey == "2026-12-07" },
        )
        assertEquals(190, repository.player.first().coins)
        assertEquals(100, repository.player.first().xp)
    }

    /** Fuente de salud falsa: permisos y muestras por tipo (patrón de la Fase 4). */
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

    @Test
    fun sacrificioCompletaManualCobrandoUnaVezMenosUnaVida() = runBlocking {
        val resultado = repository.createMission(
            name = "Leer dos páginas",
            iconKey = "book",
            frequency = MissionFrequency.DAILY,
            targetQty = 2,
        )
        val missionId = resultado.missionId ?: error("debía crearse de inmediato")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, limitCount = 3, effectType = ShopEffectType.SACRIFICE_LIFE),
        )
        ganarMonedas()
        assertTrue(repository.buyItem(key))
        assertTrue(repository.buyItem(key))

        // Un objeto sin el efecto no sirve de sacrificio: no consume ni quita vida.
        assertTrue(repository.buyItem(ShopCatalog.SHIELD))
        val monedasAntes = repository.player.first().coins
        assertFalse(repository.sacrificeCompleteMission(ShopCatalog.SHIELD, missionId))
        assertEquals(1, stock(ShopCatalog.SHIELD))
        assertEquals(5, repository.player.first().lives)
        assertEquals(monedasAntes, repository.player.first().coins)

        assertTrue(repository.sacrificeCompleteMission(key, missionId))
        assertEquals(1, stock(key))
        assertEquals(4, repository.player.first().lives)
        assertEquals(monedasAntes + GameConfig.dailyRewardCoins, repository.player.first().coins)
        assertEquals(110, repository.player.first().xp)
        assertTrue(repository.missions.first().single { it.mission.id == missionId }.completed)

        // Repetir sobre la ya completada: false, sin consumir ni restar vida.
        assertFalse(repository.sacrificeCompleteMission(key, missionId))
        assertEquals(1, stock(key))
        assertEquals(4, repository.player.first().lives)
        assertEquals(monedasAntes + GameConfig.dailyRewardCoins, repository.player.first().coins)
    }

    @Test
    fun sacrificioCompletaTemporizadorYSaludSinDoblePago() = runBlocking {
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, limitCount = 3, effectType = ShopEffectType.SACRIFICE_LIFE),
        )
        val timerResult = repository.createMission(
            name = "Respirar 5 minutos",
            iconKey = "moon",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            verifyType = VerifyType.TIMER,
            timerMinutes = 5,
        )
        val timerId = timerResult.missionId ?: error("debía crearse de inmediato")
        val healthResult = repository.createMission(
            name = "Caminar 100 pasos",
            iconKey = "walk",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            verifyType = VerifyType.HEALTH_CONNECT,
            healthKind = HealthKind.STEPS,
        )
        val healthId = healthResult.missionId ?: error("debía crearse de inmediato")

        ganarMonedas()
        assertTrue(repository.buyItem(key))
        assertTrue(repository.buyItem(key))

        val sesion = repository.startTimer(timerId)
        assertTrue(repository.sacrificeCompleteMission(key, timerId))
        assertEquals(4, repository.player.first().lives)
        assertTrue(repository.missions.first().single { it.mission.id == timerId }.completed)
        // La sesión en curso queda cancelada: completarla ya no paga dos veces.
        val monedasTrasTimer = repository.player.first().coins
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(monedasTrasTimer, repository.player.first().coins)

        assertTrue(repository.sacrificeCompleteMission(key, healthId))
        assertEquals(3, repository.player.first().lives)
        assertTrue(repository.missions.first().single { it.mission.id == healthId }.completed)
        assertEquals(
            monedasTrasTimer + GameConfig.dailyRewardCoins,
            repository.player.first().coins,
        )
        assertEquals(0, stock(key))
    }

    @Test
    fun sacrificioAnulaCastigoConMenosUnaVidaYSinPagar() = runBlocking {
        val retoId = repository.addPunishment("Caminar 1 km")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.SACRIFICE_LIFE),
        )
        ganarMonedas()
        assertTrue(repository.buyItem(key))

        castigoDeAyer("Beber agua", punishmentId = retoId)
        val castigo = repository.punishments.first().single()
        val monedasAntes = repository.player.first().coins

        assertTrue(repository.sacrificeAnnulPunishment(key, castigo.id))
        assertTrue(repository.punishments.first().isEmpty())
        assertEquals(4, repository.player.first().lives)
        assertEquals(0, stock(key))
        assertEquals(monedasAntes, repository.player.first().coins) // anular no paga

        // Repetir ya no consume (sin stock) ni toca vidas.
        assertFalse(repository.sacrificeAnnulPunishment(key, castigo.id))
        assertEquals(4, repository.player.first().lives)
    }

    @Test
    fun sacrificioConCeroVidasNoReviveNiConsume() = runBlocking {
        val resultado = repository.createMission(
            name = "Beber agua",
            iconKey = "water",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
        )
        val missionId = resultado.missionId ?: error("debía crearse de inmediato")
        val key = repository.createCustomShopItem(
            draft(priceCoins = 10, effectType = ShopEffectType.SACRIFICE_LIFE),
        )
        // Jugador a 0 vidas con el sacrificio en el inventario (vía Room).
        database.playerDao().insertPlayer(
            PlayerStateEntity(
                id = PlayerStateEntity.PLAYER_ID,
                coins = 200,
                xp = 0,
                level = 1,
                lives = 0,
                streakDays = 0,
                setupCompleted = false,
            ),
        )
        database.inventoryDao().upsertInventoryItem(
            InventoryItemEntity(
                itemKey = key,
                quantity = 1,
                updatedAtEpochMs = clock.now().toEpochMilli(),
            ),
        )

        assertFalse(repository.sacrificeCompleteMission(key, missionId))
        assertFalse(repository.sacrificeAnnulPunishment(key, 9999L))
        assertEquals(0, repository.player.first().lives) // no revive
        assertEquals(1, stock(key)) // no consume
        assertEquals(200, repository.player.first().coins)
    }

    // ------------------------------------------------------------------
    // Migración 9→10 y cadena 1→10 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV9A10ConservaDatosYAñadeShopItemDefsYEfectosNuevos() {
        val nombreBd = "lifedigital-migracion-9a10-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV9(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, " +
                    "setupCompleted, displayName) " +
                    "VALUES (1, 66, 20, 2, 4, 5, 1, 'Alex')",
            )
            db.execSQL(
                "INSERT INTO settings (id, characterImagePath, lastUpdateCheckEpochMs, " +
                    "dismissedUpdateVersionCode) VALUES (1, '/tmp/personaje.png', 1234, 2)",
            )
            db.execSQL(
                "INSERT INTO effect_state (id, xpBoostUntilEpochMs, umbrellaArmed, " +
                    "campingRestEpochDay, seedPlantedEpochDay, seedPerfectDays) " +
                    "VALUES (1, 9999, 1, NULL, NULL, 0)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, " +
                    "createdAtEpochMs, punishmentId, timerMinutes, healthKind) " +
                    "VALUES ('Beber agua', 'water', 'DAILY', 'MANUAL', 1, 1796342400000, " +
                    "NULL, 0, 'STEPS')",
            )
            db.version = 9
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
                assertEquals("/tmp/personaje.png", repo.characterImagePath.first())
                assertEquals(1234L, repo.lastUpdateCheckEpochMs.first())
                assertEquals(2, repo.dismissedUpdateVersionCode.first())
                val efectos = repo.effects.first()
                assertEquals(9999L, efectos.xpBoostUntilEpochMs)
                assertTrue(efectos.umbrellaArmed)
                assertNull(efectos.coinsBoostUntilEpochMs)
                assertNull(efectos.protectedEpochDay)
                assertEquals("Beber agua", repo.missions.first().single().mission.name)
                assertEquals(ShopCatalog.items, repo.shopItems.first())
            }
        } finally {
            migrada.close()
        }

        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                val tablas = mutableSetOf<String>()
                db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c ->
                    while (c.moveToNext()) tablas += c.getString(0)
                }
                assertTrue("shop_item_defs" in tablas)

                val columnasEfectos = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(effect_state)", null).use { c ->
                    while (c.moveToNext()) columnasEfectos += c.getString(1)
                }
                assertEquals(
                    listOf("coinsBoostUntilEpochMs", "protectedEpochDay"),
                    columnasEfectos.takeLast(2),
                )

                val columnasPendientes = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(pending_config_changes)", null).use { c ->
                    while (c.moveToNext()) columnasPendientes += c.getString(1)
                }
                assertEquals(
                    listOf("shopItemKey", "description", "limitCount", "rarity", "effectType"),
                    columnasPendientes.takeLast(5),
                )

                val columnasShop = mutableListOf<String>()
                db.rawQuery("PRAGMA table_info(shop_item_defs)", null).use { c ->
                    while (c.moveToNext()) columnasShop += c.getString(1)
                }
                assertEquals(
                    listOf(
                        "key", "title", "description", "priceCoins", "limitType", "limitCount",
                        "rarity", "iconKey", "effectType", "deleted", "createdAtEpochMs",
                    ),
                    columnasShop,
                )
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A10ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a10-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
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
                assertFalse(jugador.setupCompleted)
                assertEquals("", jugador.displayName)
                assertEquals("Beber agua", repo.missions.first().single().mission.name)
                assertEquals(PlayerEffects(), repo.effects.first())
                assertEquals(ShopCatalog.items, repo.shopItems.first())
                assertNull(repo.characterImagePath.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v9 exacto (v8 + columnas del chequeo en `settings`), sin datos. */
    private fun crearEsquemaV9(db: android.database.sqlite.SQLiteDatabase) {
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
                "`characterImagePath` TEXT, `lastUpdateCheckEpochMs` INTEGER NOT NULL DEFAULT 0, " +
                "`dismissedUpdateVersionCode` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
        )
    }
}
