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
import com.dblife.app.system.update.UpdateChecker
import com.dblife.app.system.update.UpdateFetcher
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/**
 * Humo del asistente de configuración inicial (BD fresca, sin bypass):
 * Bienvenida → sin nombre no avanza → nombre «Alex» → notificaciones sin
 * activar → una plantilla de misión, una sugerencia de castigo y una de
 * capricho → Resumen con los conteos reales y «Tu día de edición» en
 * viernes (la explicación pasa a viernes→sábado) → «Empezar» → Inicio con
 * «Hola, Alex», `setupCompleted == true` y `editWeekday == 5` en el
 * repositorio. Guarda
 * capturas onboarding-*.png en build/test-screenshots/ para inspección.
 *
 * Mismo patrón de acceso directo a la semántica que los humos de fases
 * (Fase1AppSmokeTest): las APIs de sincronización de compose-ui-test no
 * llegan a «idle» con el looper pausado de Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class OnboardingSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // La misma shell que pone MainActivity, SIN bypass de onboarding
        // (BD fresca ⇒ setupCompleted == false ⇒ puerta del asistente) y
        // sin respiración infinita.
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                ) {
                    // Fetcher nulo inyectado: al terminar el asistente el
                    // shell chequea actualizaciones y este humo no debe
                    // tocar la red real (sin cambios de comportamiento).
                    LifeDigitalShell(
                        updateChecker = UpdateChecker(UpdateFetcher { null }),
                    )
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

    /**
     * Estado `selected` de la fila que contiene [texto]: primer ancestro
     * (empezando en el propio nodo de texto) que declara la propiedad.
     * Sin ningún ancestro con estado, la fila no está marcada.
     */
    private fun filaMarcada(texto: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { textosDe(it).contains(texto) }
            ?: return false
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Selected)) {
                return actual.config[SemanticsProperties.Selected]
            }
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

    // ---------- Flujo completo del asistente ----------

    @Test
    fun flujoCompletoLlegaAInicioConSaludo() {
        // 1) Bienvenida (paso sin numerar).
        esperar({ existeTexto("Bienvenido a dbLife") }, "que se vea la bienvenida")
        assertTrue("la bienvenida muestra «Empezar»", existeTexto("Empezar"))
        captura("onboarding-1-bienvenida")

        // 2) Nombre: sin texto no avanza (Continuar deshabilitado).
        assertTrue("click en Empezar", clickPorTexto("Empezar"))
        esperar({ existeTexto("Tu nombre") }, "que se vea el campo del nombre")
        assertTrue(
            "«Continuar» debe nacer deshabilitado sin nombre",
            estaDeshabilitado("Continuar"),
        )
        assertTrue(
            "sin nombre el clic en Continuar no se acepta",
            !clickPorTexto("Continuar"),
        )
        assertTrue(
            "sin nombre no se sale del paso del nombre",
            !existeTexto("Activar notificaciones"),
        )
        captura("onboarding-2-nombre")

        assertTrue("escribir el nombre", escribirEnCampo("Alex"))
        assertTrue("click en Continuar tras escribir el nombre", clickPorTexto("Continuar"))
        esperar({ existeTexto("Activar notificaciones") }, "que se vea el paso de notificaciones")

        // 3) Notificaciones: se pasa sin activar (toggle apagado por
        // defecto ⇒ no se crea recordatorio y el estado queda «omitidas»).
        captura("onboarding-3-notificaciones")
        assertTrue("click en Continuar sin activar notificaciones", clickPorTexto("Continuar"))
        esperar({ existeTexto("0 misiones") }, "que se vea el paso de misiones sin ninguna")

        // 4) Misiones: una plantilla marcable crea la misión al momento.
        captura("onboarding-4-misiones")
        assertTrue(
            "«Continuar» debe estar deshabilitado sin misiones",
            estaDeshabilitado("Continuar"),
        )
        assertTrue(
            "la plantilla Leer nace desmarcada en la semántica (selected=false)",
            !filaMarcada("Leer 20 minutos"),
        )
        assertTrue("click en la plantilla Leer", clickPorTexto("Leer 20 minutos"))
        esperar({ existeTexto("1 misión") }, "que la plantilla cree su misión (contador a 1)")
        assertTrue(
            "la plantilla Leer marcada reporta selected=true a accesibilidad",
            filaMarcada("Leer 20 minutos"),
        )

        // 5) Castigos: una sugerencia marcable.
        assertTrue("click en Continuar tras crear la misión", clickPorTexto("Continuar"))
        esperar({ existeTexto("0 castigos") }, "que se vea el paso de castigos sin ninguno")
        captura("onboarding-5-castigos")
        assertTrue("click en la sugerencia de castigo", clickPorTexto("Sin videojuegos hoy"))
        esperar({ existeTexto("1 castigo") }, "que la sugerencia cree su castigo (contador a 1)")

        // 6) Caprichos: una sugerencia marcable (precio 50, semanal).
        assertTrue("click en Continuar tras crear el castigo", clickPorTexto("Continuar"))
        esperar({ existeTexto("0 caprichos") }, "que se vea el paso de caprichos sin ninguno")
        captura("onboarding-6-caprichos")
        assertTrue("click en la sugerencia de capricho", clickPorTexto("Ver una serie"))
        esperar({ existeTexto("1 capricho") }, "que la sugerencia cree su capricho (contador a 1)")

        // 7) Resumen con los conteos reales y el estado de notificaciones.
        assertTrue("click en Continuar tras crear el capricho", clickPorTexto("Continuar"))
        esperar({ existeTexto("Resumen") }, "que se vea el resumen")
        assertTrue("el resumen muestra el nombre", existeTexto("Nombre: Alex"))
        assertTrue("el resumen cuenta las misiones", existeTexto("Misiones: 1"))
        assertTrue("el resumen cuenta los castigos", existeTexto("Castigos: 1"))
        assertTrue("el resumen cuenta los caprichos", existeTexto("Caprichos: 1"))
        assertTrue(
            "el resumen declara las notificaciones omitidas",
            existeTexto("Notificaciones: omitidas"),
        )
        // Día de edición (BD v11): por defecto lunes (el repo emite 1 en
        // primer arranque) y la explicación ya nombra lunes→martes.
        esperar(
            {
                existeTexto(
                    "Desde ahora solo podrás editar en lunes; " +
                        "los cambios se aplicarán el martes a las 00:00. " +
                        "Podrás cambiar este día cuando quieras en Configuración.",
                )
            },
            "que la explicación del día de edición nombre lunes/martes por defecto",
        )
        captura("onboarding-7-resumen")
        // Al elegir viernes la explicación pasa a viernes→sábado.
        assertTrue("click en el chip Viernes del resumen", clickPorTexto("Viernes"))
        esperar(
            {
                existeTexto(
                    "Desde ahora solo podrás editar en viernes; " +
                        "los cambios se aplicarán el sábado a las 00:00. " +
                        "Podrás cambiar este día cuando quieras en Configuración.",
                )
            },
            "que la explicación del día de edición pase a viernes/sábado al elegir viernes",
        )
        captura("onboarding-7b-resumen-viernes")

        // Cierre: «Empezar» termina el setup y entra en Inicio con saludo.
        assertTrue("click en Empezar del resumen", clickPorTexto("Empezar"))
        esperar(
            { existeTexto("Hola, Alex") && existeTexto("Tus misiones") },
            "que Inicio muestre el saludo",
        )
        assertTrue("Inicio se ve tras el asistente", existeTexto("Tus misiones"))
        captura("onboarding-8-inicio")

        // Y el repo confirma el cierre: nombre guardado y setup terminado.
        val app =
            composeRule.activity.applicationContext as LifeDigitalApp
        val player = runBlocking {
            withTimeout(10_000) { app.container.repository.player.first() }
        }
        assertEquals("Alex", player.displayName)
        assertTrue("setupCompleted debe ser true tras el asistente", player.setupCompleted)
        // El viernes elegido en el resumen quedó guardado (5 = viernes),
        // porque «Empezar» llama a setEditWeekday antes de cerrar el setup.
        val editWeekday = runBlocking {
            withTimeout(10_000) { app.container.repository.editWeekday.first() }
        }
        assertEquals("el día de edición guardado debe ser 5 (viernes)", 5, editWeekday)
    }
}
