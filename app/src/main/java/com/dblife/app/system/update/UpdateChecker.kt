package com.dblife.app.system.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Chequeo de actualización (Task 3 del sistema de versiones): único uso de
 * red de la app. Consiste en un GET al manifiesto público de versiones del
 * repo (`update-manifest.json` en `main`) y en comparar su
 * `latestVersionCode` contra el instalado. Sin datos del usuario, sin
 * identificadores, sin telemetría: cualquier fallo (sin red, 404 mientras
 * el repo siga privado, JSON raro) es silencio total y `null`.
 *
 * La UI consume exactamente esta API (no cambiarla sin avisar):
 * 1. Lee `lastUpdateCheckEpochMs` y `dismissedUpdateVersionCode` del
 *    repositorio y la hora actual (reloj del shell al abrir, tras la
 *    configuración inicial).
 * 2. Solo si [shouldCheckNow] es true: `UpdateChecker().fetchLatest()`
 *    en segundo plano (IO) y, al terminar el intento (haya info o fallo),
 *    persiste el nuevo `lastUpdateCheckEpochMs` para no reintentar hasta
 *    mañana.
 * 3. Muestra el diálogo solo si [shouldShowUpdate] es true con
 *    `BuildConfig.VERSION_CODE` y el descartado leído. «Más tarde» guarda
 *    `dismissedUpdateVersionCode = info.latestVersionCode`; «Actualizar»
 *    abre `info.downloadUrl` en el navegador.
 */
data class UpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
)

/**
 * Fuente del cuerpo del manifiesto, inyectable para tests sin red:
 * devuelve el cuerpo UTF-8 o `null` ante cualquier fallo. Nunca lanza
 * (salvo cancelación de la corrutina, que se propaga).
 */
fun interface UpdateFetcher {
    suspend fun fetch(url: String): String?
}

/**
 * Fetcher real con [HttpURLConnection] (sin dependencias nuevas):
 * - Solo URLs `https` (protocolo y host válidos); el resto es `null`
 *   sin tocar la red.
 * - Timeouts de conexión y lectura de 5 s; sigue redirects por el
 *   comportamiento por defecto de `HttpURLConnection`.
 * - Solo responde el cuerpo con código 200 (un 404 —p. ej. mientras el
 *   repo siga privado— es `null`) y con un tamaño acotado de 64 KB: si
 *   el cuerpo lo supera, `null`.
 * - Cierra el flujo y desconecta siempre; nunca lanza.
 * El trabajo bloqueante se mueve a IO, así puede llamarse desde la UI.
 */
class HttpUpdateFetcher : UpdateFetcher {

    override suspend fun fetch(url: String): String? =
        withContext(Dispatchers.IO) { fetchBlocking(url) }

    private fun fetchBlocking(url: String): String? {
        if (url.isBlank() || url.any { it.isWhitespace() }) return null
        val parsed = try {
            URL(url)
        } catch (e: Exception) {
            return null
        }
        if (!parsed.protocol.equals(HTTPS, ignoreCase = true)) return null
        if (parsed.host.isBlank()) return null

        var connection: HttpURLConnection? = null
        return try {
            connection = parsed.openConnection() as? HttpURLConnection ?: return null
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.requestMethod = "GET"
            // Por defecto HttpURLConnection ya sigue redirects; se deja
            // explícito para que no dependa de un ajuste global.
            connection.instanceFollowRedirects = true
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return null
            }
            val bytes = connection.inputStream.use { readBounded(it) }
                ?: return null
            bytes.toString(Charsets.UTF_8)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Lee como máximo [MAX_BODY_BYTES] bytes; null si el cuerpo lo supera. */
    private fun readBounded(stream: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(CHUNK_BYTES)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            out.write(buffer, 0, read)
            if (out.size() > MAX_BODY_BYTES) return null
        }
        return out.toByteArray()
    }

    private companion object {
        const val HTTPS = "https"
        const val TIMEOUT_MS = 5_000
        const val MAX_BODY_BYTES = 64 * 1024
        const val CHUNK_BYTES = 4 * 1024
    }
}

/**
 * Baja y parsea el manifiesto de versiones. Nunca lanza: fetcher que
 * devuelve `null`, fetcher que falla o JSON que no pasa la validación
 * defensiva ([parseManifest]) se traducen en `null`.
 */
