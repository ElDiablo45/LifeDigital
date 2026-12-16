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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

/**
 * Prueba de humo de la Fase 4 sin emulador ni móvil físico (Robolectric,
 * mismo patrón directo por semántica que Fase 1/2/3; el 3D ya no se
 * monta en Inicio):
 *
 * 1. Crea una misión de salud desde el diálogo («Health Connect» con los
 *    defectos Pasos / 10000 intactos) y comprueba en Inicio la ayuda de
 *    Health Connect, el botón «Actualizar» y la ausencia de «+1».
 * 2. Crea una misión de temporizador («Temporizador» con la duración por
 *    defecto de 25 intacta) y comprueba «Iniciar temporizador (25 min)»
 *    SIN pulsarlo (evitar el servicio real en Robolectric).
 * 3. En Configuración abre «Añadir recordatorio», guarda con «General» y
 *    la hora por defecto del TimePicker, y comprueba que aparece en la
 *    lista de recordatorios.
 *
 * Guarda capturas fase4-*.png en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class Fase4AppSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // El sandbox arranca con POST_NOTIFICATIONS ya concedido (como un
        // móvil que lo concedió en un uso anterior): comprobado que, sin
        // concederlo, Robolectric no entrega el resultado del diálogo del
        // sistema de permisos y la acción secuencial (pedir al añadir el
        // primer recordatorio → guardar) nunca llega a ejecutarse en este
        // entorno; ese flujo real se verifica en el emulador/dispositivo
        // (Task 4). Las aserciones del humo no cambian: se crea el
        // recordatorio con «General» y la hora por defecto, y se comprueba
        // que el diálogo se cierra y la fila aparece en la lista.
        Shadows.shadowOf(composeRule.activity)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(composeRule.activity.application)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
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
    // Copia del patrón de Fase1/2/3AppSmokeTest: las APIs de sincronización
    // de compose-ui-test se cuelgan con la ventana del diálogo en
    // Robolectric. Se añaden clic por texto, escritura en el primer campo
    // y desplazamiento de la lista por semántica.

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
        // 3 frames por llamada: drena antes las corrutinas del reloj principal
        // en maquinas lentas/CI (mismo endurecimiento que el humo del popup).
        repeat(3) {
            ShadowLooper.idleMainLooper()
            composeRule.mainClock.advanceTimeByFrame()
            ShadowLooper.idleMainLooper()
        }
    }

    private fun esperar(condicion: () -> Boolean, descripcion: String) {
        repeat(300) {
            pump()
            if (condicion()) return
            Thread.sleep(30)
        }
        assertTrue("Timeout esperando: $descripcion", condicion())
    }

    private fun existeTexto(texto: String): Boolean =
        allNodes().any { textosDe(it).contains(texto) }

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

    // ---------- Flujo Fase 4 ----------

    @Test
    fun misionSaludMisionTemporizadorYRecordatorio() {
        pump()

        // 1) Misión de salud: diálogo → «Health Connect» → Guardar con los
        // defectos intactos (chip Pasos, objetivo 10000).
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir la misión de salud", escribirEnCampo("PRUEBA pasos salud"))
        assertTrue("click en «Health Connect»", clickPorTexto("Health Connect"))
        esperar(
            { existeTexto("Objetivo (pasos)") },
            "que el objetivo de salud sea el campo numérico de pasos",
        )
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA pasos salud") }, "que la misión de salud aparezca en Inicio")
        esperar(
            {
                existeTexto(
                    "Pasos y ejercicio se verifican con Health Connect; " +
                        "no se pueden marcar a mano.",
                )
            },
            "que la tarjeta de salud muestre la ayuda de Health Connect",
        )
        esperar({ existeTexto("Actualizar") }, "que la tarjeta de salud tenga «Actualizar»")
        assertTrue(
            "sin botones manuales: no debe existir «+1» en la pantalla inicial",
            allNodes().none { textosDe(it).contains("+1") },
        )
        assertTrue(
            "sin botones manuales: no debe existir «Completar» en la pantalla inicial",
            allNodes().none { textosDe(it).contains("Completar") },
        )
        captura("fase4-0-salud")

        // 2) Misión de temporizador: diálogo → «Temporizador» → duración
        // por defecto 25 intacta → Guardar. El botón se comprueba visible
        // pero NO se pulsa (evitar el servicio real en Robolectric).
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir la misión de temporizador", escribirEnCampo("PRUEBA meditar timer"))
        assertTrue("click en «Temporizador»", clickPorTexto("Temporizador"))
        esperar(
            { existeTexto("Duración (minutos)") },
            "que aparezca el campo de duración del temporizador",
        )
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA meditar timer") }, "que la misión de temporizador aparezca en Inicio")
        var botonVisible = existeTexto("Iniciar temporizador (25 min)")
        var intentos = 0
        while (!botonVisible && intentos < 4) {
            desplazarLista(900f)
            botonVisible = existeTexto("Iniciar temporizador (25 min)")
            intentos++
        }
        assertTrue(
            "debe verse «Iniciar temporizador (25 min)» (sin pulsarlo)",
            botonVisible,
        )
        // La tarjeta puede quedar justo en el pliegue de la lista: se
        // baja un poco para que la captura muestre el botón entero.
        desplazarLista(700f)
        captura("fase4-1-temporizador")

        // 3) Configuración → Recordatorios → «Añadir recordatorio» →
        // Guardar con «General» y la hora por defecto del TimePicker.
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        // La sección «Día de edición» (BD v11) va antes de Personaje/Retos:
        // se baja la lista hasta componer la sección de retos.
        var retosVisible = existeTexto("Añadir reto")
        var bajadasConfig = 0
        while (!retosVisible && bajadasConfig < 8) {
            desplazarLista(1800f)
            retosVisible = existeTexto("Añadir reto")
            bajadasConfig++
        }
        assertTrue("que se abra Configuración", retosVisible)
        var seccionVisible = existeTexto("Añadir recordatorio")
        var bajadas = 0
        while (!seccionVisible && bajadas < 8) {
            desplazarLista(1800f)
            seccionVisible = existeTexto("Añadir recordatorio")
            bajadas++
        }
        assertTrue("debe verse la sección de recordatorios", seccionVisible)
        esperar(
            { existeTexto("Recordatorios") },
            "que el título de la sección de recordatorios sea visible",
        )
        assertTrue("click en Añadir recordatorio", clickPorTexto("Añadir recordatorio"))
        esperar({ existeTexto("Guardar recordatorio") }, "que se abra el diálogo de recordatorio")
        esperar({ existeTexto("General") }, "que el diálogo ofrezca «General»")
        assertTrue("click en Guardar recordatorio", clickPorTexto("Guardar recordatorio"))
        // Al guardar, el diálogo se cierra y el recordatorio aparece en la
        // lista con el subtítulo «General». (La confirmación «Recordatorio
        // añadido.» se pinta arriba de la lista, fuera de la zona visible
        // tras desplazar hasta esta sección, así que no se espera aquí.)
        esperar(
            { !existeTexto("Guardar recordatorio") && !existeTexto("Guardando...") },
            "que el diálogo de recordatorio se cierre al guardar",
        )
        // La fila nueva queda bajo el pliegue de la lista: se baja hasta
        // componerla (fuera del diálogo, «General» solo existe ya como
        // subtítulo de la fila del recordatorio).
        var generalVisible = existeTexto("General")
        var intentosGeneral = 0
        while (!generalVisible && intentosGeneral < 4) {
            desplazarLista(900f)
            generalVisible = existeTexto("General")
            intentosGeneral++
        }
        assertTrue("que el recordatorio «General» aparezca en la lista", generalVisible)
        captura("fase4-2-recordatorios")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
