package com.dblife.app.system.update

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga del APK de una actualización dentro de la propia app, para
 * que la UI pueda abrir después el instalador del sistema sobre el
 * fichero local ([ApkInstaller.openInstaller]) en vez de mandar al
 * navegador (comportamiento anterior del botón «Actualizar»).
 *
 * Contrato para la UI (no cambiar sin avisar):
 * ```kotlin
 * val downloader = ApkDownloader(context)
 * when (val r = downloader.downloadApk(info.downloadUrl, info.latestVersionName) { d, t ->
 *     // progreso: se invoca en Dispatchers.IO (ver abajo)
 * }) {
 *     is ApkDownloadResult.Success -> ApkInstaller().openInstaller(ctx, r.file)
 *     is ApkDownloadResult.Failure -> pintar el texto de r.error (abajo)
 * }
 * ```
 *
 * - Llamar desde una corrutina: el trabajo bloqueante ya va a
 *   `Dispatchers.IO`; la función es `suspend` y cancelable.
 * - `onProgress` se invoca **en el hilo IO**, con el acumulado en bytes
 *   y el total (`-1` si el servidor no anuncia tamaño). La UI debe
 *   saltar a Main (o guardar en un `State`/`snapshotFlow` tolerante)
 *   antes de pintar. El progreso es monotónico creciente.
 * - Cancelar la corrutina (p. ej. el `Job` de un `rememberCoroutineScope`)
 *   borra el parcial y **propaga** [CancellationException]: la UI debe
 *   capturarla si trata el abandono como un resultado válido (cancelar
 *   no es un error de descarga). Es la única excepción que sale de aquí.
 * - Nunca descarga a medias «con éxito»: escribe a
 *   `dblife-<versión>.apk.part` en `cacheDir/updates/` y lo renombra al
 *   terminar bien; ante cualquier fallo, cancelación o exceso de
 *   tamaño, el parcial se borra y no queda rastro en disco.
 * - Solo `https` con host (misma validación que [UpdateChecker]); el
 *   resto es [ApkDownloadError.InvalidUrl] sin tocar la red.
 * - Cap de seguridad [MAX_APK_BYTES] (100 MB): si el total anunciado o
 *   lo ya bajado lo supera, [ApkDownloadError.TooLarge]. Un APK real
 *   ronda 15 MB; el cap solo corta abusos.
 * - Textos en español sugeridos para pintar según el error (la UI los
 *   pone como recursos propios): InvalidUrl «La dirección de descarga
 *   no es válida.»; Http «El servidor de descargas no respondió
 *   (código <code>).»; TooLarge «El archivo descargado es demasiado
 *   grande.»; EmptyResponse «La descarga venía vacía.»; Network «Sin
 *   conexión o la descarga se cortó. Inténtalo de nuevo.»; Io «No se
 *   pudo guardar la actualización en el móvil.»
 */
