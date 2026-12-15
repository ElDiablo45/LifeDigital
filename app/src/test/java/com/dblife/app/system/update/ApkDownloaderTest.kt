package com.dblife.app.system.update

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Tests de [ApkDownloader] sin red: la fuente de bytes es falsa
 * (flujos en memoria / que fallan / que se bloquean). El `Context` lo
 * aporta Robolectric solo para tener un `cacheDir` real donde mirar
 * qué parciales quedan o se borran.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApkDownloaderTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val updatesDir: File
        get() = File(context.cacheDir, ApkDownloader.UPDATES_DIR_NAME)

    @Before
    fun limpiaDirectorio() {
        updatesDir.deleteRecursively()
    }

    @After
    fun borraDirectorio() {
        updatesDir.deleteRecursively()
    }

    /** Fuente falsa: anota llamadas y devuelve el resultado dado (o lanza). */
    private class FakeSource(
        private val result: ApkStreamOpenResult? = null,
        private val error: Throwable? = null,
    ) : ApkDownloadSource {
        var openCalls = 0
        var requestedUrl: String? = null

        override suspend fun open(url: String): ApkStreamOpenResult {
            openCalls++
            requestedUrl = url
            error?.let { throw it }
            return result ?: ApkStreamOpenResult.Failure("sin resultado configurado")
        }
    }

    /** Flujo que entrega [failAfter] bytes y luego lanza [IOException]. */
    private class FailingInputStream(
        private val data: ByteArray,
        private val failAfter: Int,
    ) : InputStream() {
        private var pos = 0

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (pos >= failAfter) throw IOException("corte simulado")
            if (pos >= data.size) return -1
            val n = minOf(length, failAfter - pos, data.size - pos)
            System.arraycopy(data, pos, buffer, offset, n)
            pos += n
            return n
        }

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }
    }

    /**
     * Flujo cuya primera lectura espera a que el test la libere: permite
     * cancelar la corrutina con la descarga en pausa, a mitad del copiado.
     */
    private class BlockingInputStream(private val data: ByteArray) : InputStream() {
        val readStarted = CountDownLatch(1)
        val releaseRead = CountDownLatch(1)
        private var pos = 0
        private var blocked = false

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (!blocked) {
                blocked = true
                readStarted.countDown()
                releaseRead.await(10, TimeUnit.SECONDS)
            }
            if (pos >= data.size) return -1
            val n = minOf(length, data.size - pos)
            System.arraycopy(data, pos, buffer, offset, n)
            pos += n
            return n
        }

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }
    }

    private fun datosEjemplo(size: Int = 200_000): ByteArray =
        ByteArray(size) { (it % 251).toByte() }

    private val urlEjemplo =
        "https://github.com/ElDiablo45/LifeDigital/releases/download/" +
            "v0.8.0/dblife-v0.8.0.apk"

    // ------------------------------------------------------------------
    // Descarga correcta
    // ------------------------------------------------------------------

    @Test
    fun descargaCorrectaProgresoMonotonicoYContenidoIntegro() = runBlocking {
        val datos = datosEjemplo()
        val source = FakeSource(
            ApkStreamOpenResult.Opened(datos.inputStream(), datos.size.toLong()),
        )
        val downloader = ApkDownloader(context, source = source)
        val progreso = mutableListOf<Pair<Long, Long>>()

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0") { descargado, total ->
            progreso.add(descargado to total)
        }

        val exito = resultado as? ApkDownloadResult.Success
            ?: error("se esperaba Success y llegó $resultado")
        assertEquals(File(updatesDir, "dblife-0.8.0.apk"), exito.file)
        assertEquals(datos.size.toLong(), exito.downloadedBytes)
        assertTrue(exito.file.exists())
        assertTrue(datos.contentEquals(exito.file.readBytes()))
        assertFalse(
            "no debe quedar parcial .part",
            File(updatesDir, "dblife-0.8.0.apk.part").exists(),
        )
        assertEquals(1, source.openCalls)
        assertEquals(urlEjemplo, source.requestedUrl)

        // Progreso monotónico creciente y última llamada = (total, total).
        assertTrue(progreso.isNotEmpty())
        assertTrue(progreso.all { it.second == datos.size.toLong() })
        val descargados = progreso.map { it.first }
        assertEquals(descargados.sorted(), descargados)
        assertEquals(datos.size.toLong(), descargados.last())
    }

    @Test
    fun totalDesconocidoReportaMenosUnoEnElProgreso() = runBlocking {
        val datos = datosEjemplo(5_000)
        val source = FakeSource(
            ApkStreamOpenResult.Opened(datos.inputStream(), totalBytes = -1L),
        )
        val downloader = ApkDownloader(context, source = source)
        val progreso = mutableListOf<Pair<Long, Long>>()

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0") { d, t ->
            progreso.add(d to t)
        }

        assertTrue(resultado is ApkDownloadResult.Success)
        assertTrue(progreso.isNotEmpty())
        assertTrue(progreso.all { it.second == -1L })
        assertEquals(datos.size.toLong(), progreso.last().first)
    }

    // ------------------------------------------------------------------
    // Fallos a mitad, cancelación y parciales
    // ------------------------------------------------------------------

    @Test
    fun falloAMitadDeLaLecturaBorraElParcialYDevuelveNetwork() = runBlocking {
        val datos = datosEjemplo()
        val source = FakeSource(
            ApkStreamOpenResult.Opened(
                FailingInputStream(datos, failAfter = 4_096),
                totalBytes = datos.size.toLong(),
            ),
        )
        val downloader = ApkDownloader(context, source = source)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertTrue(fallo.error is ApkDownloadError.Network)
        assertTrue(
            "no debe quedar ni parcial ni final",
            updatesDir.list()?.isEmpty() ?: true,
        )
    }

    @Test
    fun cancelacionBorraElParcialYPropagaCancellationException() {
        val datos = datosEjemplo(10_000)
        val stream = BlockingInputStream(datos)
        val source = FakeSource(
            ApkStreamOpenResult.Opened(stream, totalBytes = datos.size.toLong()),
        )
        val downloader = ApkDownloader(context, source = source)

        runBlocking {
            // En IO: si corriera en el dispatcher de runBlocking, el
            // hilo del test quedaría bloqueado esperando el latch y la
            // corrutina nunca llegaría a empezar la lectura.
            val deferred = async(Dispatchers.IO) {
                downloader.downloadApk(urlEjemplo, "0.8.0")
            }
            assertTrue(
                "la lectura debió empezar",
                stream.readStarted.await(5, TimeUnit.SECONDS),
            )
            deferred.cancel()
            stream.releaseRead.countDown()
            try {
                deferred.await()
                fail("la cancelación debía propagarse como CancellationException")
            } catch (expected: CancellationException) {
                // Esperado: downloadApk nunca traga la cancelación.
            }
        }

        assertTrue(
            "no debe quedar ni parcial ni final tras cancelar",
            updatesDir.list()?.isEmpty() ?: true,
        )
    }

    // ------------------------------------------------------------------
    // Validación de URL y cap de tamaño (sin tocar la red/fuente)
    // ------------------------------------------------------------------

    @Test
    fun urlNoHttpsFallaSinAbrirLaFuente() = runBlocking {
        val source = FakeSource(
            ApkStreamOpenResult.Opened(datosEjemplo(10).inputStream(), 10L),
        )
        val downloader = ApkDownloader(context, source = source)

        for (url in listOf(
            "http://example.com/dblife.apk",
            "ftp://example.com/dblife.apk",
            "",
            "https://",
            "sin-esquema.apk",
        )) {
            val resultado = downloader.downloadApk(url, "0.8.0")
            val fallo = resultado as? ApkDownloadResult.Failure
                ?: error("url $url: se esperaba Failure y llegó $resultado")
            assertEquals("url $url", ApkDownloadError.InvalidUrl, fallo.error)
        }
        assertEquals("la fuente no debió abrirse nunca", 0, source.openCalls)
    }

    @Test
    fun capPorTotalConocidoFallaSinEscribirNada() = runBlocking {
        val datos = datosEjemplo(10_000)
        val source = FakeSource(
            ApkStreamOpenResult.Opened(datos.inputStream(), totalBytes = 10_000L),
        )
        val downloader = ApkDownloader(context, source = source, maxBytes = 1_024L)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertEquals(ApkDownloadError.TooLarge, fallo.error)
        assertTrue(updatesDir.list()?.isEmpty() ?: true)
    }

    @Test
    fun capDuranteLaDescargaFallaYBorraElParcial() = runBlocking {
        val datos = datosEjemplo(10_000)
        val source = FakeSource(
            ApkStreamOpenResult.Opened(datos.inputStream(), totalBytes = -1L),
        )
        val downloader = ApkDownloader(context, source = source, maxBytes = 1_024L)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertEquals(ApkDownloadError.TooLarge, fallo.error)
        assertTrue(updatesDir.list()?.isEmpty() ?: true)
    }

    @Test
    fun respuestaVaciaFallaSinDejarFichero() = runBlocking {
        val source = FakeSource(
            ApkStreamOpenResult.Opened(ByteArray(0).inputStream(), totalBytes = 0L),
        )
        val downloader = ApkDownloader(context, source = source)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertEquals(ApkDownloadError.EmptyResponse, fallo.error)
        assertTrue(updatesDir.list()?.isEmpty() ?: true)
    }

    // ------------------------------------------------------------------
    // Errores de la fuente, traducidos sin lanzar
    // ------------------------------------------------------------------

    @Test
    fun errorHttpDeLaFuenteSePropagaTipado() = runBlocking {
        val source = FakeSource(ApkStreamOpenResult.HttpError(404))
        val downloader = ApkDownloader(context, source = source)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertEquals(ApkDownloadError.Http(404), fallo.error)
        assertTrue(updatesDir.list()?.isEmpty() ?: true)
    }

    @Test
    fun excepcionDeLaFuenteSeTraduceANetworkSinLanzar() = runBlocking {
        val source = FakeSource(error = IOException("sin conexión"))
        val downloader = ApkDownloader(context, source = source)

        val resultado = downloader.downloadApk(urlEjemplo, "0.8.0")

        val fallo = resultado as? ApkDownloadResult.Failure
            ?: error("se esperaba Failure y llegó $resultado")
        assertTrue(fallo.error is ApkDownloadError.Network)
    }

    @Test
    fun fuenteRealRechazaUrlsNoHttpsSinRed() = runBlocking {
        val fuente = HttpApkDownloadSource()

        assertTrue(
            fuente.open("http://example.com/dblife.apk") is ApkStreamOpenResult.Failure,
        )
        assertTrue(fuente.open("") is ApkStreamOpenResult.Failure)
        assertTrue(fuente.open("https://") is ApkStreamOpenResult.Failure)
    }

    // ------------------------------------------------------------------
    // Nombre de fichero
    // ------------------------------------------------------------------

    @Test
    fun nombreDeFicheroIncluyeLaVersionYSanitizaSeparadores() {
        assertEquals("dblife-0.8.0.apk", apkFileNameForVersion("0.8.0"))
        assertEquals("dblife-evil_1.0.apk", apkFileNameForVersion("../evil 1.0"))
        assertEquals("dblife-sin-version.apk", apkFileNameForVersion("   "))
        assertFalse(apkFileNameForVersion("..\\..\\x").contains('/'))
        assertFalse(apkFileNameForVersion("..\\..\\x").contains('\\'))
    }
}
