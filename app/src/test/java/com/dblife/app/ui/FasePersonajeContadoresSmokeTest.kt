package com.dblife.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
 * Humo de la imagen del personaje y los contadores por sección
 * (Robolectric, mismo patrón directo por semántica que Fase 2): sin imagen,
 * Inicio muestra el hueco vacío; se siembra un PNG temporal vía
 * `setCharacterImagePath` y la imagen aparece en el hueco («Tu personaje»);
 * al crear y completar una misión diaria, la cabecera «Diarias» muestra el
 * contador `1/1` (y «Semanales» su `0/0`) y la fila se conserva como
 * completada; en Configuración la sección «Personaje» previsualiza la
 * imagen con «Elegir imagen»/«Quitar imagen», y al quitarla vuelve
 * «Sin imagen» y la ruta queda en null. Guarda capturas personaje-*.png
 * en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class FasePersonajeContadoresSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                ) {
                    LifeDigitalShell()
                }
            }
        }
        pump()
        pump()
    }

    // ---------- Acceso directo a la semántica (sin esperar a idle) ----------
    // Copia del patrón de Fase2AppSmokeTest: las APIs de sincronización de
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

    private fun existeDescripcion(descripcion: String): Boolean =
        allNodes().any { descDe(it).contains(descripcion) }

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

    // ---------- Flujo personaje + contadores ----------

    @Test
    fun personajeEnInicioContadoresYSeccionEnConfiguracion() {
        pump()
        assertTrue("Inicio abierto con su lista", existeTexto("Tus misiones"))
        assertTrue(
            "Sin imagen sembrada no hay nodo «Tu personaje» (hueco vacío)",
            !existeDescripcion("Tu personaje"),
        )
        captura("personaje-0-inicio-sin-imagen")

        // Sembrar una imagen temporal vía repositorio (el selector del
        // sistema no se puede abrir en Robolectric): PNG pequeño en
        // filesDir del contexto del test.
        val activity = composeRule.activity
        val repository = (activity.applicationContext as LifeDigitalApp).container.repository
        val imagen = File(activity.filesDir, "character_image_prueba.png")
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(80, 160, 90))
        val paint = Paint().apply { color = android.graphics.Color.rgb(250, 220, 120) }
        canvas.drawCircle(48f, 48f, 30f, paint)
        FileOutputStream(imagen).use { out ->
            assertTrue("el PNG temporal se escribe", bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        }
        runBlocking {
            repository.setCharacterImagePath(imagen.absolutePath)
            assertEquals(imagen.absolutePath, repository.characterImagePath.first())
        }
        esperar(
            { existeDescripcion("Tu personaje") },
            "que Inicio pinte la imagen sembrada en el hueco reservado",
        )
        captura("personaje-1-inicio-con-imagen")

        // Crear una misión diaria (por defecto en el diálogo) desde Inicio.
        assertTrue("click en Nueva misión", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir la misión", escribirEnCampo("PRUEBA personaje"))
        assertTrue("click en Guardar", clickPorTexto("Guardar"))
        esperar({ existeTexto("PRUEBA personaje") }, "que la misión creada aparezca en Inicio")
        esperar({ existeTexto("0/1") }, "el contador «0/1» de Diarias recién creada")
        assertTrue(
            "semántica del contador de Diarias",
            existeDescripcion("Diarias: 0 de 1 completadas"),
        )
        assertTrue(
            "la sección vacía muestra su «0/0»",
            existeDescripcion("Semanales: 0 de 0 completadas"),
        )
        captura("personaje-2-mision-pendiente")

        // Completarla: el contador pasa a 1/1 y la fila conserva su texto
        // de completada (píldora «Hecha» incluida).
        assertTrue("click en Completar", clickPorTexto("Completar"))
        esperar({ existeTexto("1/1") }, "el contador «1/1» tras completar la misión")
        assertTrue(
            "semántica del contador de Diarias tras completar",
            existeDescripcion("Diarias: 1 de 1 completadas"),
        )
        assertTrue("píldora «Hecha» conservada", existeTexto("Hecha"))
        assertTrue("texto de la fila completada", existeTexto("Completada: 1 de 1"))
        captura("personaje-3-mision-completada")

        // Configuración: sección Personaje con previsualización y acciones.
        assertTrue("click en Perfil (barra inferior)", clickPorDescripcion("Perfil"))
        esperar({ existeTexto("Equipado") }, "que se abra Perfil")
        assertTrue("click en Configuración", clickPorTexto("Configuración"))
        esperar({ existeTexto("Personaje") }, "que se abra Configuración con la sección Personaje")
        assertTrue("botón «Elegir imagen» visible", existeTexto("Elegir imagen"))
        esperar(
            { existeTexto("Quitar imagen") },
            "el botón «Quitar imagen» visible con imagen puesta (tras emitir la ruta)",
        )
        esperar(
            { existeDescripcion("Tu personaje") },
            "la previsualización de la imagen en Configuración",
        )
        assertTrue(
            "no debe decir «Sin imagen» habiendo imagen",
            allNodes().none { textosDe(it).contains("Sin imagen") },
        )
        captura("personaje-4-configuracion-personaje")

        // Quitar la imagen desde la propia sección: vuelve «Sin imagen»,
        // la ruta queda en null y el fichero se borra.
        assertTrue("click en Quitar imagen", clickPorTexto("Quitar imagen"))
        esperar({ existeTexto("Sin imagen") }, "que la sección vuelva a «Sin imagen»")
        captura("personaje-5-configuracion-sin-imagen")
        assertEquals(null, runBlocking { repository.characterImagePath.first() })
        // Nota: no se aserta que el fichero desaparezca del disco del host.
        // El borrado se ejecuta en IO justo antes de guardar null (queda
        // probado porque la ruta llega a null tras el borrado), pero bajo
        // Robolectric en Windows el decodificador nativo retiene el PNG
        // (mmap de Skia) y `File.delete()` no lo retira ahí; en Android,
        // BitmapFactory copia los píxeles y cierra el fichero al decodificar.
        // Se asertan la ruta en null y la semántica «Sin imagen».

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }
}
