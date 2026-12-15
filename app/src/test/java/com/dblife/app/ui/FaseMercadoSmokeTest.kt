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
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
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

/**
 * Prueba de humo del Mercado rediseñado (tienda) sin emulador ni móvil
 * físico (Robolectric, mismo patrón directo por semántica que Fase 1/2):
 * crea y completa 3 misiones diarias hasta reunir 30 monedas, abre el
 * Mercado, comprueba las 9 filas por rareza con su precio, toca la fila
 * del Café del granjero (25) para abrir su detalle (con el límite
 * semanal), lo compra desde dentro, lo activa desde el inventario y
 * verifica la tira de efectos («Café activo»). Capturas mercado-*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class FaseMercadoSmokeTest {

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

    private fun hayMonedas(cantidad: Int): Boolean =
        allNodes().any { descDe(it).contains("Monedas: $cantidad") }

    private fun clickPorTexto(texto: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { textosDe(it).contains(texto) }
            ?: return false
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

    /** Clic por `contentDescription` exacto (barra inferior solo iconos). */
    private fun clickPorDescripcion(descripcion: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { descDe(it).contains(descripcion) }
            ?: return false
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

    private fun clickNodo(nodo: SemanticsNode): Boolean {
        var actual: SemanticsNode? = nodo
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

    /** Desplaza la columna visible por semántica (como en Fase 3). */
    private fun desplazar(deltaYPx: Float) {
        pump()
        val node = allNodes().firstOrNull {
            it.config.contains(SemanticsActions.ScrollBy)
        }
        if (node == null) {
            println("Semántica: ningún nodo con ScrollBy")
            return
        }
        val handled = node.config[SemanticsActions.ScrollBy].action
            ?.invoke(0f, deltaYPx) ?: false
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

    // ---------- Flujo Mercado ----------

    private fun crearYCompletarDiaria(nombre: String, monedasEsperadas: Int) {
        assertTrue("click en Nueva misión para $nombre", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir $nombre", escribirEnCampo(nombre))
        assertTrue("click en Guardar ($nombre)", clickPorTexto("Guardar"))
        // La lista de Inicio es LazyColumn: la tarjeta nueva puede quedar
        // fuera del viewport sin componerse; se desplaza hasta el final.
        desplazar(2400f)
        esperar({ existeTexto(nombre) }, "que la misión $nombre aparezca en Inicio")
        assertTrue(
            "click en Completar ($nombre)",
            clickPrimerHabilitadoPorTexto("Completar"),
        )
        esperar(
            { hayMonedas(monedasEsperadas) },
            "que el contador pase a $monedasEsperadas monedas",
        )
    }

    /**
     * La fila del título muestra [precio] y el chip de [rareza] en su
     * semántica fusionada «<título>, <rareza>, <precio> monedas» (el
     * límite semanal se comprueba en el detalle, al tocar la fila).
     */
    private fun verificarTarjeta(titulo: String, precio: String, rareza: String) {
        pump()
        assertTrue("debe existir la fila «$titulo»", existeTexto(titulo))
        assertTrue(
            "«$titulo» debe ser la fila «$titulo, $rareza, $precio»",
            allNodes().any { nodo ->
                descDe(nodo).any { it.contains("$titulo, $rareza, $precio") }
            },
        )
    }

    @Test
    fun comprarCafeYActivarloMuestraEfecto() {
        pump()

        // 3 diarias completadas (+10 cada una) = 30 monedas para el café (25).
        crearYCompletarDiaria("PRUEBA-uno", 10)
        crearYCompletarDiaria("PRUEBA-dos", 20)
        crearYCompletarDiaria("PRUEBA-tres", 30)

        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar({ existeTexto("Tienda del pueblo") }, "que se abra la nueva tienda")
        esperar({ existeTexto("Escudo") }, "que la fila del Escudo aparezca en la lista")

        // Los 9 objetos con su rareza y su precio según el catálogo.
        verificarTarjeta("Dado del destino", "15 monedas", "Básico")
        verificarTarjeta("Reloj de arena", "20 monedas", "Básico")
        verificarTarjeta("Café del granjero", "25 monedas", "Común")
        verificarTarjeta("Botas ligeras", "25 monedas", "Común")
        verificarTarjeta("Semilla misteriosa", "35 monedas", "Rara")
        verificarTarjeta("Escudo", "40 monedas", "Rara")
        verificarTarjeta("Paraguas de racha", "50 monedas", "Épica")
        verificarTarjeta("Frasco de vida", "60 monedas", "Épica")
        verificarTarjeta("Día de acampada", "80 monedas", "Legendaria")

        desplazar(1150f)
        captura("mercado-0-tienda")

        // Tocar la fila abre el detalle (misma carta grande): descripción,
        // límite semanal y el «Comprar» dentro, habilitado con 30 monedas.
        assertTrue(
            "click en la fila del café",
            clickPorDescripcion("Café del granjero, Común, 25 monedas"),
        )
        esperar(
            { existeTexto("Doble de experiencia hasta el fin del día de activación.") },
            "que se abra el detalle del café con su descripción",
        )
        esperar(
            { existeTexto("2/semana") },
            "que el detalle del café muestre su límite semanal",
        )
        captura("mercado-0b-detalle-cafe")
        val botonCafe = nodoComprarTrasTitulo("Café del granjero")
        assertTrue("debe localizarse el «Comprar» del detalle del café", botonCafe != null)
        assertTrue(
            "el «Comprar» del detalle del café NO debe estar deshabilitado",
            !estaDeshabilitado(botonCafe!!),
        )

        assertTrue("click en Comprar del café", clickNodo(botonCafe))
        esperar({ existeTexto("Monedas: 5") }, "que el contador baje a 5 monedas")
        esperar(
            { existeTexto("Compra realizada: Café del granjero.") },
            "que se confirme la compra del café",
        )
        // M5: al comprar desde el detalle, el detalle se cierra (su
        // descripción, solo presente ahí dentro, abandona el árbol).
        esperar(
            { !existeTexto("Doble de experiencia hasta el fin del día de activación.") },
            "que el detalle del café se cierre tras la compra",
        )
        // El inventario vive en su pestaña: se navega por contenido
        // «Inventario» y la loseta muestra el objeto con su insignia ×1.
        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar(
            { existeTexto("Café del granjero") },
            "que el café aparezca en el inventario",
        )
        esperar(
            { existeTexto("×1") },
            "que la loseta del café muestre la cantidad ×1",
        )
        captura("inventario-1-rejilla")

        // Al tocar la loseta se abre el detalle, que muestra «Tienes 1».
        assertTrue(
            "click en la loseta del café",
            clickPorDescripcion("Café del granjero, Común, ×1"),
        )
        esperar(
            { existeTexto("Tienes 1") },
            "que el detalle del café muestre «Tienes 1»",
        )
        captura("inventario-2-detalle-cafe")

        assertTrue(
            "click en «Activar hoy» del café",
            clickPrimerHabilitadoPorTexto("Activar hoy"),
        )
        // Al agotar el stock el detalle se cierra (vuelve la rejilla).
        esperar(
            { !existeTexto("Tienes 1") },
            "que el detalle se cierre al agotar el stock",
        )

        // La tira de efectos sigue viviendo en el Mercado.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Café activo: XP doble hoy") },
            "que la tira de efectos muestre el café activo",
        )

        desplazar(-20000f)
        captura("mercado-2-efecto")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
