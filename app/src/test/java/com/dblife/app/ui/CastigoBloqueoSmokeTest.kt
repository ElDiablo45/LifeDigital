package com.dblife.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dblife.app.core.FakeClock
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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
 * Humo del bloqueo por castigo pendiente (Robolectric, patrón de la casa):
 * bypass de onboarding y siembra HONESTA de un castigo pendiente vía
 * repositorio —BD en memoria con [FakeClock]: se crea un reto y una diaria
 * el lunes 2026-12-07, se avanza el reloj al martes y la liquidación genera
 * el castigo PENDING—. El shell recibe ese repositorio por
 * `repositoryOverride` (el contenedor real usa el reloj del sistema y con él
 * no hay forma de liquidar un periodo ya cerrado).
 *
 * Afirma: (1) la barra lleva candado en Mercado/Contrabando/Perfil y no en
 * Inicio/Inventario; (2) el orden visual de etiquetas es Contrabando ·
 * Mercado · Inicio · Inventario · Perfil; (3) tocar Mercado muestra la
 * pantalla «Castigo pendiente» y no la tienda real; (4) Inventario abre su
 * pantalla real bloqueado, pero la acción «Usar» del objeto «completar hoy»
 * va deshabilitada (progresar sigue bloqueado desde Inventario; el
 * desbloqueo se prueba completando el castigo en Inicio); (5) en Inicio «Completar» y «+ Nueva misión» están
 * deshabilitados y «Cumplido» (castigo) habilitado; (6) al completar el
 * castigo, Mercado vuelve a abrir la tienda (desbloqueo reactivo).
 * Capturas: castigo-bloqueado-inicio, castigo-bloqueado-mercado y
 * castigo-desbloqueado-mercado a 411 dp.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class CastigoBloqueoSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var repository: RoomGameRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // Lunes 2026-12-07: reto + diaria sin completar.
        clock = FakeClock(LocalDate.of(2026, 12, 7))
        irA(LocalDate.of(2026, 12, 7))
        repository = RoomGameRepository(database, clock)
        runBlocking {
            val retoId = repository.addPunishment("PRUEBA caminar 1 km")
            val creada = repository.createMission(
                name = "PRUEBA beber",
                iconKey = "water",
                frequency = MissionFrequency.DAILY,
                targetQty = 1,
                punishmentId = retoId,
            )
            assertTrue(
                "la diaria debía crearse de inmediato",
                creada.missionId != null,
            )
            // Monedas del lunes (diaria que SÍ se completa) + objeto propio
            // «completar hoy» comprado: su acción debe quedar deshabilitada
            // mientras dure el castigo (progresar está bloqueado).
            val diariaMonedas = repository.createMission(
                name = "PRUEBA monedas",
                iconKey = "moon",
                frequency = MissionFrequency.DAILY,
                targetQty = 1,
            )
            repository.addProgress(
                diariaMonedas.missionId ?: error("la diaria de monedas debía crearse"),
                1,
            )
            val claveCompletarHoy = repository.createCustomShopItem(
                CustomShopItemDraft(
                    title = "PRUEBA completar hoy",
                    description = "Objeto propio para el bloqueo por castigo.",
                    priceCoins = 1,
                    limitType = BlackLimitType.WEEKLY,
                    limitCount = 2,
                    rarity = ShopRarity.COMUN,
                    iconKey = "gem",
                    effectType = ShopEffectType.COMPLETE_TODAY_NO_REWARD,
                ),
            )
            assertTrue("compra del objeto completar hoy", repository.buyItem(claveCompletarHoy))
            // Martes: la liquidación del lunes fallido genera el castigo.
            irA(LocalDate.of(2026, 12, 8))
            repository.settleElapsedPeriods()
            val pendientes = repository.punishments.first()
            assertEquals("un castigo pendiente sembrado", 1, pendientes.size)
            assertEquals(PunishmentStatus.PENDING, pendientes.single().status)
        }
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                    // Humo heredado: ejercita las pantallas en modo inicial
                    // libre sin pasar por la puerta de onboarding (ver
                    // LocalOnboardingBypass en LifeDigitalShell).
                    LocalOnboardingBypass provides true,
                ) {
                    LifeDigitalShell(repositoryOverride = repository)
                }
            }
        }
        pump()
        pump()
    }

    @After
    fun tearDown() {
        // Cierre ordenado: primero se termina la Activity (su ventana sale
        // del registro global que recorren los helpers de semántica de los
        // demás humos) y se bombea el looper para que Compose descomponga y
        // cancele colectores; solo entonces se cierra la BD. Sin esto, en la
        // suite completa las clases siguientes encontraban nodos de este
        // árbol (Inicio bloqueado) antes que los suyos y fallaban en cascada.
        try {
            try {
                composeRule.activity.finish()
            } catch (e: Throwable) {
                println("Teardown: finish no disponible (${e.javaClass.simpleName}: ${e.message})")
            }
            repeat(10) { pump() }
        } finally {
            database.close()
        }
    }

    /** Mueve el reloj falso al día indicado (fecha e instante en coherencia). */
    private fun irA(fecha: LocalDate) {
        clock.date = fecha
        clock.instant = fecha.atStartOfDay(ZoneId.systemDefault()).toInstant()
    }

    // ---------- Acceso directo a la semántica (sin esperar a idle) ----------
    // Copia del patrón de Fase3AppSmokeTest/EfectosInicioSmokeTest.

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

    private fun estaDeshabilitado(texto: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { textosDe(it).contains(texto) }
            ?: return false
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return true
            actual = actual.parent
        }
        return false
    }

    private fun clickDesdeNodo(inicio: SemanticsNode?): Boolean {
        var actual = inicio
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return false
            if (actual.config.contains(SemanticsActions.OnClick)) {
                val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                pump()
                return handled
            }
            actual = actual.parent
        }
        return false
    }

    private fun clickPorTexto(texto: String): Boolean {
        pump()
        val nodo = allNodes().firstOrNull { textosDe(it).contains(texto) } ?: return false
        return clickDesdeNodo(nodo)
    }

    /** Clic por `contentDescription` exacto (barra inferior). */
    private fun clickPorDescripcion(descripcion: String): Boolean {
        pump()
        val nodo = allNodes().firstOrNull { descDe(it).contains(descripcion) } ?: return false
        return clickDesdeNodo(nodo)
    }

    /**
     * Centro horizontal (px) de la etiqueta visible de cada destino de la
     * barra, por etiqueta. La primera aparición en el árbol basta: en Inicio
     * las cinco etiquetas solo existen como texto en la barra.
     */
    private fun centrosEtiquetaBarra(): Map<String, Float> {
        pump()
        val out = linkedMapOf<String, Float>()
        for (nodo in allNodes()) {
            for (texto in textosDe(nodo)) {
                if (texto in ETQUETAS_BARRA && texto !in out) {
                    out[texto] = nodo.boundsInRoot.center.x
                }
            }
        }
        return out
    }

    /** Centros horizontales de los candados de la barra (desc «Bloqueado»). */
    private fun centrosCandadosBarra(): List<Float> {
        pump()
        return allNodes()
            .filter { descDe(it).contains("Bloqueado") }
            .map { it.boundsInRoot.center.x }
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

    // ---------- Flujo del bloqueo ----------

    @Test
    fun castigoPendienteBloqueaYCumplirloDesbloquea() {
        pump()
        esperar({ existeTexto("Tus misiones") }, "que Inicio pinte su cabecera")
        esperar(
            { existeTexto("PRUEBA caminar 1 km") },
            "que la tarjeta del castigo pendiente se pinte en Inicio",
        )
        esperar(
            { existeTexto("Bloqueado por el castigo pendiente") },
            "que la tarjeta de misión muestre la marca de bloqueo",
        )
        // (5) Misión bloqueada; castigo y alta de misión, según la salida.
        assertTrue("«Completar» debe estar deshabilitado", estaDeshabilitado("Completar"))
        assertTrue(
            "«+ Nueva misión» debe estar deshabilitado",
            estaDeshabilitado("+ Nueva misión"),
        )
        assertTrue(
            "«Cumplido» (castigo) debe seguir habilitado",
            !estaDeshabilitado("Cumplido"),
        )

        // (2) Orden visual de la barra por posición horizontal de etiquetas.
        val centros = centrosEtiquetaBarra()
        assertEquals(
            "las cinco etiquetas de la barra deben estar",
            ETQUETAS_BARRA.toSet(),
            centros.keys,
        )
        val ordenVisual = centros.entries.sortedBy { it.value }.map { it.key }
        assertEquals(
            "orden visual Contrabando·Mercado·Inicio·Inventario·Perfil",
            ETQUETAS_BARRA,
            ordenVisual,
        )
        // (1) Candados: cada uno cae en la columna de su etiqueta más cercana.
        val candados = centrosCandadosBarra()
        assertEquals("tres candados en la barra", 3, candados.size)
        val etiquetasConCandado = candados.map { centro ->
            centros.entries.minByOrNull { kotlin.math.abs(it.value - centro) }!!.key
        }.toSet()
        assertEquals(
            "candado en Contrabando, Mercado y Perfil; nunca en Inicio/Inventario",
            setOf("Contrabando", "Mercado", "Perfil"),
            etiquetasConCandado,
        )
        captura("castigo-bloqueado-inicio")

        // (3) Tocar Mercado muestra la pantalla de bloqueo, no la tienda.
        assertTrue("click en Mercado (barra)", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Castigo pendiente") && !existeTexto("Tienda del pueblo") },
            "que Mercado enseñe la pantalla de bloqueo y no la tienda",
        )
        captura("castigo-bloqueado-mercado")

        // «Ver castigo» lleva a Inicio.
        assertTrue("click en Ver castigo", clickPorTexto("Ver castigo"))
        esperar({ existeTexto("Tus misiones") }, "que «Ver castigo» vuelva a Inicio")

        // (4) Inventario abre su pantalla real estando bloqueado, pero el
        // objeto «completar hoy» no puede usarse (progresar bloqueado).
        assertTrue("click en Inventario (barra)", clickPorDescripcion("Inventario"))
        esperar(
            {
                allNodes().any {
                    descDe(it).contains("PRUEBA completar hoy, Común, ×1")
                } && !existeTexto("Castigo pendiente")
            },
            "que Inventario muestre su pantalla real con la loseta sembrada",
        )
        assertTrue(
            "click en la loseta completar hoy",
            clickPorDescripcion("PRUEBA completar hoy, Común, ×1"),
        )
        esperar(
            { existeTexto("Tienes 1") },
            "que el detalle del objeto completar hoy se abra bloqueado",
        )
        assertTrue(
            "«Usar» (completar hoy) debe estar deshabilitado con castigo pendiente",
            estaDeshabilitado("Usar"),
        )
        captura("castigo-inventario-abierto")
        assertTrue("click en Cerrar (detalle)", clickPorDescripcion("Cerrar"))

        // (6) Completar el castigo desbloquea todo reactivamente.
        assertTrue("click en Inicio (barra)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("Tus misiones") }, "que se vuelva a Inicio")
        esperar(
            { existeTexto("Cumplido") },
            "que la tarjeta del castigo vuelva a componerse en Inicio",
        )
        assertTrue("click en Cumplido", clickPorTexto("Cumplido"))
        esperar(
            { !existeTexto("Bloqueado por el castigo pendiente") },
            "que la marca de bloqueo desaparezca al cumplir el castigo",
        )
        esperar(
            { centrosCandadosBarra().isEmpty() },
            "que los candados de la barra desaparezcan",
        )
        esperar(
            { !estaDeshabilitado("Completar") },
            "que «Completar» vuelva a habilitarse",
        )
        assertTrue("click en Mercado (barra) desbloqueado", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Tienda del pueblo") && !existeTexto("Castigo pendiente") },
            "que Mercado vuelva a abrir la tienda real",
        )
        captura("castigo-desbloqueado-mercado")

        // Tras cumplir, el «Usar» de completar hoy vuelve a habilitarse.
        assertTrue("click en Inventario (barra) desbloqueado", clickPorDescripcion("Inventario"))
        esperar(
            {
                allNodes().any {
                    descDe(it).contains("PRUEBA completar hoy, Común, ×1")
                }
            },
            "que la loseta completar hoy vuelva a componerse desbloqueado",
        )
        assertTrue(
            "click en la loseta completar hoy desbloqueado",
            clickPorDescripcion("PRUEBA completar hoy, Común, ×1"),
        )
        esperar(
            { existeTexto("Tienes 1") },
            "que el detalle del objeto completar hoy se abra desbloqueado",
        )
        assertTrue(
            "«Usar» (completar hoy) debe rehabilitarse al cumplir el castigo",
            !estaDeshabilitado("Usar"),
        )

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        assertTrue("La app debe seguir mostrando textos", fallo.isNotEmpty())
    }

    private companion object {
        val ETQUETAS_BARRA: List<String> = listOf(
            "Contrabando",
            "Mercado",
            "Inicio",
            "Inventario",
            "Perfil",
        )
    }
}
