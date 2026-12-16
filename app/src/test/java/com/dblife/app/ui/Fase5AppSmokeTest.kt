package com.dblife.app.ui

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
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Prueba de humo de la Fase 5 sin emulador ni móvil físico (Robolectric,
 * mismo patrón directo por semántica que Fase 1/2/3/4):
 *
 * 1. Crea y completa una diaria «PRUEBA-5» (Inicio muestra «Monedas: 10»).
 * 2. Abre Calendario: cabecera del mes actual en español, el número de hoy
 *    y su descripción semántica «Hoy, día <hoy>, perfecto».
 * 3. Abre Estadísticas: «PRUEBA-5» con «Completadas: 1».
 * 4. Abre Mercado: sin objetos propios se ve el estado vacío guía a
 *    Configuración, sin «Ropa y estilo» ni objetos de serie.
 *
 * Guarda capturas fase5-*.png en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class Fase5AppSmokeTest {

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
        repeat(80) { pump(); if (condicion()) return; Thread.sleep(30) }
        assertTrue("Timeout esperando: $descripcion", condicion())
    }

    private fun existeTexto(texto: String): Boolean =
        allNodes().any { textosDe(it).contains(texto) }

    private fun hayMonedas(cantidad: Int): Boolean =
        allNodes().any { descDe(it).contains("Monedas: $cantidad") }

    /** Siembra un objeto propio vía repositorio (inicial: aplica al instante). */
    private fun sembrarObjetoPropio(): String {
        val repository =
            (composeRule.activity.applicationContext as LifeDigitalApp).container.repository
        val key = runBlocking {
            repository.createCustomShopItem(
                CustomShopItemDraft(
                    title = "PRUEBA oscuro",
                    description = "Objeto propio visible en oscuro.",
                    priceCoins = 25,
                    limitType = BlackLimitType.WEEKLY,
                    limitCount = 2,
                    rarity = ShopRarity.RARA,
                    iconKey = "gem",
                    effectType = ShopEffectType.DOUBLE_XP_TODAY,
                ),
            )
        }
        assertTrue("la clave propia debe empezar por custom_: $key", key.startsWith("custom_"))
        pump()
        return key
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

    /** Clic por `contentDescription` exacto (barra inferior solo iconos). */
    private fun clickPorDescripcion(descripcion: String): Boolean {
        pump()
        val nodo = allNodes().firstOrNull { descDe(it).contains(descripcion) } ?: return false
        return clickDesdeNodo(nodo)
    }

    /** Pulsa el primer nodo con [texto] que no esté deshabilitado. */
    private fun clickPrimerHabilitadoPorTexto(texto: String): Boolean {
        pump()
        for (nodoTexto in allNodes().filter { textosDe(it).contains(texto) }) {
            var actual: SemanticsNode? = nodoTexto
            var deshabilitado = false
            while (actual != null) {
                if (actual.config.contains(SemanticsProperties.Disabled)) {
                    deshabilitado = true
                    break
                }
                if (actual.config.contains(SemanticsActions.OnClick)) {
                    val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                    pump()
                    return handled
                }
                actual = actual.parent
            }
            if (!deshabilitado) return false
        }
        return false
    }

    /** Primer nodo «Comprar» tras el título dado en el orden del árbol. */
    private fun nodoComprarTrasTitulo(titulo: String): SemanticsNode? {
        pump()
        val nodes = allNodes()
        val indiceTitulo = nodes.indexOfFirst { textosDe(it).contains(titulo) }
        if (indiceTitulo < 0) return null
        return (indiceTitulo + 1 until nodes.size)
            .asSequence()
            .map { nodes[it] }
            .firstOrNull { textosDe(it).contains("Comprar") }
    }

    private fun estaDeshabilitado(nodo: SemanticsNode): Boolean {
        var actual: SemanticsNode? = nodo
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return true
            actual = actual.parent
        }
        return false
    }

    private fun escribirEnCampo(texto: String): Boolean {
        pump()
        val node = allNodes().firstOrNull {
            it.config.contains(SemanticsActions.SetText) &&
                !it.config.contains(SemanticsProperties.Disabled)
        } ?: return false
        val handled = node.config[SemanticsActions.SetText].action
            ?.invoke(androidx.compose.ui.text.AnnotatedString(texto)) ?: false
        pump()
        return handled
    }

    /** Desplaza la lista visible por semántica (Inicio/Mercado). */
    private fun desplazar(deltaYPx: Float) {
        pump()
        val node = allNodes().firstOrNull { it.config.contains(SemanticsActions.ScrollBy) }
        if (node == null) {
            println("Semántica: ningún nodo con ScrollBy")
            return
        }
        val handled = node.config[SemanticsActions.ScrollBy].action?.invoke(0f, deltaYPx) ?: false
        println("Semántica: ScrollBy($deltaYPx) manejado=$handled")
        repeat(50) { pump() }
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

    // ---------- Flujo Fase 5 ----------

    @Test
    fun diariaCalendarioEstadisticasYRopaYEstilo() {
        pump()

        // 1) Crear y completar una diaria «PRUEBA-5» → 10 monedas.
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir PRUEBA-5", escribirEnCampo("PRUEBA-5"))
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        // La lista de Inicio es LazyColumn: la tarjeta nueva puede quedar
        // fuera del viewport sin componerse; se desplaza hasta el final.
        desplazar(2400f)
        esperar({ existeTexto("PRUEBA-5") }, "que la misión PRUEBA-5 aparezca en Inicio")
        assertTrue(
            "click en Completar (PRUEBA-5)",
            clickPrimerHabilitadoPorTexto("Completar"),
        )
        esperar({ hayMonedas(10) }, "que el contador pase a 10 monedas")

        // 2) Calendario: título del mes actual en español y número de hoy.
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Calendario", clickPorTexto("Calendario"))
        val mesEsperado = YearMonth.from(LocalDate.now())
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "ES")))
        esperar({ existeTexto(mesEsperado) }, "que la cabecera sea «$mesEsperado»")
        val diaHoy = LocalDate.now().dayOfMonth.toString()
        esperar({ existeTexto(diaHoy) }, "que exista el número del día de hoy ($diaHoy)")
        val descripcionHoy = "Hoy, día ${LocalDate.now().dayOfMonth}, perfecto"
        esperar(
            { allNodes().any { descDe(it).contains(descripcionHoy) } },
            "que hoy tenga la descripción «$descripcionHoy»",
        )
        captura("fase5-0-calendario")

        assertTrue("click en Volver (Calendario)", clickPorTexto("Volver"))
        assertTrue("click en Inicio (barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("Tus misiones") }, "que se vuelva a Inicio desde Calendario")

        // 3) Estadísticas: la misión con «Completadas: 1».
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Estadísticas", clickPorTexto("Estadísticas"))
        esperar({ existeTexto("PRUEBA-5") }, "que Estadísticas liste PRUEBA-5")
        esperar({ existeTexto("Completadas: 1") }, "que PRUEBA-5 tenga «Completadas: 1»")
        captura("fase5-1-estadisticas")

        assertTrue("click en Volver (Estadísticas)", clickPorTexto("Volver"))
        assertTrue("click en Inicio (barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("Tus misiones") }, "que se vuelva a Inicio desde Estadísticas")

        // 4) Mercado: la tienda SOLO lista objetos propios; sin ninguno,
        // estado vacío guía a Configuración y ni «Ropa y estilo» ni
        // objetos de serie («Mochila», «Dado del destino») aparecen.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar({ existeTexto("Tienda del pueblo") }, "que se abra el Mercado")
        esperar(
            {
                existeTexto(
                    "Todavía no tienes objetos en la tienda. " +
                        "Crea los tuyos en Configuración → Objetos de la tienda.",
                )
            },
            "que sin objetos propios la tienda guíe a Configuración",
        )
        esperar({ hayMonedas(10) }, "que el HUD del Mercado pinte Monedas: 10")
        assertTrue(
            "«Ropa y estilo» NO aparece en el Mercado",
            allNodes().none { textosDe(it).contains("Ropa y estilo") },
        )
        assertTrue(
            "«Mochila» NO aparece en el Mercado",
            allNodes().none { textosDe(it).contains("Mochila") },
        )
        assertTrue(
            "«Dado del destino» (serie) NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Dado del destino") },
        )
        captura("fase5-2-mercado-vacio")

        // 5) Perfil desde la barra solo iconos, por `contentDescription`:
        // título «Perfil» y sección «Equipado» visibles.
        assertTrue("click en Perfil", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Perfil") }, "que se abra Perfil con su título")
        esperar({ existeTexto("Equipado") }, "que Perfil muestre la sección «Equipado»")
        captura("fase5-3-perfil")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }

    /**
     * Captura oscura (rediseño Task 2): con el tema del sistema en noche,
     * Inicio debe verse legible sin solapes (fila 2 del HUD con Nivel+XP y
     * la racha en la píldora de monedas)
     * y el Calendario debe mostrar la cabecera del mes; el día perfecto se
     * distingue también por la marca ✓, no solo por el color. Solo captura:
     * la navegación y los textos son los mismos que en el test diurno.
     */
    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-night-xhdpi")
    fun capturasOscurasInicioYCalendario() {
        pump()
        esperar({ existeTexto("Tus misiones") }, "que se abra Inicio en oscuro")
        captura("fase5-oscuro-0-inicio")

        assertTrue("click en Perfil (oscuro, barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil en oscuro")
        assertTrue("click en Calendario (oscuro)", clickPorTexto("Calendario"))
        val mesEsperado = YearMonth.from(LocalDate.now())
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "ES")))
        esperar({ existeTexto(mesEsperado) }, "que la cabecera del mes se vea en oscuro («$mesEsperado»)")
        esperar({ existeTexto("Perfecto") }, "que la leyenda de perfecto se vea en oscuro")
        captura("fase5-oscuro-1-calendario")

        assertTrue("click en Volver (Calendario oscuro)", clickPorTexto("Volver"))
        assertTrue("click en Inicio (oscuro, barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("Tus misiones") }, "que se vuelva a Inicio en oscuro")
        assertTrue("click en Perfil (oscuro)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Perfil") }, "que se abra Perfil en oscuro")
        esperar({ existeTexto("Equipado") }, "que Perfil muestre «Equipado» en oscuro")
        captura("fase5-oscuro-2-perfil")

        // Tienda en oscuro: solo el objeto propio sembrado (sin serie);
        // su fila se ve y su detalle abre al tocarla.
        sembrarObjetoPropio()
        assertTrue("click en Mercado (oscuro)", clickPorDescripcion("Mercado"))
        esperar({ existeTexto("Tienda del pueblo") }, "que se abra el Mercado en oscuro")
        esperar(
            { existeTexto("PRUEBA oscuro") },
            "que la fila del objeto propio se vea en oscuro",
        )
        assertTrue(
            "«Escudo» (serie) NO aparece en oscuro",
            allNodes().none { textosDe(it).contains("Escudo") },
        )
        captura("fase5-oscuro-3-mercado")
        assertTrue(
            "click en la fila del objeto propio (oscuro)",
            clickPorDescripcion("PRUEBA oscuro, Rara, 25 monedas"),
        )
        esperar(
            { existeTexto("Objeto propio visible en oscuro.") },
            "que el detalle del objeto propio se abra en oscuro",
        )
        captura("fase5-oscuro-4-detalle-propio")
    }
}
