package com.dblife.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.ui.screens.buildActiveEffectNotices
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId

/**
 * Humo de los avisos de efectos activos arriba en Inicio (Robolectric,
 * patrón de la casa: bypass de onboarding y siembra vía repositorio):
 * sin efectos no se pinta ningún aviso; tras activar Doble XP (café de
 * serie), Paraguas de racha (serie), Doble monedas, Día protegido,
 * Descanso de acampada (para mañana) y Semilla plantada (propios vía
 * `activateItem`), Inicio muestra una notificación por efecto con su
 * nombre y su duración/estado, con la descripción accesible completa.
 * Captura `inicio-efectos-activos.png` a 411 dp.
 *
 * Además fija con un «ahora» de presentación fijo (sin tocar el reloj de
 * dominio) el cálculo puro de `buildActiveEffectNotices`: el filtro
 * `> ahora` que hace desaparecer cada aviso al expirar y los formatos de
 * duración. El ticker real de 20 s no se espera en Robolectric: la
 * desaparición automática queda fijada por ese filtro temporal.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class EfectosInicioSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                    // Humo heredado: ejercita las pantallas en modo inicial
                    // libre sin pasar por la puerta de onboarding (ver
                    // LocalOnboardingBypass en LifeDigitalShell).
                    LocalOnboardingBypass provides true,
                ) {
                    LifeDigitalShell()
                }
            }
        }
        pump()
        pump()
    }

    // ---------- Acceso directo a la semántica (sin esperar a idle) ----------

    private fun windowViews(): List<View> {
        val decor = composeRule.activity.window.decorView
        return try {
            val clazz = Class.forName("android.view.WindowManagerGlobal")
            val instance = clazz.getMethod("getInstance").invoke(null)
            val field = clazz.getDeclaredField("mViews")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val views = field.get(instance) as? List<View>
            views?.takeIf { it.isNotEmpty() } ?: listOf(decor)
        } catch (e: Throwable) {
            println("Semántica: WindowManagerGlobal.mViews no disponible (${e.javaClass.simpleName}: ${e.message}); solo decor")
            listOf(decor)
        }
    }

    private fun composeViews(): List<View> {
        val out = mutableListOf<View>()
        fun visit(v: View) {
            if (v.javaClass.simpleName == "AndroidComposeView") out.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) visit(v.getChildAt(i))
        }
        windowViews().forEach(::visit)
        return out
    }

    private fun semanticsOwners(): List<SemanticsOwner> {
        val out = mutableListOf<SemanticsOwner>()
        for (view in composeViews()) {
            for (method in listOf("getMergedSemanticsOwner", "getSemanticsOwner")) {
                try {
                    val owner = view.javaClass.getMethod(method).invoke(view) as? SemanticsOwner
                    if (owner != null) {
                        out.add(owner)
                        break
                    }
                } catch (e: Throwable) {
                    println("Semántica: getter $method no disponible (${e.javaClass.simpleName}: ${e.message})")
                }
            }
        }
        return out
    }

    private fun allNodes(): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            out.add(n)
            n.children.forEach(::walk)
        }
        semanticsOwners().forEach { it.rootSemanticsNode?.let(::walk) }
        return out
    }

    private fun textosDe(n: SemanticsNode): List<String> =
        if (n.config.contains(SemanticsProperties.Text)) {
            n.config[SemanticsProperties.Text].map { it.text }
        } else {
            emptyList()
        }

    private fun descDe(n: SemanticsNode): List<String> =
        if (n.config.contains(SemanticsProperties.ContentDescription)) {
            n.config[SemanticsProperties.ContentDescription]
        } else {
            emptyList()
        }

    private fun pump() {
        ShadowLooper.idleMainLooper()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
    }

    private fun esperar(condicion: () -> Boolean, descripcion: String) {
        repeat(80) {
            pump()
            if (condicion()) return
            Thread.sleep(30)
        }
        assertTrue("Timeout esperando: $descripcion", condicion())
    }

    private fun existeTexto(texto: String): Boolean =
        allNodes().any { textosDe(it).contains(texto) }

    private fun existeTextoCoincide(patron: Regex): Boolean =
        allNodes().flatMap { textosDe(it) }.any { patron.matches(it) }

    private fun existeDescripcionPrefijo(prefijo: String): Boolean =
        allNodes().flatMap { descDe(it) }.any { it.startsWith(prefijo) }

    /** ¿Hay algún aviso de efecto pintado (titular o descripción accesible)? */
    private fun hayAlgunAviso(): Boolean =
        allNodes().any { nodo ->
            textosDe(nodo).any { it.startsWith("Efecto ·") } ||
                descDe(nodo).any { it.startsWith("Efecto ") }
        }

    private fun captura(nombre: String) {
        val dir = File(System.getProperty("user.dir"), "build/test-screenshots")
        dir.mkdirs()
        val out = File(dir, "$nombre.png")
        val decor = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            decor.width.coerceAtLeast(1),
            decor.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        decor.draw(canvas)
        for (view in windowViews()) {
            if (view === decor) continue
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            val save = canvas.save()
            canvas.translate(loc[0].toFloat(), loc[1].toFloat())
            view.draw(canvas)
            canvas.restoreToCount(save)
        }
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("Captura guardada: ${out.absolutePath}")
    }

    private fun repository() =
        (composeRule.activity.applicationContext as LifeDigitalApp).container.repository

    /**
     * Siembra un objeto PROPIO de 10 monedas con [efecto] vía repositorio
     * (modo inicial: aplica al instante), lo compra y lo activa con
     * `activateItem`, afirmando cada paso en el origen.
     */
    private fun activarEfectoPropio(titulo: String, efecto: ShopEffectType, icono: String) {
        val repository = repository()
        val key = runBlocking {
            repository.createCustomShopItem(
                CustomShopItemDraft(
                    title = titulo,
                    description = "Objeto propio de prueba para los avisos de Inicio.",
                    priceCoins = 10,
                    limitType = BlackLimitType.WEEKLY,
                    limitCount = 2,
                    rarity = ShopRarity.COMUN,
                    iconKey = icono,
                    effectType = efecto,
                ),
            )
        }
        assertTrue("la clave propia debe empezar por custom_: $key", key.startsWith("custom_"))
        runBlocking {
            assertTrue("compra de $titulo", repository.buyItem(key))
            assertTrue("activación de $titulo", repository.activateItem(key))
        }
        pump()
    }

    @Test
    fun inicioMuestraAvisosDeEfectosActivos() {
        pump()
        esperar({ existeTexto("Tus misiones") }, "que Inicio pinte su cabecera")
        // Sin efectos activos: no se pinta ningún aviso (ni hueco vacío
        // que se pueda afirmar: simplemente no hay nodos de aviso).
        assertTrue(
            "sin efectos no debe haber ningún aviso en Inicio",
            !hayAlgunAviso(),
        )

        // Serie vía repositorio: una mensual (+200) financia el café (25)
        // y el paraguas (50); los cuatro propios cuestan 10 cada uno.
        runBlocking {
            val repository = repository()
            val resultado = repository.createMission(
                name = "PRUEBA mensual efectos",
                iconKey = "moon",
                frequency = MissionFrequency.MONTHLY,
                targetQty = 1,
            )
            val id = resultado.missionId
                ?: error("La misión mensual debía crearse de inmediato")
            repository.addProgress(id, 1)
            assertTrue("compra del café de serie", repository.buyItem(ShopCatalog.COFFEE))
            assertTrue("activación del café de serie", repository.activateCoffee())
            assertTrue(
                "compra del paraguas de serie",
                repository.buyItem(ShopCatalog.STREAK_UMBRELLA),
            )
            assertTrue("activación del paraguas de serie", repository.armUmbrella())
        }
        pump()
        activarEfectoPropio(
            "PRUEBA doble monedas aviso",
            ShopEffectType.DOUBLE_COINS_TODAY,
            "star",
        )
        activarEfectoPropio(
            "PRUEBA día protegido aviso",
            ShopEffectType.PROTECTED_DAY,
            "shield",
        )
        activarEfectoPropio(
            "PRUEBA acampada aviso",
            ShopEffectType.REST_TOMORROW,
            "camping_day",
        )
        activarEfectoPropio(
            "PRUEBA semilla aviso",
            ShopEffectType.PLANT_SEED,
            "mystery_seed",
        )
        // El estado sembrado es el que el dominio considera vigente.
        val efectos = runBlocking { repository().effects.first() }
        val ahoraMs = System.currentTimeMillis()
        val hoy = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
        assertTrue(
            "Doble XP vigente tras activar el café",
            (efectos.xpBoostUntilEpochMs ?: 0L) > ahoraMs,
        )
        assertTrue(
            "Doble monedas vigente tras activar el propio",
            (efectos.coinsBoostUntilEpochMs ?: 0L) > ahoraMs,
        )
        assertTrue("Paraguas armado", efectos.umbrellaArmed)
        assertEquals("Día protegido de hoy", hoy, efectos.protectedEpochDay)
        assertEquals(
            "Descanso de acampada reservado para mañana",
            hoy + 1L,
            efectos.campingRestEpochDay,
        )
        assertTrue("Semilla plantada", efectos.seedPlantedEpochDay != null)
        pump()

        // Un aviso por efecto, todos apilados arriba en Inicio (de serie
        // y propios: el aviso es por EFECTO, no por objeto concreto).
        listOf(
            "Efecto · Doble XP",
            "Efecto · Doble monedas",
            "Efecto · Paraguas de racha",
            "Efecto · Día protegido",
            "Efecto · Descanso de acampada",
            "Efecto · Semilla plantada",
        ).forEach { titular ->
            esperar({ existeTexto(titular) }, "que aparezca el aviso «$titular»")
        }
        // Duraciones: cuenta atrás real de los boosts y del día protegido,
        // «mañana» para la acampada y progreso sin cuenta atrás para la
        // semilla y el paraguas (sin fecha de fin en el dominio).
        esperar(
            { existeTextoCoincide(Regex("Termina en .*min")) },
            "que un boost muestre su cuenta atrás («Termina en … min»)",
        )
        esperar(
            { existeTextoCoincide(Regex("Termina al final de hoy · quedan .*min")) },
            "que el día protegido muestre «Termina al final de hoy · quedan …»",
        )
        esperar(
            { existeTexto("Reservado para mañana") },
            "que la acampada se anuncie para mañana",
        )
        esperar(
            { existeTexto("Activo hasta el próximo día no perfecto") },
            "que el paraguas anuncie su vigencia sin fecha falsa",
        )
        esperar(
            { existeTexto("0/3 días perfectos") },
            "que la semilla muestre su progreso 0/3",
        )
        // Semántica accesible: nombre y tiempo restante/estado completos.
        esperar(
            { existeDescripcionPrefijo("Efecto Doble XP, termina en") },
            "que TalkBack anuncie «Efecto Doble XP, termina en …»",
        )
        esperar(
            { existeDescripcionPrefijo("Efecto Día protegido, termina al final de hoy, quedan") ||
                existeDescripcionPrefijo("Efecto Día protegido, termina al final de hoy, queda") },
            "que TalkBack anuncie el fin de hoy del día protegido",
        )
        esperar(
            { existeDescripcionPrefijo("Efecto Descanso de acampada, reservado para mañana") },
            "que TalkBack anuncie la acampada de mañana",
        )
        esperar(
            { existeDescripcionPrefijo("Efecto Semilla plantada, 0 de 3 días perfectos") },
            "que TalkBack anuncie el progreso de la semilla",
        )
        captura("inicio-efectos-activos")
        val textos = allNodes().flatMap { textosDe(it) }.distinct()
        assertTrue("La app debe seguir mostrando textos", textos.isNotEmpty())
    }

    /**
     * Desaparición al expirar y formatos, con el «ahora» de presentación
     * fijado a mano (10:00 del 2026-12-16): al pasar cada instante el
     * aviso correspondiente deja de construirse; el paraguas y la semilla
     * no caducan por tiempo (solo por consumo/cosecha del repositorio).
     */
    @Test
    fun calculoFiltraExpiradosYFormateaDuraciones() {
        val zone = ZoneId.systemDefault()
        val hoy = LocalDate.of(2026, 12, 16)
        val nowMs = hoy.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val minuto = 60_000L

        val avisos = buildActiveEffectNotices(
            PlayerEffects(
                xpBoostUntilEpochMs = nowMs + 204L * minuto,
                coinsBoostUntilEpochMs = nowMs + 65L * minuto,
                umbrellaArmed = true,
                campingRestEpochDay = hoy.plusDays(1).toEpochDay(),
                seedPlantedEpochDay = hoy.toEpochDay(),
                seedPerfectDays = 1,
                protectedEpochDay = hoy.toEpochDay(),
            ),
            nowMs,
        )
        assertEquals(
            "orden de apilado en Inicio",
            listOf(
                "Efecto · Doble XP",
                "Efecto · Doble monedas",
                "Efecto · Paraguas de racha",
                "Efecto · Día protegido",
                "Efecto · Descanso de acampada",
                "Efecto · Semilla plantada",
            ),
            avisos.map { it.primaryText },
        )
        assertEquals("Termina en 3 h 24 min", avisos[0].secondaryText)
        assertEquals(
            "Efecto Doble XP, termina en 3 horas 24 minutos",
            avisos[0].semanticsDescription,
        )
        assertEquals("Termina en 1 h 05 min", avisos[1].secondaryText)
        assertEquals(
            "Efecto Doble monedas, termina en 1 hora 5 minutos",
            avisos[1].semanticsDescription,
        )
        assertEquals(
            "Activo hasta el próximo día no perfecto",
            avisos[2].secondaryText,
        )
        assertEquals(
            "Termina al final de hoy · quedan 14 h 00 min",
            avisos[3].secondaryText,
        )
        assertEquals(
            "Efecto Día protegido, termina al final de hoy, quedan 14 horas",
            avisos[3].semanticsDescription,
        )
        assertEquals("Reservado para mañana", avisos[4].secondaryText)
        assertEquals("1/3 días perfectos", avisos[5].secondaryText)
        assertEquals(
            "Efecto Semilla plantada, 1 de 3 días perfectos",
            avisos[5].semanticsDescription,
        )

        // Menos de un minuto: el aviso sigue hasta el instante exacto.
        val casi = buildActiveEffectNotices(
            PlayerEffects(xpBoostUntilEpochMs = nowMs + 30_000L),
            nowMs,
        )
        assertEquals(1, casi.size)
        assertEquals("Termina en menos de 1 min", casi[0].secondaryText)
        assertEquals(
            "Efecto Doble XP, termina en menos de un minuto",
            casi[0].semanticsDescription,
        )

        // Al llegar el instante (o si ya pasó) el aviso desaparece; un día
        // protegido de otro día y una acampada pasada tampoco se anuncian.
        val expirados = buildActiveEffectNotices(
            PlayerEffects(
                xpBoostUntilEpochMs = nowMs,
                coinsBoostUntilEpochMs = nowMs - 1L,
                campingRestEpochDay = hoy.minusDays(1).toEpochDay(),
                protectedEpochDay = hoy.minusDays(1).toEpochDay(),
            ),
            nowMs,
        )
        assertTrue(
            "los efectos expirados no generan aviso: $expirados",
            expirados.isEmpty(),
        )

        // La acampada, llegada su mañana, pasa a «hasta fin de hoy».
        val campingHoy = buildActiveEffectNotices(
            PlayerEffects(campingRestEpochDay = hoy.toEpochDay()),
            nowMs,
        )
        assertEquals(1, campingHoy.size)
        assertEquals(
            "Termina al final de hoy · quedan 14 h 00 min",
            campingHoy[0].secondaryText,
        )

        // El paraguas no caduca con el paso de los días: solo se desarma
        // cuando el repositorio liquida un día no perfecto.
        val diezDiasDespues = buildActiveEffectNotices(
            PlayerEffects(umbrellaArmed = true),
            nowMs + 10L * 24L * 60L * minuto,
        )
        assertEquals(1, diezDiasDespues.size)
        assertEquals("Efecto · Paraguas de racha", diezDiasDespues[0].primaryText)
    }
}