class ApkDownloader(
    context: Context,
    private val source: ApkDownloadSource = HttpApkDownloadSource(),
    private val maxBytes: Long = MAX_APK_BYTES,
) {
    /** Solo se guarda la `applicationContext`: nada de retener Activities. */
    private val appContext: Context = context.applicationContext

    suspend fun downloadApk(
        url: String,
        apkVersionName: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        if (!url.isHttpsUrl()) {
            return@withContext ApkDownloadResult.Failure(ApkDownloadError.InvalidUrl)
        }
        val opened = try {
            source.open(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext ApkDownloadResult.Failure(
                ApkDownloadError.Network(e.message),
            )
        }
        when (opened) {
            is ApkStreamOpenResult.HttpError -> ApkDownloadResult.Failure(
                ApkDownloadError.Http(opened.code),
            )
            is ApkStreamOpenResult.Failure -> ApkDownloadResult.Failure(
                ApkDownloadError.Network(opened.detail),
            )
            is ApkStreamOpenResult.Opened -> downloadToDisk(opened, apkVersionName, onProgress)
        }
    }

    /**
     * Copia el flujo abierto al parcial y lo renombra al final. Se
     * ejecuta ya dentro de `Dispatchers.IO` (lo pone [downloadApk]).
     */
    private suspend fun downloadToDisk(
        opened: ApkStreamOpenResult.Opened,
        apkVersionName: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApkDownloadResult {
        val dir = File(appContext.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs()) {
            closeQuietly(opened.stream)
            return ApkDownloadResult.Failure(
                ApkDownloadError.Io("No se pudo crear la carpeta de descargas"),
            )
        }
        if (opened.totalBytes > maxBytes) {
            closeQuietly(opened.stream)
            return ApkDownloadResult.Failure(ApkDownloadError.TooLarge)
        }

        val finalFile = File(dir, apkFileNameForVersion(apkVersionName))
        val partialFile = File(dir, finalFile.name + PARTIAL_SUFFIX)
        partialFile.delete() // resto de un intento anterior: se empieza limpio

        var downloaded = 0L
        var failure: ApkDownloadError? = null
        try {
            partialFile.outputStream().use { out ->
                opened.stream.use { input ->
                    val buffer = ByteArray(CHUNK_BYTES)
                    while (failure == null) {
                        currentCoroutineContext().ensureActive()
                        val read = try {
                            input.read(buffer)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failure = ApkDownloadError.Network(e.message)
                            -1
                        }
                        if (read < 0) break
                        if (read == 0) continue
                        downloaded += read
                        if (downloaded > maxBytes) {
                            failure = ApkDownloadError.TooLarge
                            break
                        }
                        try {
                            out.write(buffer, 0, read)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failure = ApkDownloadError.Io(e.message)
                            break
                        }
                        onProgress(downloaded, opened.totalBytes)
                    }
                }
            }
        } catch (e: CancellationException) {
            partialFile.delete()
            throw e
        } catch (e: Exception) {
            if (failure == null) failure = ApkDownloadError.Io(e.message)
        }
        // Si el Job se canceló justo al terminar la copia (EOF), no se
        // renombra: cancelar no debe dejar el APK final en caché.
        try {
            currentCoroutineContext().ensureActive()
        } catch (e: CancellationException) {
            partialFile.delete()
            throw e
        }

        failure?.let {
            partialFile.delete()
            return ApkDownloadResult.Failure(it)
        }
        if (downloaded == 0L) {
            partialFile.delete()
            return ApkDownloadResult.Failure(ApkDownloadError.EmptyResponse)
        }
        if (opened.totalBytes >= 0L && downloaded != opened.totalBytes) {
            partialFile.delete()
            return ApkDownloadResult.Failure(
                ApkDownloadError.Network(
                    "Descarga incompleta: $downloaded de ${opened.totalBytes} bytes",
                ),
            )
        }
        if (finalFile.exists()) finalFile.delete()
        if (!partialFile.renameTo(finalFile)) {
            partialFile.delete()
            return ApkDownloadResult.Failure(
                ApkDownloadError.Io("No se pudo guardar el archivo descargado"),
            )
        }
        return ApkDownloadResult.Success(finalFile, downloaded)
    }

    private fun closeQuietly(stream: InputStream) {
        try {
            stream.close()
        } catch (e: Exception) {
            // Cerrar es limpieza: un cierre fallido no cambia el resultado.
        }
    }

    companion object {
        /** Carpeta dentro de `cacheDir` donde vive el APK descargado. */
        const val UPDATES_DIR_NAME = "updates"

        /** Sufijo del fichero temporal mientras dura la descarga. */
        const val PARTIAL_SUFFIX = ".part"

        /** Cap de seguridad: 100 MB (un APK real ronda 15 MB). */
        const val MAX_APK_BYTES: Long = 100L * 1024L * 1024L
    }
}

/** Resultado de una descarga. Nunca llega como excepción (salvo cancelación). */
sealed interface ApkDownloadResult {
    /** Éxito: [file] es el APK completo en `cacheDir/updates/`, listo para instalar. */
    data class Success(val file: File, val downloadedBytes: Long) : ApkDownloadResult

    /** Fallo legible por tipo; el parcial ya se ha borrado. */
    data class Failure(val error: ApkDownloadError) : ApkDownloadResult
}

/** Errores tipados de la descarga, para que la UI pinte el texto adecuado. */
sealed interface ApkDownloadError {
    /** URL no `https` válida (o en blanco): no se tocó la red. */
    data object InvalidUrl : ApkDownloadError

    /** El servidor respondió un código HTTP distinto de 200. */
    data class Http(val code: Int) : ApkDownloadError

    /** Supera el cap de tamaño (anunciado o ya bajado). */
    data object TooLarge : ApkDownloadError

    /** La respuesta venía vacía (0 bytes). */
    data object EmptyResponse : ApkDownloadError

    /** Sin conexión, timeout, corte a mitad o descarga incompleta. */
    data class Network(val detail: String?) : ApkDownloadError

    /** No se pudo escribir/renombrar el fichero en el móvil. */
    data class Io(val detail: String?) : ApkDownloadError
}

/**
 * Apertura del flujo de bytes, inyectable para tests sin red (mismo
 * papel que `UpdateFetcher` del checker). La implementación real es
 * [HttpApkDownloadSource]; las dobles de test devuelven flujos en
 * memoria. Quien abre es responsable de lo que pasa hasta entregar el
 * flujo; quien lo recibe ([ApkDownloader]) lo cierra siempre.
 */
fun interface ApkDownloadSource {
    suspend fun open(url: String): ApkStreamOpenResult
}

/** Resultado de abrir la descarga en la fuente. */
sealed interface ApkStreamOpenResult {
    /** Flujo listo para copiar; [totalBytes] es -1 si el servidor no lo anuncia. */
    data class Opened(val stream: InputStream, val totalBytes: Long) : ApkStreamOpenResult

    /** El servidor respondió un código HTTP distinto de 200. */
    data class HttpError(val code: Int) : ApkStreamOpenResult

    /** Fallo al abrir (URL no https, DNS, timeout, sin conexión…). */
    data class Failure(val detail: String?) : ApkStreamOpenResult
}

/**
 * Fuente real con [HttpURLConnection] (sin dependencias nuevas):
 * - Solo URLs `https` con host; el resto es [ApkStreamOpenResult.Failure]
 *   sin tocar la red (el [ApkDownloader] ya lo valida antes, esto es
 *   defensa en profundidad para quien use la fuente suelta).
 * - Sigue redirects de forma explícita y solo vale la respuesta 200.
 * - Timeouts holgados para un APK de ~15 MB: 15 s para conectar y
 *   30 s de lectura (por lectura, no totales: una descarga lenta pero
 *   viva no se corta; solo una conexión muerta agota el timeout).
 * - Entrega `[totalBytes] = contentLengthLong` (-1 si el servidor no
 *   anuncia tamaño) y el flujo abierto; el llamante lo cierra.
 * - Ante un error tras abrir la conexión, desconecta; en éxito no
 *   desconecta hasta que el flujo se cierra (lo hace el llamante).
 * Nunca lanza salvo [CancellationException].
 */
class HttpApkDownloadSource : ApkDownloadSource {

    override suspend fun open(url: String): ApkStreamOpenResult =
        withContext(Dispatchers.IO) { openBlocking(url) }

    private fun openBlocking(url: String): ApkStreamOpenResult {
        if (!url.isHttpsUrl()) {
            return ApkStreamOpenResult.Failure("La URL de descarga no es https válida")
        }
        val connection: HttpURLConnection = try {
            URL(url).openConnection() as? HttpURLConnection
                ?: return ApkStreamOpenResult.Failure("No se pudo abrir la conexión")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return ApkStreamOpenResult.Failure(e.message)
        }
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "GET"
            // Por defecto HttpURLConnection ya sigue redirects; se deja
            // explícito para que no dependa de un ajuste global (las
            // releases de GitHub redirigen al asset).
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                connection.disconnect()
                ApkStreamOpenResult.HttpError(code)
            } else if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                // Tras seguir redirects, la URL final debe seguir siendo https.
                connection.disconnect()
                ApkStreamOpenResult.Failure("La descarga redirigió a una dirección no segura")
            } else {
                ApkStreamOpenResult.Opened(
                    stream = connection.inputStream,
                    totalBytes = connection.contentLengthLong,
                )
            }
        } catch (e: CancellationException) {
            connection.disconnect()
            throw e
        } catch (e: Exception) {
            connection.disconnect()
            ApkStreamOpenResult.Failure(e.message)
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
    }
}

/**
 * Nombre del APK en disco: `dblife-<versión>.apk`, con la versión
 * higienizada (el `latestVersionName` viene del manifiesto remoto: no
 * se aceptan separadores de ruta ni sorpresas). Todo carácter que no
 * sea letra, dígito, `.`, `-` o `_` pasa a `_`; se recortan esos
 * separadores de los extremos y, si no queda nada, se usa
 * `sin-version`. Ej.: `"../evil 1.0"` → `dblife-evil_1.0.apk`.
 */
internal fun apkFileNameForVersion(apkVersionName: String): String {
    val clean = buildString(apkVersionName.length) {
        for (c in apkVersionName.trim()) {
            append(if (c.isLetterOrDigit() || c == '.' || c == '-' || c == '_') c else '_')
        }
    }.trim('.', '-', '_').take(MAX_VERSION_CHARS).trimEnd('.', '-', '_')
    val safeVersion = clean.ifBlank { FALLBACK_VERSION }
    return "dblife-$safeVersion.apk"
}

private const val CHUNK_BYTES = 64 * 1024
private const val MAX_VERSION_CHARS = 48
private const val FALLBACK_VERSION = "sin-version"
