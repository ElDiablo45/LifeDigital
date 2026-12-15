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
 * Prueba de humo de la Fase 3 sin emulador ni móvil físico (Robolectric,
 * mismo patrón directo por semántica que Fase 1/2): crea en Configuración
 * el capricho «PRUEBA hamburguesa» (5 monedas), completa una diaria para
 * tener monedas, abre Contrabando, comprueba la oferta del día, compra,
 * marca el vale disfrutado y abre el diálogo de edición del capricho.
 * Guarda capturas fase3-*.png en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class Fase3AppSmokeTest {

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
    // Copia del patrón de Fase1AppSmokeTest/Fase2AppSmokeTest: las APIs de
    // sincronización de compose-ui-test se cuelgan con la ventana del
    // diálogo en Robolectric. Se añaden descripción de contenido, escritura
    // tras una etiqueta, clic en la última coincidencia y desplazamiento
    // de la lista por semántica.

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

    /** Clic por `contentDescription` exacto (barra inferior solo iconos). */
    private fun clickPorDescripcion(descripcion: String): Boolean {
        pump()
        val nodo = allNodes().firstOrNull { descDe(it).contains(descripcion) } ?: return false
        return clickDesdeNodo(nodo)
    }

    /** Clic en la última coincidencia (p. ej. «Editar» del capricho tras el de la misión). */
    private fun clickUltimoPorTexto(texto: String): Boolean {
        pump()
        val nodo = allNodes().lastOrNull { textosDe(it).contains(texto) } ?: return false
        return clickDesdeNodo(nodo)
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

    /** Escribe en el primer campo SetText posterior a la etiqueta indicada. */
    private fun escribirTrasEtiqueta(etiqueta: String, texto: String): Boolean {
        pump()
        val nodes = allNodes()
        val indice = nodes.indexOfFirst { textosDe(it).contains(etiqueta) }
        if (indice < 0) {
            println("Semántica: etiqueta «$etiqueta» no encontrada")
            return false
        }
        val node = (indice + 1 until nodes.size)
            .asSequence()
            .map { nodes[it] }
            .firstOrNull {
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
        // La acción anima el desplazamiento: se avanza el reloj hasta que
        // asienta para que las capturas no queden a mitad de la animación.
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

    // ---------- Flujo Fase 3 ----------

    @Test
    fun caprichoOfertaValePendienteYDisfrutado() {
        pump()

        // Configuración: capricho «PRUEBA hamburguesa», 5 monedas, semanal.
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        // La sección «Día de edición» (BD v11) va antes de Personaje/Retos:
        // se baja la lista hasta componer la sección de caprichos.
        var caprichosVisible = existeTexto("Caprichos del contrabando")
        var bajadasCaprichos = 0
        while (!caprichosVisible && bajadasCaprichos < 10) {
            desplazarLista(1800f)
            caprichosVisible = existeTexto("Caprichos del contrabando")
            bajadasCaprichos++
        }
        assertTrue(
            "que se abra Configuración con la sección de caprichos",
            caprichosVisible,
        )
        esperar({ existeTexto("Añadir capricho") }, "que se vea el formulario de caprichos")
        assertTrue(
            "escribir el nombre del capricho",
            escribirTrasEtiqueta("Nombre del capricho", "PRUEBA hamburguesa"),
        )
        assertTrue(
            "escribir el precio del capricho",
            escribirTrasEtiqueta("Precio en monedas", "5"),
        )
        esperar(
            { !estaDeshabilitado("Añadir capricho") },
            "que «Añadir capricho» se habilite con nombre y precio",
        )
        assertTrue("click en Añadir capricho", clickPorTexto("Añadir capricho"))
        // La confirmación se pinta arriba de la lista: se vuelve arriba
        // para verla y se baja de nuevo hasta la lista de caprichos.
        desplazarLista(-30000f)
        esperar({ existeTexto("Capricho añadido.") }, "la confirmación de capricho añadido")
        var caprichoEnLista = existeTexto("PRUEBA hamburguesa")
        var bajadasLista = 0
        while (!caprichoEnLista && bajadasLista < 10) {
            desplazarLista(1800f)
            caprichoEnLista = existeTexto("PRUEBA hamburguesa")
            bajadasLista++
        }
        assertTrue(
            "que el capricho creado aparezca en la lista",
            caprichoEnLista,
        )
        captura("fase3-0-config")

        // Volver a Inicio: diaria «PRUEBA beber» (diálogo por defecto) +10.
        desplazarLista(-30000f)
        esperar({ existeTexto("Volver") }, "que el botón Volver vuelva a verse")
        assertTrue("click en Volver", clickPorTexto("Volver"))
        assertTrue("click en Inicio (barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("+ Nueva misión") }, "que se vuelva a Inicio")
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir la misión", escribirEnCampo("PRUEBA beber"))
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA beber") }, "que la misión creada aparezca en Inicio")
        assertTrue("click en Completar", clickPorTexto("Completar"))
        esperar(
            { allNodes().any { descDe(it).contains("Monedas: 10") } },
            "que el contador pase a 10 monedas",
        )

        // Contrabando: oferta del día habilitada, compra y vale pendiente.
        assertTrue("click en la pestaña Contrabando", clickPorDescripcion("Contrabando"))
        esperar(
            { existeTexto("PRUEBA hamburguesa") },
            "que la oferta de hoy sea el capricho creado",
        )
        esperar(
            { existeTexto("Comprar") && !estaDeshabilitado("Comprar") },
            "que «Comprar» esté habilitado con 10 monedas",
        )
        captura("fase3-1-oferta")
        assertTrue("click en Comprar", clickPorTexto("Comprar"))
        esperar({ existeTexto("Vale pendiente") }, "que aparezca el vale pendiente")
        esperar({ existeTexto("Comprado hoy") }, "que la oferta quede comprada hoy")
        esperar(
            { existeTexto("Monedas: 5") },
            "que el contador baje a 5 monedas tras la compra",
        )
        assertTrue("«Comprado hoy» debe quedar deshabilitado", estaDeshabilitado("Comprado hoy"))
        captura("fase3-2-vale-pendiente")

        // Marcar disfrutado: el vale pasa a la sección de disfrutados.
        assertTrue("click en Marcar disfrutado", clickPorTexto("Marcar disfrutado"))
        esperar({ existeTexto("Disfrutado") }, "que el vale quede como disfrutado")
        captura("fase3-3-disfrutado")

        // Extra: el diálogo de edición del capricho se abre y se cancela.
        assertTrue("click en Inicio", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("+ Nueva misión") }, "que se vuelva a Inicio")
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        var caprichoFormVisible = existeTexto("Añadir capricho")
        var bajadasForm = 0
        while (!caprichoFormVisible && bajadasForm < 10) {
            desplazarLista(1800f)
            caprichoFormVisible = existeTexto("Añadir capricho")
            bajadasForm++
        }
        assertTrue("que se vea Configuración", caprichoFormVisible)
        desplazarLista(2300f)
        esperar(
            { existeTexto("PRUEBA hamburguesa") },
            "que el capricho siga en la lista",
        )
        assertTrue(
            "click en Editar del capricho",
            clickUltimoPorTexto("Editar"),
        )
        esperar({ existeTexto("Guardar capricho") }, "que se abra el diálogo de edición")
        captura("fase3-4-editar-capricho")
        assertTrue("click en Cancelar", clickPorTexto("Cancelar"))
        esperar(
            { !existeTexto("Guardar capricho") },
            "que el diálogo de edición se cierre",
        )

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
