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
 * Prueba de humo de los objetos propios de tienda (BD v10) sin emulador ni
 * móvil físico (Robolectric, mismo patrón directo por semántica que los
 * humos de Fase 3/Mercado): en modo inicial crea desde Configuración el
 * objeto «PRUEBA propio» (5 monedas, Común, icono gema, efecto doble de
 * monedas hoy, límite 2/semana), lo ve en la Tienda con su rareza y precio,
 * lo compra, lo activa desde el Inventario y verifica que la siguiente
 * diaria paga el doble (saldo coherente: 10 − 5 + 20 = 25).
 * Capturas objetos-*.png en `app/build/test-screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ObjetosPropiosSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                    // Modo inicial libre sin pasar por la puerta de
                    // onboarding (mismo bypass que el resto de humos).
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

    /** Clic por texto visible exacto (sube hasta el ancestro con OnClick). */
    private fun clickPorTexto(texto: String): Boolean {
        pump()
        val nodo = allNodes().firstOrNull { textosDe(it).contains(texto) } ?: return false
        return clickDesdeNodo(nodo)
    }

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

    private fun estaDeshabilitado(nodo: SemanticsNode): Boolean {
        var actual: SemanticsNode? = nodo
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return true
            actual = actual.parent
        }
        return false
    }

    private fun clickNodo(nodo: SemanticsNode): Boolean = clickDesdeNodo(nodo)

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

    /**
     * Escribe en el primer campo SetText posterior a la ÚLTIMA etiqueta con
     * ese texto (el formulario de caprichos comparte «Precio en monedas»
     * con el de objetos propios, que va después en la lista).
     */
    private fun escribirTrasUltimaEtiqueta(etiqueta: String, texto: String): Boolean {
        pump()
        val nodes = allNodes()
        val indices = nodes.indices.filter { textosDe(nodes[it]).contains(etiqueta) }
        if (indices.isEmpty()) {
            println("Semántica: etiqueta «$etiqueta» no encontrada")
            return false
        }
        val indice = indices.last()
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

    /** Baja la lista hasta que el texto exista en el árbol (LazyColumn). */
    private fun esperarTextoConScroll(texto: String, descripcion: String) {
        repeat(40) {
            pump()
            if (existeTexto(texto)) return
            desplazar(900f)
        }
        assertTrue("Timeout esperando: $descripcion", existeTexto(texto))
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

    // ---------- Flujo diario (mismo patrón que el humo del Mercado) ----------

    private fun crearYCompletarDiaria(nombre: String, monedasEsperadas: Int) {
        assertTrue("click en Nueva misión para $nombre", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir $nombre", escribirEnCampo(nombre))
        assertTrue("click en Guardar ($nombre)", clickPorTexto("Guardar"))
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

    // ---------- Flujo objetos propios ----------

    @Test
    fun crearComprarYActivarObjetoPropio() {
        pump()

        // Configuración → «Objetos de la tienda»: botón que abre el
        // diálogo de creación (el formulario inline ya no existe).
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        esperar({ existeTexto("Configuración") }, "que se abra Configuración")

        // Día de edición (BD v11): la explicación nombra el día guardado
        // (defecto lunes) y cambiarlo a viernes actualiza el texto al
        // momento, cualquier día (aquí en modo inicial, sin setup).
        esperarTextoConScroll("Día de edición", "que se vea la sección Día de edición")
        esperar(
            {
                existeTexto(
                    "Solo el lunes puedes crear, editar o borrar misiones, retos, " +
                        "caprichos, objetos de la tienda y la misión de resurrección; " +
                        "lo que guardes ese día se aplicará el martes a las 00:00. " +
                        "Este ajuste puedes cambiarlo cualquier día.",
                )
            },
            "que la explicación del día de edición nombre lunes/martes por defecto",
        )
        assertTrue("click en el chip Viernes (día de edición)", clickPorTexto("Viernes"))
        esperar(
            {
                existeTexto(
                    "Solo el viernes puedes crear, editar o borrar misiones, retos, " +
                        "caprichos, objetos de la tienda y la misión de resurrección; " +
                        "lo que guardes ese día se aplicará el sábado a las 00:00. " +
                        "Este ajuste puedes cambiarlo cualquier día.",
                )
            },
            "que la explicación del día de edición pase a viernes/sábado al elegir viernes",
        )
        esperar(
            {
                existeTexto(
                    "Día de edición guardado: viernes. " +
                        "Los cambios se aplicarán el sábado.",
                )
            },
            "la confirmación de día de edición guardado (viernes→sábado)",
        )
        captura("config-dia-edicion-viernes")

        esperarTextoConScroll("Objetos de la tienda", "que se vea la sección de objetos propios")
        esperarTextoConScroll("Crear objeto", "que se vea el botón de apertura del diálogo")
        captura("objetos-0a-boton-crear")
        assertTrue(
            "click en «Crear objeto» (apertura del diálogo)",
            clickPorTexto("Crear objeto"),
        )
        esperar(
            { existeTexto("Nombre del objeto") },
            "que se abra el diálogo de creación con el campo del nombre",
        )

        assertTrue(
            "escribir el nombre del objeto",
            escribirTrasUltimaEtiqueta("Nombre del objeto", "PRUEBA propio"),
        )
        assertTrue(
            "escribir la descripción del objeto",
            escribirTrasUltimaEtiqueta("Descripción", "Objeto de prueba"),
        )
        assertTrue(
            "escribir el precio del objeto",
            escribirTrasUltimaEtiqueta("Precio en monedas", "5"),
        )
        // Rareza Común (chip con su color), icono Gema (celda de la
        // galería) y efecto «Doble monedas hoy» (fila del selector): son
        // los apoyos por defecto, pero se ejercitan los tres controles.
        // El diálogo compone todos sus campos (scroll interno, no lazy),
        // así que basta con que existan en la semántica.
        esperar({ existeTexto("Rareza") }, "que se vea el selector de rareza")
        assertTrue("click en el chip Común", clickPorTexto("Común"))
        esperar({ existeTexto("Gema") }, "que se vea la galería de iconos")
        assertTrue("click en la celda Gema", clickPorTexto("Gema"))
        esperar({ existeTexto("Doble monedas hoy") }, "que se vea el selector de efecto")
        assertTrue(
            "click en el efecto Doble monedas hoy",
            clickPorTexto("Doble monedas hoy"),
        )
        captura("objetos-0-editor")
        // El confirmar del popup es «Guardar objeto» (distinto de la
        // apertura «Crear objeto» y del título): nodo único en el árbol.
        assertTrue(
            "«Guardar objeto» debe habilitarse con nombre y precio",
            clickPorTexto("Guardar objeto"),
        )
        desplazar(-30000f)
        esperar(
            { existeTexto("Objeto «PRUEBA propio» creado.") },
            "la confirmación de objeto propio creado",
        )
        esperarTextoConScroll("PRUEBA propio", "que el objeto aparezca en la lista de Configuración")
        captura("objetos-1-config-lista")

        // Una diaria para tener saldo (10 monedas).
        desplazar(-30000f)
        esperar({ existeTexto("Volver") }, "que el botón Volver vuelva a verse")
        assertTrue("click en Volver", clickPorTexto("Volver"))
        assertTrue("click en Inicio (barra inferior)", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("+ Nueva misión") }, "que se vuelva a Inicio")
        crearYCompletarDiaria("PRUEBA diaria uno", 10)

        // Tienda: SOLO el propio (sin objetos de serie ni «Ropa y estilo»),
        // con su rareza y precio, arriba del todo en la lista.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar({ existeTexto("Tienda del pueblo") }, "que se abra la tienda")
        esperar(
            {
                allNodes().any { nodo ->
                    descDe(nodo).any { it.contains("PRUEBA propio, Común, 5 monedas") }
                }
            },
            "que la fila del objeto propio aparezca con su rareza y precio",
        )
        assertTrue(
            "«Dado del destino» (serie) NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Dado del destino") },
        )
        assertTrue(
            "«Ropa y estilo» NO aparece en la tienda",
            allNodes().none { textosDe(it).contains("Ropa y estilo") },
        )
        captura("objetos-2-tienda")

        // Detalle: descripción propia y límite real «2/semana».
        assertTrue(
            "click en la fila del objeto propio",
            clickPorDescripcion("PRUEBA propio, Común, 5 monedas"),
        )
        esperar(
            { existeTexto("Objeto de prueba") },
            "que el detalle muestre la descripción del objeto propio",
        )
        esperar({ existeTexto("2/semana") }, "que el detalle muestre el límite 2/semana")
        captura("objetos-3-detalle")
        val botonComprar = nodoComprarTrasTitulo("PRUEBA propio")
        assertTrue("debe localizarse el «Comprar» del detalle", botonComprar != null)
        assertTrue(
            "el «Comprar» del detalle NO debe estar deshabilitado",
            !estaDeshabilitado(botonComprar!!),
        )
        assertTrue("click en Comprar del objeto propio", clickNodo(botonComprar))
        esperar({ existeTexto("Monedas: 5") }, "que el contador baje a 5 monedas")
        esperar(
            { existeTexto("Compra realizada: PRUEBA propio.") },
            "que se confirme la compra del objeto propio",
        )
        // El inventario vive en su pestaña: rejilla de solo iconos. El
        // nombre NO se ve en la rejilla; la loseta se afirma por su
        // semántica y el contador ×1 NO se ve (loseta limpia; la
        // cantidad va en el detalle, «Tienes 1»).
        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar(
            {
                allNodes().any { nodo ->
                    descDe(nodo).any { it.contains("PRUEBA propio, Común, ×1") }
                }
            },
            "que el objeto propio aparezca en el inventario (semántica de la loseta)",
        )
        assertTrue(
            "en la rejilla el nombre NO se muestra visible (solo iconos)",
            !existeTexto("PRUEBA propio"),
        )
        assertTrue(
            "en la rejilla el contador ×1 NO se muestra visible (loseta limpia)",
            !existeTexto("×1"),
        )
        captura("objetos-4-inventario")

        // Al tocar la loseta se abre el detalle: ahí SÍ se ve el nombre y
        // se muestra «Tienes 1».
        assertTrue(
            "click en la loseta del objeto propio",
            clickPorDescripcion("PRUEBA propio, Común, ×1"),
        )
        esperar(
            { existeTexto("PRUEBA propio") },
            "que el detalle del inventario muestre el nombre del objeto propio",
        )
        esperar(
            { existeTexto("Tienes 1") },
            "que el detalle del objeto propio muestre «Tienes 1»",
        )
        captura("objetos-4b-detalle-inventario")

        // Activar: consume esta copia y arma el doble de monedas de hoy.
        assertTrue(
            "click en «Activar» del objeto propio",
            clickPrimerHabilitadoPorTexto("Activar"),
        )
        esperar(
            { existeTexto("Objeto usado: PRUEBA propio.") },
            "que se confirme el uso del objeto propio",
        )
        // La tira de efectos sigue viviendo en el Mercado.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Doble monedas hoy") },
            "que la tira de efectos muestre el doble de monedas activo",
        )

        // Al completar otra diaria cobra el doble: 5 + 20 = 25 monedas.
        assertTrue("click en Inicio", clickPorDescripcion("Inicio"))
        esperar({ existeTexto("+ Nueva misión") }, "que se vuelva a Inicio")
        crearYCompletarDiaria("PRUEBA diaria dos", 25)
        captura("objetos-5-doble-cobro")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