class UpdateChecker(
    private val fetcher: UpdateFetcher = HttpUpdateFetcher(),
    private val manifestUrl: String = DEFAULT_MANIFEST_URL,
) {
    suspend fun fetchLatest(): UpdateInfo? {
        val body = try {
            fetcher.fetch(manifestUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        } ?: return null
        return parseManifest(body)
    }

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://raw.githubusercontent.com/ElDiablo45/LifeDigital/main/update-manifest.json"
    }
}

/**
 * Parseo defensivo del manifiesto con `org.json` (incluido en Android;
 * en los tests JVM lo aporta Robolectric, sin dependencias nuevas).
 * Devuelve `null` ante cualquier rareza: JSON roto o no-objeto, falta
 * algún campo, tipos raros (p. ej. `latestVersionCode` como texto o
 * como decimal: no se coercionan), `latestVersionCode <= 0` o fuera del
 * rango de [Int], nombre/url/notas en blanco, o `downloadUrl` que no
 * sea `https` con host válido. Los campos extra se ignoran, para poder
 * añadir campos al manifiesto sin romper las builds antiguas.
 */
private fun parseManifest(body: String): UpdateInfo? {
    return try {
        val manifest = JSONObject(body)

        val latestVersionCode = when (val raw = manifest.opt("latestVersionCode")) {
            is Int -> raw
            is Long -> if (raw in Int.MIN_VALUE..Int.MAX_VALUE) raw.toInt() else return null
            else -> return null
        }
        if (latestVersionCode <= 0) return null

        val latestVersionName = manifest.requiredNonBlankString("latestVersionName")
            ?: return null
        val downloadUrl = manifest.requiredNonBlankString("downloadUrl")
            ?: return null
        if (!downloadUrl.isHttpsUrl()) return null
        val releaseNotes = manifest.requiredNonBlankString("releaseNotes")
            ?: return null

        UpdateInfo(
            latestVersionCode = latestVersionCode,
            latestVersionName = latestVersionName,
            downloadUrl = downloadUrl,
            releaseNotes = releaseNotes,
        )
    } catch (e: Exception) {
        null
    }
}

/** String obligatorio y no en blanco (tras recortar); otro tipo o ausente → null. */
private fun JSONObject.requiredNonBlankString(name: String): String? {
    val raw = opt(name) as? String ?: return null
    return raw.trim().ifEmpty { null }
}

/**
 * URL `https` sin espacios y con host; cualquier otra cosa, false.
 * `internal` (antes `private` de este fichero) para compartir la misma
 * validación defensiva con la descarga del APK ([ApkDownloader]) sin
 * duplicarla; la API pública de este fichero no cambia.
 */
internal fun String.isHttpsUrl(): Boolean {
    if (any { it.isWhitespace() }) return false
    return try {
        val parsed = URL(this)
        parsed.protocol.equals("https", ignoreCase = true) && parsed.host.isNotBlank()
    } catch (e: Exception) {
        false
    }
}

/** Intervalo mínimo entre chequeos del manifiesto: 24 h en ms. */
const val UPDATE_CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L

/**
 * Throttle del chequeo: ¿toca volver a bajar el manifiesto?
 * `lastCheckEpochMs <= 0` (nunca comprobado: la BD guarda 0 sin fila)
 * comprueba siempre; en caso contrario, solo cuando han pasado al
 * menos 24 h desde el último intento. Si el reloj va hacia atrás
 * (`nowEpochMs < lastCheckEpochMs`), la diferencia es negativa y no
 * comprueba: un salto de hora no adelanta el chequeo.
 */
fun shouldCheckNow(lastCheckEpochMs: Long, nowEpochMs: Long): Boolean {
    if (lastCheckEpochMs <= 0L) return true
    return nowEpochMs - lastCheckEpochMs >= UPDATE_CHECK_INTERVAL_MS
}

/**
 * Decisión de mostrar el diálogo: versión más nueva que la instalada y
 * que la última descartada con «Más tarde». Sin throttle a propósito:
 * la guarda de 24 h decide CUÁNDO se comprueba ([shouldCheckNow]) y
 * esta función solo decide si, con la info ya bajada, hay que mostrar.
 * (Mezclar ambas mezclaría el «una vez al día» con el «hay que avisar»:
 * tras persistir el timestamp del chequeo recién hecho, la versión
 * nueva dejaría de mostrarse.)
 */
fun shouldShowUpdate(
    installedVersionCode: Int,
    dismissedVersionCode: Int,
    info: UpdateInfo?,
): Boolean =
    info != null &&
        info.latestVersionCode > installedVersionCode &&
        info.latestVersionCode > dismissedVersionCode
