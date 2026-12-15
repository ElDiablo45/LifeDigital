package com.dblife.app.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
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
import com.dblife.app.system.update.ApkDownloadSource
import com.dblife.app.system.update.ApkDownloader
import com.dblife.app.system.update.ApkInstaller
import com.dblife.app.system.update.ApkStreamOpenResult
import com.dblife.app.system.update.UpdateChecker
import com.dblife.app.system.update.UpdateFetcher
import com.dblife.app.ui.screens.ConfigScreen
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Humo de la búsqueda manual de actualización en Configuración, sin red:
 * `ConfigScreen` se compone directamente con un [UpdateChecker] de
 * manifiesto falso, una fuente de descarga en memoria y un [ApkInstaller]
 * con el permiso y la URI `content://` fijados por proveedor (mismo
 * patrón que los tests de sistema; Robolectric no expone el flag de
 * permiso ni ejercita el FileProvider en Windows).
 *
 * - Versión nueva: Buscar → popup → Actualizar descarga (fuente falsa
 *   pequeña, bloqueada tras el primer chunk para capturar el diálogo
 *   de progreso determinista) y abre el instalador del sistema: intent ACTION_VIEW
 *   con tipo APK capturado de los shadows.
 * - Ya actualizado (código ≤ instalado): mensaje «Ya tienes la última
 *   versión» y nada se descarga.
 * - Manifiesto nulo: mensaje de error de conexión.
 * - Sin permiso de instalación: diálogo «Permiso necesario» y NO se
 *   abre el instalador ni se descarga (la fuente falsa no se abre).
 *
 * No sustituye a [ActualizacionPopupSmokeTest] (popup de arranque del
 * shell), que sigue verificando ese camino tal cual.
 * Guarda capturas en build/test-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ActualizacionManualSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // ---------- Fakes sin red ----------

    /**
     * Flujo que entrega un primer chunk (para que la UI reciba progreso
     * y pinte la barra determinista) y bloquea la siguiente lectura
     * hasta que el test la libere.
     */
    private class BlockingInputStream(data: ByteArray) : InputStream() {
        val releaseRead = CountDownLatch(1)
        private val delegate = ByteArrayInputStream(data)
        private var deliveredFirstChunk = false

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (!deliveredFirstChunk) {
                deliveredFirstChunk = true
                return delegate.read(buffer, offset, minOf(length, FIRST_CHUNK_BYTES))
            }
            releaseRead.await(10, TimeUnit.SECONDS)
            return delegate.read(buffer, offset, length)
        }

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }

        private companion object {
            const val FIRST_CHUNK_BYTES = 51_200
        }
    }

    /** Fuente falsa de descarga: anota aperturas y sirve bytes en memoria. */
    private class FakeDownloadSource(
        data: ByteArray,
        bloquearPrimeraLectura: Boolean = false,
    ) : ApkDownloadSource {
        var openCalls = 0
        var requestedUrl: String? = null
        private val totalBytes: Long = data.size.toLong()
        val stream: InputStream =
            if (bloquearPrimeraLectura) BlockingInputStream(data) else ByteArrayInputStream(data)

        override suspend fun open(url: String): ApkStreamOpenResult {
            openCalls++
            requestedUrl = url
            return ApkStreamOpenResult.Opened(stream, totalBytes)
        }
    }

    // ---------- Apertura de Configuración con inyección ----------

    private fun repo(): GameRepository =
        (composeRule.activity.applicationContext as LifeDigitalApp).container.repository

    private fun installedVersionCode(): Int {
        val context = composeRule.activity.applicationContext
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return PackageInfoCompat.getLongVersionCode(packageInfo).toInt()
    }

    private fun installedVersionName(): String {
        val context = composeRule.activity.applicationContext
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return packageInfo.versionName.orEmpty()
    }

    private fun abrirConfiguracion(
        cuerpoManifiesto: String?,
        fuenteDescarga: FakeDownloadSource,
        puedeInstalar: Boolean,
    ) {
        val checker = UpdateChecker(
            object : UpdateFetcher {
                override suspend fun fetch(url: String): String? = cuerpoManifiesto
            },
        )
        val installer = ApkInstaller(
            canRequestInstallsProvider = { puedeInstalar },
            fileUriProvider = { context, file ->
                Uri.parse(
                    "content://${context.packageName}.fileprovider/updates/${file.name}",
                )
            },
        )
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                ) {
                    ConfigScreen(
                        repository = repo(),
                        onBack = {},
                        updateChecker = checker,
                        apkDownloaderProvider = { context ->
                            ApkDownloader(context, source = fuenteDescarga)
                        },
                        apkInstaller = installer,
                    )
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

    private fun datosEjemplo(size: Int = 4_096): ByteArray =
        ByteArray(size) { (it % 251).toByte() }

    /** Intent lanzado (instalador o ajustes), del shadow de app o de actividad. */
    private fun siguienteIntentLanzado(): Intent? {
        val application = composeRule.activity.application as Application
        Shadows.shadowOf(application).nextStartedActivity?.let { return it }
        return Shadows.shadowOf(composeRule.activity).nextStartedActivity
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

    // Mismo presupuesto que ActualizacionPopupSmokeTest: el looper de
    // Robolectric va pausado y la descarga falsa corre en IO real.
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

    // ---------- Flujos ----------

    @Test
    fun versionNuevaBuscaDescargaYAbreElInstalador() {
        // 204_800 bytes: el primer chunk de la fuente bloqueante son
        // 51_200 (25 %), así el diálogo pinta la barra determinista.
        val fuente = FakeDownloadSource(datosEjemplo(204_800), bloquearPrimeraLectura = true)
        abrirConfiguracion(
            cuerpoManifiesto = manifiesto(versionCode = 2_000_000, versionName = "9.9.9"),
            fuenteDescarga = fuente,
            puedeInstalar = true,
        )

        esperar({ existeTexto("Actualizaciones") }, "que aparezca la sección")
        esperar(
            { existeTexto("Versión actual: v${installedVersionName()}") },
            "que se vea la versión instalada",
        )
        esperar({ existeTexto("Buscar actualización") }, "que aparezca el botón")
        captura("actualizacion-manual-config")

        assertTrue("click en «Buscar actualización»", clickPorTexto("Buscar actualización"))
        esperar({ existeTexto("Nueva versión disponible") }, "que aparezca el popup")
        assertTrue("el popup muestra la versión nueva", existeTexto("v9.9.9"))
        assertTrue("el popup ofrece «Actualizar»", existeTexto("Actualizar"))
        captura("actualizacion-manual-popup")

        // La fuente bloquea tras entregar el primer chunk: el diálogo de
        // descarga queda visible (barra determinista al 25 %) y
        // capturable hasta liberar el flujo.
        assertTrue("click en «Actualizar»", clickPorTexto("Actualizar"))
        esperar({ existeTexto("Descargando actualización…") }, "que aparezca el progreso")
        esperar(
            { existeTexto("25 % · 0,0 MB de 0,2 MB") },
            "que el progreso pinte el porcentaje y los MB",
        )
        assertTrue("el progreso ofrece cancelar", existeTexto("Cancelar descarga"))
        captura("actualizacion-manual-descarga")

        (fuente.stream as BlockingInputStream).releaseRead.countDown()
        esperar(
            {
                existeTexto(
                    "Se ha abierto el instalador: confirma «Instalar» " +
                        "para terminar de actualizar.",
                )
            },
            "que el instalador quede abierto",
        )
        assertTrue(
            "el diálogo de descarga se cierra al abrir el instalador",
            !existeTexto("Descargando actualización…"),
        )
        assertEquals("la descarga abrió la fuente una vez", 1, fuente.openCalls)
        assertEquals(
            "https://example.com/dblife-9.9.9.apk",
            fuente.requestedUrl,
        )

        val intent = siguienteIntentLanzado()
        assertNotNull("debió lanzarse el intent del instalador", intent)
        intent!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(
            "application/vnd.android.package-archive",
            intent.type,
        )
        assertEquals("content", intent.data?.scheme)
        assertTrue(
            "la ruta debe ser la del APK descargado: ${intent.data}",
            intent.data?.path?.endsWith("/updates/dblife-9.9.9.apk") == true,
        )

        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el chequeo manual persista en BD",
        )
        captura("actualizacion-manual-instalador")
    }

    @Test
    fun yaActualizadoMuestraMensajeYNoDescarga() {
        val fuente = FakeDownloadSource(datosEjemplo())
        abrirConfiguracion(
            cuerpoManifiesto = manifiesto(
                versionCode = installedVersionCode(),
                versionName = installedVersionName(),
            ),
            fuenteDescarga = fuente,
            puedeInstalar = true,
        )

        esperar({ existeTexto("Buscar actualización") }, "que aparezca el botón")
        assertTrue("click en «Buscar actualización»", clickPorTexto("Buscar actualización"))
        esperar(
            {
                existeTexto(
                    "Ya tienes la última versión (v${installedVersionName()}).",
                )
            },
            "que aparezca el mensaje de ya actualizado",
        )
        assertTrue(
            "sin versión mayor no debe salir el popup",
            !existeTexto("Nueva versión disponible"),
        )
        assertEquals("nada se descarga si ya está actualizado", 0, fuente.openCalls)
        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el chequeo persista en BD",
        )
        captura("actualizacion-manual-al-dia")
    }

    @Test
    fun sinManifiestoMuestraErrorDeConexion() {
        val fuente = FakeDownloadSource(datosEjemplo())
        abrirConfiguracion(
            cuerpoManifiesto = null,
            fuenteDescarga = fuente,
            puedeInstalar = true,
        )

        esperar({ existeTexto("Buscar actualización") }, "que aparezca el botón")
        assertTrue("click en «Buscar actualización»", clickPorTexto("Buscar actualización"))
        esperar(
            {
                existeTexto(
                    "No se pudo comprobar si hay actualizaciones. " +
                        "Revisa tu conexión e inténtalo de nuevo.",
                )
            },
            "que aparezca el error de conexión",
        )
        assertTrue(
            "sin manifiesto no debe salir el popup",
            !existeTexto("Nueva versión disponible"),
        )
        assertEquals("nada se descarga sin manifiesto", 0, fuente.openCalls)
        esperarRepo(
            { repo().lastUpdateCheckEpochMs.first() > 0L },
            "que el intento persista en BD como en el shell",
        )
    }

    @Test
    fun sinPermisoMuestraDialogoYNoDescargaNiAbreElInstalador() {
        val fuente = FakeDownloadSource(datosEjemplo())
        abrirConfiguracion(
            cuerpoManifiesto = manifiesto(versionCode = 2_000_000, versionName = "9.9.9"),
            fuenteDescarga = fuente,
            puedeInstalar = false,
        )

        esperar({ existeTexto("Buscar actualización") }, "que aparezca el botón")
        assertTrue("click en «Buscar actualización»", clickPorTexto("Buscar actualización"))
        esperar({ existeTexto("Nueva versión disponible") }, "que aparezca el popup")
        assertTrue("click en «Actualizar»", clickPorTexto("Actualizar"))

        esperar({ existeTexto("Permiso necesario") }, "que aparezca el diálogo de permiso")
        assertTrue("el diálogo ofrece «Abrir ajustes»", existeTexto("Abrir ajustes"))
        assertTrue("el diálogo ofrece «Cancelar»", existeTexto("Cancelar"))
        captura("actualizacion-manual-permiso")

        repeat(10) {
            pump()
            Thread.sleep(30)
        }
        assertEquals(
            "sin permiso NO debe descargarse (la fuente ni se abre)",
            0,
            fuente.openCalls,
        )
        assertNull(
            "sin permiso no debe abrirse el instalador",
            siguienteIntentLanzado(),
        )

        assertTrue("click en «Cancelar»", clickPorTexto("Cancelar"))
        esperar({ !existeTexto("Permiso necesario") }, "que «Cancelar» cierre el diálogo")
        assertEquals("tras cancelar sigue sin descargarse", 0, fuente.openCalls)
    }
}
