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
import androidx.core.content.pm.PackageInfoCompat
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.GameRepository
import com.dblife.app.system.update.UpdateChecker
import com.dblife.app.system.update.UpdateFetcher
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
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
 * Humo del popup «Nueva versión disponible» (sistema de versiones, Task 3)
 * sin red: el shell recibe un [UpdateChecker] con un manifiesto falso
 * inyectado y el setup terminado sembrado en el repositorio.
 *
 * - Versión mayor: al abrir aparece el diálogo con título, `v<nombre>` y
 *   notas; «Más tarde» lo cierra y persiste el descartado; al recrear la
 *   pantalla con el mismo repo (y el último chequeo forzado a 0 para que
 *   vuelva a comprobar) el diálogo NO reaparece para esa versión.
 * - Versión menor/igual: no aparece, pero el chequeo queda persistido.
 *
 * También verifica la línea de versión visible en Perfil
 * («dbLife v<versionName> · código <versionCode>»). Mismo patrón de
 * acceso directo a la semántica que los humos de fases: las APIs de
 * sincronización de compose-ui-test no llegan a «idle» con el looper
 * pausado de Robolectric. Guarda capturas en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ActualizacionPopupSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // ---------- Apertura con manifiesto falso inyectado ----------

    private fun repo(): GameRepository =
        (composeRule.activity.applicationContext as LifeDigitalApp).container.repository

    private fun abrirShellCon(cuerpoManifiesto: String) {
        // Setup terminado sembrado: el chequeo solo corre con
        // setupCompleted == true (nunca sobre el asistente).
        runBlocking { repo().completeInitialSetup() }
        val checker = UpdateChecker(
            object : UpdateFetcher {
                override suspend fun fetch(url: String): String? = cuerpoManifiesto
            },
        )
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                ) {
                    LifeDigitalShell(updateChecker = checker)
                }
            }
        }
        pump()
        pump()
    }

    private fun manifiesto(versionCode: Int, versionName: String): String =
        """{"latestVersionCode":$versionCode,""" +
            """"latestVersionName":"$versionName",""" +
            """"downloadUrl":"https://example.com/dblife-$versionName.apk",""" +
            """"releaseNotes":"Notas falsas de prueba para el humo de actualización."}"""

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

    // CI (GitHub Actions) es mucho más lenta que el PC local: el chequeo
    // asíncrono (fetch falso + flows de Room + composición del diálogo)
    // puede tardar varios segundos reales en completar. Por eso `pump`
    // adelanta 3 frames por llamada y los presupuestos de espera son
    // ~4× los originales (300×30 ms ≈ 9 s reales en `esperar`). En verde
    // el coste no cambia: se sale en cuanto la condición se cumple; el
    // presupuesto solo se consume al fallar.
    private fun pump() {
        repeat(3) {
            ShadowLooper.idleMainLooper()
            composeRule.mainClock.advanceTimeByFrame()
        }
        ShadowLooper.idleMainLooper()
    }

    private fun esperar(condicion: () -> Boolean, descripcion: String) {
        repeat(300) {
            pump()
            if (condicion()) return
            Thread.sleep(30)
        }
        assertTrue("Timeout esperando: $descripcion", condicion())
    }

    private fun esperarRepo(condicion: suspend () -> Boolean, descripcion: String) {
        repeat(240) {
            pump()
            val ok = runBlocking { withTimeout(3_000) { condicion() } }
            if (ok) return
            Thread.sleep(30)
        }
        assertTrue(
            "Timeout esperando en repo: $descripcion",
            runBlocking { condicion() },
        )
    }

    private fun existeTexto(texto: String): Boolean =
        allNodes().any { textosDe(it).contains(texto) }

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

    /** Clic por `contentDescription` exacto (destinos de la barra inferior). */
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

    // ---------- Flujos ----------

    @Test
    fun versionMayorMuestraPopupYMasTardeLoDescarta() {
        abrirShellCon(manifiesto(versionCode = 2_000_000, versionName = "9.9.9"))

        esperar({ existeTexto("Nueva versión disponible") }, "que aparezca el popup")
        assertTrue("el popup muestra la versión nueva", existeTexto("v9.9.9"))
        assertTrue(
            "el popup muestra las notas tal cual",
            existeTexto("Notas falsas de prueba para el humo de actualización."),
        )
        assertTrue("el popup ofrece «Actualizar»", existeTexto("Actualizar"))
        assertTrue("el popup ofrece «Más tarde»", existeTexto("Más tarde"))
        captura("actualizacion-popup")

        // «Más tarde»: cierra, persiste el descartado y el último chequeo.
        assertTrue("click en «Más tarde»", clickPorTexto("Más tarde"))
        esperar({ !existeTexto("Nueva versión disponible") }, "que «Más tarde» cierre el popup")
        esperarRepo(
            { repo().dismissedUpdateVersionCode.first() == 2_000_000 },
            "que el descartado persista en BD",
        )
        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el último chequeo persista en BD",
        )

        // Al recrear la pantalla con el mismo repo no reaparece para esa
        // versión: se fuerza el recordatorio del chequeo a 0 para que
        // vuelva a bajar el manifiesto falso (si saliera, sería por no
        // respetar el descartado, no por el throttle de 24 h).
        runBlocking { repo().setLastUpdateCheckEpochMs(0L) }
        // Relanzamiento real de la actividad (una segunda llamada a
        // setContent reutilizaría la composición y su LaunchedEffect no
        // se relanzaría): recrear + abrir de nuevo con el mismo repo.
        composeRule.activity.recreate()
        pump()
        pump()
        abrirShellCon(manifiesto(versionCode = 2_000_000, versionName = "9.9.9"))
        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el segundo arranque vuelva a comprobar",
        )
        repeat(20) {
            pump()
            Thread.sleep(30)
        }
        assertTrue(
            "la versión descartada no debe reaparecer",
            !existeTexto("Nueva versión disponible"),
        )

        // La versión instalada se ve al pie de la tarjeta de Perfil.
        val context = composeRule.activity.applicationContext
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val expectedVersionLine = "dbLife v${packageInfo.versionName} · código " +
            PackageInfoCompat.getLongVersionCode(packageInfo)
        assertTrue("click en Perfil", clickPorDescripcion("Perfil"))
        esperar({ existeTexto(expectedVersionLine) }, "que Perfil muestre la versión")
        captura("actualizacion-perfil-version")
    }

    @Test
    fun versionMenorOIgualNoMuestraPopup() {
        abrirShellCon(manifiesto(versionCode = 1, versionName = "0.1.0"))

        // El chequeo corre y persiste, pero no hay popup para una versión
        // que no supera a la instalada.
        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el chequeo se ejecute y persista",
        )
        repeat(20) {
            pump()
            Thread.sleep(30)
        }
        assertTrue(
            "sin versión mayor no debe salir el popup",
            !existeTexto("Nueva versión disponible"),
        )
    }
}
