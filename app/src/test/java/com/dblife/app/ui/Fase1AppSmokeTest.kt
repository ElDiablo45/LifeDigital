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
 * Prueba de humo de la Fase 1 sin emulador ni móvil físico (Robolectric):
 * abre la shell real, crea una misión diaria, la completa y captura pantallas
 * PNG en build/test-screenshots/ para inspección visual.
 *
 * Nota: no se usan las APIs de sincronización de compose-ui-test porque la
 * ventana del diálogo + el looper pausado de Robolectric no llegan a «idle»
 * en este entorno. En su lugar se recorre el árbol de semántica directamente
 * y se invocan las acciones de semántica (OnClick/SetText) equivalentes a las
 * que ejecutaría performClick: no pasan por hit-test táctil, foco ni IME.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class Fase1AppSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // La misma shell que pone MainActivity, pero sin respiración infinita.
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
        // AndroidComposeView es internal: se localiza por nombre de clase.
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
        // Ventanas extra (p. ej. el diálogo) encima, si las hay.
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

    // ---------- Flujo Fase 1 ----------

    @Test
    fun crearMisionDiariaYCompletarlaPagaDiezUnaSolaVez() {
        pump()
        captura("0-inicio")
        assertTrue("Debe verse el botón de nueva misión", existeTexto("+ Nueva misión"))

        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        captura("0b-dialogo")
        assertTrue("Guardar debe nacer deshabilitado sin nombre", estaDeshabilitado("Guardar"))

        assertTrue("escribir el nombre", escribirEnCampo("PRUEBA beber agua"))
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA beber agua") }, "que la misión creada aparezca en Inicio")
        captura("1-mision-creada")

        assertTrue("click en Completar", clickPorTexto("Completar"))
        esperar(
            { allNodes().any { descDe(it).contains("Monedas: 10") } },
            "que el contador pase a 10 monedas",
        )
        assertTrue("la misión debe verse Hecha", existeTexto("Hecha"))
        captura("2-completada")

        // Una sola vez de verdad: la fila completada ya no muestra botones
        // de acción, así que no hay segundo intento posible (el contador
        // sigue en 10, no en 20).
        assertTrue(
            "al completar no se muestra «Completar» en la fila",
            !existeTexto("Completar"),
        )
        assertTrue(
            "al completar tampoco se muestra «+1» en la fila",
            !existeTexto("+1"),
        )
        assertTrue("el segundo intento no debe aceptarse", !clickPorTexto("Completar"))
        pump()
        assertTrue(
            "el contador debe seguir en 10 monedas",
            allNodes().any { descDe(it).contains("Monedas: 10") },
        )
        assertTrue(
            "no debe haber pagado dos veces",
            allNodes().none { descDe(it).contains("Monedas: 20") },
        )

        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Tienda del pueblo") },
            "que Mercado abra la Tienda del pueblo",
        )
        esperar(
            {
                existeTexto(
                    "Todavía no tienes objetos en la tienda. " +
                        "Crea los tuyos en Configuración → Objetos de la tienda.",
                )
            },
            "que sin objetos propios la tienda guíe a Configuración",
        )
        esperar(
            { allNodes().any { descDe(it).contains("Monedas: 10") } },
            "que el HUD del Mercado pinte Monedas: 10",
        )
        assertTrue(
            "ningún objeto de serie (Escudo) aparece en la tienda",
            !existeTexto("Escudo"),
        )
        captura("3-mercado")

        // Diagnóstico si algo cambia: vuelca los textos visibles.
        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
