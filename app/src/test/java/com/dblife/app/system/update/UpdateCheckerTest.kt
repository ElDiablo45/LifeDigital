package com.dblife.app.system.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests del chequeo de actualización (Task 3), sin red: el fetcher es
 * falso y devuelve el cuerpo dado (o falla). El parseo usa `org.json`
 * de Robolectric (el stub de `android.jar` no corre en tests JVM puros
 * y no se añaden dependencias nuevas). La decisión se prueba separada,
 * como quedó en la API: [shouldCheckNow] manda sobre cuándo comprobar
 * y [shouldShowUpdate] solo sobre mostrar (versión/descartado).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateCheckerTest {

    /** Fetcher falso: anota la URL pedida y devuelve/falla según lo dado. */
    private class FakeFetcher(
        private val body: String?,
        private val error: Throwable? = null,
    ) : UpdateFetcher {
        var requestedUrl: String? = null

        override suspend fun fetch(url: String): String? {
            requestedUrl = url
            error?.let { throw it }
            return body
        }
    }

    private fun checkerFor(body: String?): Pair<UpdateChecker, FakeFetcher> {
        val fetcher = FakeFetcher(body)
        return UpdateChecker(fetcher) to fetcher
    }

    private fun manifestJson(
        latestVersionCode: String = "3",
        latestVersionName: String = "\"0.8.0\"",
        downloadUrl: String =
            "\"https://github.com/ElDiablo45/LifeDigital/releases/download/" +
                "v0.8/dblife-v0.8.0.apk\"",
        releaseNotes: String = "\"Arreglos y pueblo nuevo.\"",
        extraFields: String = "",
    ): String =
        """
        {
          "latestVersionCode": $latestVersionCode,
          "latestVersionName": $latestVersionName,
          "downloadUrl": $downloadUrl,
          "releaseNotes": $releaseNotes$extraFields
        }
        """.trimIndent()

    private val validJson = manifestJson()

    private val infoEjemplo = UpdateInfo(
        latestVersionCode = 3,
        latestVersionName = "0.8.0",
        downloadUrl =
            "https://github.com/ElDiablo45/LifeDigital/releases/download/" +
                "v0.8/dblife-v0.8.0.apk",
        releaseNotes = "Arreglos y pueblo nuevo.",
    )

    // ------------------------------------------------------------------
    // Parseo (vía fetchLatest con fetcher falso)
    // ------------------------------------------------------------------

    @Test
    fun manifiestoValidoSeParseaConSusCuatroCampos() = runBlocking {
        val (checker, fetcher) = checkerFor(validJson)

        assertEquals(infoEjemplo, checker.fetchLatest())
        assertEquals(UpdateChecker.DEFAULT_MANIFEST_URL, fetcher.requestedUrl)
    }

    @Test
    fun urlPorDefectoEsLaDelManifiestoPublicoEnMain() {
        assertEquals(
            "https://raw.githubusercontent.com/ElDiablo45/LifeDigital/main/" +
                "update-manifest.json",
            UpdateChecker.DEFAULT_MANIFEST_URL,
        )
    }

    @Test
    fun manifiestoConCamposExtraSeAceptaIgnorandolos() = runBlocking {
        val (checker, _) = checkerFor(
            manifestJson(extraFields = ",\n  \"minSdk\": 26"),
        )

        assertEquals(infoEjemplo, checker.fetchLatest())
    }

    @Test
    fun fetcherQueDevuelveNullDaNull() = runBlocking {
        val (checker, _) = checkerFor(null)

        assertNull(checker.fetchLatest())
    }

    @Test
    fun fetcherQueLanzaDaNullYFetchLatestNuncaLanza() = runBlocking {
        val checker = UpdateChecker(
            FakeFetcher(null, error = IllegalStateException("sin red")),
        )

        assertNull(checker.fetchLatest())
    }

    @Test
    fun jsonRotoDaNull() = runBlocking {
        for (body in listOf("", "   ", "no es json", "{", """[1, 2, 3]""", "\"texto\"")) {
            val (checker, _) = checkerFor(body)
            assertNull("cuerpo: $body", checker.fetchLatest())
        }
    }

    @Test
    fun faltaAlgunCampoDaNull() = runBlocking {
        val withoutEachField = listOf(
            // Sin latestVersionCode.
            """{"latestVersionName": "0.8.0", "downloadUrl": "https://example.com/a.apk", "releaseNotes": "x"}""",
            // Sin latestVersionName.
            """{"latestVersionCode": 3, "downloadUrl": "https://example.com/a.apk", "releaseNotes": "x"}""",
            // Sin downloadUrl.
            """{"latestVersionCode": 3, "latestVersionName": "0.8.0", "releaseNotes": "x"}""",
            // Sin releaseNotes.
            """{"latestVersionCode": 3, "latestVersionName": "0.8.0", "downloadUrl": "https://example.com/a.apk"}""",
        )
        for (body in withoutEachField) {
            val (checker, _) = checkerFor(body)
            assertNull("cuerpo: $body", checker.fetchLatest())
        }
    }

    @Test
    fun tiposRarosDanNullSinCoercionar() = runBlocking {
        val casos = listOf(
            // latestVersionCode como texto o decimal: no se coerciona.
            manifestJson(latestVersionCode = "\"3\""),
            manifestJson(latestVersionCode = "3.0"),
            manifestJson(latestVersionCode = "true"),
            manifestJson(latestVersionCode = "null"),
            // latestVersionName como número.
            manifestJson(latestVersionName = "8"),
            // downloadUrl como número.
            manifestJson(downloadUrl = "42"),
            // releaseNotes como array / objeto / null.
            manifestJson(releaseNotes = "[\"x\"]"),
            manifestJson(releaseNotes = "{\"texto\": \"x\"}"),
            manifestJson(releaseNotes = "null"),
        )
        for (body in casos) {
            val (checker, _) = checkerFor(body)
            assertNull("cuerpo: $body", checker.fetchLatest())
        }
    }

    @Test
    fun versionCodeNoPositivoOFueraDeRangoDaNull() = runBlocking {
        for (code in listOf("0", "-1", "3000000000")) {
            val (checker, _) = checkerFor(manifestJson(latestVersionCode = code))
            assertNull("código: $code", checker.fetchLatest())
        }
    }

    @Test
    fun downloadUrlNoHttpsDaNull() = runBlocking {
        for (url in listOf(
            "http://github.com/ElDiablo45/LifeDigital/releases/download/v0.8/dblife-v0.8.0.apk",
            "ftp://example.com/a.apk",
            "https://",
            "github.com/x.apk",
        )) {
            val (checker, _) = checkerFor(manifestJson(downloadUrl = "\"$url\""))
            assertNull("url: $url", checker.fetchLatest())
        }
    }

    @Test
    fun nombreUrlONotasEnBlancoDanNull() = runBlocking {
        val casos = listOf(
            manifestJson(latestVersionName = "\"   \""),
            manifestJson(downloadUrl = "\"\""),
            manifestJson(releaseNotes = "\"  \""),
        )
        for (body in casos) {
            val (checker, _) = checkerFor(body)
            assertNull("cuerpo: $body", checker.fetchLatest())
        }
    }

    // ------------------------------------------------------------------
    // HttpUpdateFetcher: rechazo sin tocar la red
    // ------------------------------------------------------------------

    @Test
    fun httpFetcherRechazaUrlsNoHttpsSinRed() = runBlocking {
        val fetcher = HttpUpdateFetcher()

        assertNull(fetcher.fetch("http://example.com/update-manifest.json"))
        assertNull(fetcher.fetch("ftp://example.com/x"))
        assertNull(fetcher.fetch(""))
        assertNull(fetcher.fetch("://sin-esquema"))
        assertNull(fetcher.fetch("https://"))
    }

    // ------------------------------------------------------------------
    // shouldShowUpdate: solo versión instalada vs descartada
    // ------------------------------------------------------------------

    @Test
    fun sinInfoNuncaMuestra() {
        assertFalse(shouldShowUpdate(installedVersionCode = 2, dismissedVersionCode = 0, info = null))
    }

    @Test
    fun mismaVersionOMenorQueLaInstaladaNoMuestra() {
        // Instalada 2 (la build actual): la última es la misma (2)…
        assertFalse(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 0,
                info = infoEjemplo.copy(latestVersionCode = 2),
            ),
        )
        // …o menor (1).
        assertFalse(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 0,
                info = infoEjemplo.copy(latestVersionCode = 1),
            ),
        )
    }

    @Test
    fun versionDescartadaNoVuelveAMostrar() {
        // Descartada la 3 con «Más tarde»: no reaparece para esa versión…
        assertFalse(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 3,
                info = infoEjemplo,
            ),
        )
        // …ni si el descartado fuera mayor que la última.
        assertFalse(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 4,
                info = infoEjemplo,
            ),
        )
    }

    @Test
    fun versionMasNuevaNoDescartadaSiMuestra() {
        // 3 > instalada 2 y > descartada 0 (nada descartado todavía).
        assertTrue(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 0,
                info = infoEjemplo,
            ),
        )
        // Y una aún más nueva sí avisa aunque la 3 quedara descartada.
        assertTrue(
            shouldShowUpdate(
                installedVersionCode = 2,
                dismissedVersionCode = 3,
                info = infoEjemplo.copy(latestVersionCode = 4),
            ),
        )
    }

    // ------------------------------------------------------------------
    // shouldCheckNow: throttle de 24 h
    // ------------------------------------------------------------------

    private val ahora = 1_796_428_800_000L

    @Test
    fun sinChequeoPrevioSiempreTocaComprobar() {
        assertTrue(shouldCheckNow(lastCheckEpochMs = 0L, nowEpochMs = ahora))
        assertTrue(shouldCheckNow(lastCheckEpochMs = 0L, nowEpochMs = 0L))
    }

    @Test
    fun antesDe24hNoTocaYALas24hExactasSi() {
        val ultima = ahora - UPDATE_CHECK_INTERVAL_MS

        assertFalse(shouldCheckNow(lastCheckEpochMs = ultima + 1, nowEpochMs = ahora))
        assertTrue(shouldCheckNow(lastCheckEpochMs = ultima, nowEpochMs = ahora))
        assertTrue(shouldCheckNow(lastCheckEpochMs = ultima - 1, nowEpochMs = ahora))
    }

    @Test
    fun relojAtrasNoAdelantaElChequeo() {
        assertFalse(shouldCheckNow(lastCheckEpochMs = ahora + 60_000, nowEpochMs = ahora))
    }
}
