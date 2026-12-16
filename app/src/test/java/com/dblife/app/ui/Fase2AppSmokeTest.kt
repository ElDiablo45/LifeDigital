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
 * Prueba de humo de la Fase 2 sin emulador ni móvil físico (Robolectric,
 * mismo patrón directo por semántica que Fase 1): abre la shell real,
 * entra en Configuración, añade un reto castigo, vuelve a Inicio, crea una
 * misión enlazada a ese reto, comprueba que la tarjeta de resurrección NO
 * aparece con vidas > 0, que el Mercado (solo objetos propios) muestra su
 * estado vacío guía sin objetos de serie, y el inventario vacío.
 * Guarda capturas fase2-*.png en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class Fase2AppSmokeTest {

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
    // Copia del patrón de Fase1AppSmokeTest: las APIs de sincronización de
    // compose-ui-test se cuelgan con la ventana del diálogo en Robolectric.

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

    /** Desplaza la lista visible (p. ej. Configuración) por semántica. */
    private fun desplazarLista(deltaYPx: Float) {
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

    // ---------- Flujo Fase 2 ----------

    @Test
    fun retoMisionConRetoYMercadoConInventario() {
        pump()
        captura("fase2-0-inicio")
        assertTrue(
            "Inicio ya no muestra el botón de configuración (solo está en Perfil)",
            !existeTexto("Configuración"),
        )
        assertTrue(
            "Sin perder vidas no debe aparecer la tarjeta de resurrección",
            allNodes().none { textosDe(it).contains("Misión de resurrección") },
        )

        // Configuración: añadir «PRUEBA caminar 1 km» como reto castigo.
        // El primer campo SetText de esta pantalla es el del reto (la misión
        // de resurrección va en una sección posterior).
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        // La sección «Día de edición» (BD v11) va antes de Personaje/Retos:
        // se baja la lista hasta componer la sección de retos.
        var retosVisible = existeTexto("Añadir reto")
        var bajadasRetos = 0
        while (!retosVisible && bajadasRetos < 8) {
            desplazarLista(1800f)
            retosVisible = existeTexto("Añadir reto")
            bajadasRetos++
        }
        assertTrue("que se abra Configuración", retosVisible)
        captura("fase2-1-configuracion")
        assertTrue("Añadir reto debe nacer deshabilitado sin nombre", estaDeshabilitado("Añadir reto"))
        assertTrue("escribir el reto", escribirEnCampo("PRUEBA caminar 1 km"))
        esperar({ !estaDeshabilitado("Añadir reto") }, "que «Añadir reto» se habilite con el nombre")
        assertTrue("click en Añadir reto", clickPorTexto("Añadir reto"))
        esperar(
            { existeTexto("PRUEBA caminar 1 km") },
            "que el reto creado aparezca en la lista",
        )
        captura("fase2-2-reto-creado")

        // Volver a Inicio (Configuración se abrió desde Perfil: «Volver»
        // aterriza en Perfil y la barra lleva a Inicio) y crear «PRUEBA
        // beber» con ese reto elegido. La lista quedó bajada hasta Retos:
        // se vuelve arriba para que el botón Volver se componga.
        desplazarLista(-30000f)
        esperar({ existeTexto("Volver") }, "que el botón Volver vuelva a verse")
        assertTrue("click en Volver", clickPorTexto("Volver"))
        assertTrue("click en Inicio (barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("+ Nueva misión") }, "que se vuelva a Inicio")
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        captura("fase2-3-dialogo-nueva-mision")
        assertTrue("escribir la misión", escribirEnCampo("PRUEBA beber"))
        assertTrue(
            "click en el reto recién creado en el selector",
            clickPorTexto("PRUEBA caminar 1 km"),
        )
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA beber") }, "que la misión creada aparezca en Inicio")
        captura("fase2-4-mision-con-reto")
        assertTrue(
            "La tarjeta de resurrección sigue ausente con vidas > 0",
            allNodes().none { textosDe(it).contains("Misión de resurrección") },
        )

        // Mercado real: la Tienda SOLO lista objetos propios del usuario;
        // sin ninguno se ve el estado vacío guía y ningún objeto de serie
        // (Escudo, Frasco…) ni la antigua «Ropa y estilo». El inventario
        // (vacío, sin losetas con stock > 0) se comprueba en su pestaña.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        assertTrue("debe verse la cinta «Tienda del pueblo»", existeTexto("Tienda del pueblo"))
        esperar(
            {
                existeTexto(
                    "Todavía no tienes objetos en la tienda. " +
                        "Crea los tuyos en Configuración → Objetos de la tienda.",
                )
            },
            "que sin objetos propios la tienda guíe a Configuración",
        )
        // Esperar al HUD real antes de las ausencias: la guía también se
        // ve con el initialValue vacío, sin que shopItems haya emitido.
        esperar(
            {
                allNodes().any {
                    descDe(it).any { descripcion -> descripcion.startsWith("Monedas:") }
                }
            },
            "que el HUD del Mercado pinte las monedas",
        )
        assertTrue(
            "«Escudo» (serie) NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Escudo") },
        )
        assertTrue(
            "«Frasco de vida» (serie) NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Frasco de vida") },
        )
        assertTrue(
            "«Dado del destino» (serie) NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Dado del destino") },
        )
        assertTrue(
            "«Ropa y estilo» NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Ropa y estilo") },
        )
        assertTrue(
            "sin stock no hay fila de escudos",
            allNodes().none { textosDe(it).contains("Escudo: 0") },
        )
        assertTrue(
            "sin stock no hay fila de frascos",
            allNodes().none { textosDe(it).contains("Frasco de vida: 0") },
        )
        // El inventario ya no vive en el Mercado: su texto de vacío no está aquí.
        assertTrue(
            "el Mercado ya no muestra el inventario vacío",
            allNodes().none { textosDe(it).contains("Todavía no tienes objetos en el inventario.") },
        )
        captura("fase2-5-mercado")

        // En su pestaña, el inventario vacío se explica con el mismo texto.
        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        assertTrue("debe verse la pantalla «Inventario»", existeTexto("Inventario"))
        assertTrue(
            "el inventario vacío lo explica",
            existeTexto("Todavía no tienes objetos en el inventario."),
        )
        // La cabecera pinta el muñeco (`CharacterImage` decodifica en IO):
        // se espera a su semántica «Tu personaje» antes de capturar.
        esperar(
            { allNodes().any { descDe(it).contains("Tu personaje") } },
            "que el Inventario vacío pinte el muñeco arriba («Tu personaje»)",
        )
        captura("fase2-6-inventario-vacio")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
