package com.dblife.app.system.update

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import java.io.File

/**
 * Tests de [ApkInstaller] con Robolectric: el permiso de instalación se
 * fija con el proveedor inyectado (Robolectric no expone un setter para
 * `canRequestPackageInstalls`), la URI `content://` también se inyecta
 * (AndroidX `FileProvider` compara rutas con `'/'` literal y en un host
 * Windows —donde las rutas usan `\`— `getUriForFile` siempre falla; en
 * Android el separador es `/` y el camino real no se ve afectado) y los
 * intents lanzados se capturan con el shadow de la [Application]. Nada
 * de instaladores reales: el shadow registra el intent sin resolverlo.
 * Lo inyectado sustituye construcción de URI y permiso; lo probado es
 * el cableado del intent (action, tipo, flags y datos) y los outcomes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApkInstallerTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val application: Application
        get() = ApplicationProvider.getApplicationContext()

    private val updatesDir: File
        get() = File(context.cacheDir, ApkDownloader.UPDATES_DIR_NAME)

    private lateinit var apkFile: File

    @Before
    fun creaApkDeEjemplo() {
        updatesDir.mkdirs()
        apkFile = File(updatesDir, "dblife-0.8.0.apk")
        apkFile.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
    }

    @After
    fun borraDirectorio() {
        updatesDir.deleteRecursively()
    }

    private fun nextStartedActivity(): Intent? =
        Shadows.shadowOf(application).nextStartedActivity

    /** URI `content://` falsa con la misma forma que daría el FileProvider real. */
    private val fakeFileUriProvider: (Context, File) -> Uri = { context, file ->
        Uri.parse(
            "content://${context.packageName}.fileprovider/updates/${file.name}",
        )
    }

    // ------------------------------------------------------------------
    // Con permiso: se abre el instalador del sistema
    // ------------------------------------------------------------------

    @Test
    fun conPermisoAbreElInstaladorConIntentCorrecto() {
        val installer = ApkInstaller(
            canRequestInstallsProvider = { true },
            fileUriProvider = fakeFileUriProvider,
        )

        assertTrue(installer.canRequestInstalls(context))
        val outcome = installer.openInstaller(context, apkFile)

        assertEquals(ApkInstallOutcome.InstallerOpened, outcome)
        val intent = nextStartedActivity()
        assertNotNull("debió lanzarse el intent del instalador", intent)
        intent!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(
            "application/vnd.android.package-archive",
            intent.type,
        )
        val flagsEsperadas =
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        assertEquals(flagsEsperadas, intent.flags and flagsEsperadas)
        val uri: Uri = intent.data!!
        assertEquals("content", uri.scheme)
        assertEquals("com.dblife.app.fileprovider", uri.authority)
        assertTrue(
            "la ruta debe ser la del APK en updates/: ${uri.path}",
            uri.path?.endsWith("/updates/dblife-0.8.0.apk") == true,
        )
    }

    @Test
    fun authorityDelFileProviderEsLaDeLaApp() {
        val installer = ApkInstaller(
            canRequestInstallsProvider = { true },
            fileUriProvider = fakeFileUriProvider,
        )

        installer.openInstaller(context, apkFile)

        val intent = nextStartedActivity()
        assertNotNull(intent)
        assertEquals(
            "com.dblife.app.fileprovider",
            intent!!.data?.authority,
        )
    }

    @Test
    fun ficheroInexistenteConPermisoDevuelveErrorSinLanzarIntent() {
        val installer = ApkInstaller(
            canRequestInstallsProvider = { true },
            fileUriProvider = fakeFileUriProvider,
        )
        val ausente = File(updatesDir, "dblife-no-existe.apk")

        val outcome = installer.openInstaller(context, ausente)

        assertTrue(outcome is ApkInstallOutcome.Error)
        assertNull(nextStartedActivity())
    }

    // ------------------------------------------------------------------
    // Sin permiso: NO se intenta ACTION_VIEW
    // ------------------------------------------------------------------

    @Test
    fun sinPermisoDevuelveNeedsInstallPermissionYNoLanzaIntent() {
        val installer = ApkInstaller(
            canRequestInstallsProvider = { false },
            fileUriProvider = fakeFileUriProvider,
        )

        assertFalse(installer.canRequestInstalls(context))
        val outcome = installer.openInstaller(context, apkFile)

        assertEquals(ApkInstallOutcome.NeedsInstallPermission, outcome)
        assertNull(
            "sin permiso no debe lanzarse ningún intent",
            nextStartedActivity(),
        )
    }

    // ------------------------------------------------------------------
    // Ajustes de «instalar apps desconocidas»
    // ------------------------------------------------------------------

    @Test
    fun ajustesAbreManageUnknownAppSourcesConElPackage() {
        val installer = ApkInstaller(
            canRequestInstallsProvider = { false },
            fileUriProvider = fakeFileUriProvider,
        )

        val lanzado = installer.openInstallPermissionSettings(context)

        assertTrue(lanzado)
        val intent = nextStartedActivity()
        assertNotNull(intent)
        intent!!
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals("package:com.dblife.app", intent.dataString)
        assertTrue(
            intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0,
        )
    }

    // ------------------------------------------------------------------
    // Proveedor por defecto contra Robolectric (sin excepción)
    // ------------------------------------------------------------------

    @Test
    fun proveedorPorDefectoNoLanzaBajoRobolectric() {
        // El valor bajo Robolectric no es representativo del móvil real;
        // solo se exige que la llamada no lance (el camino real se fija
        // con el proveedor inyectado en el resto de tests).
        ApkInstaller().canRequestInstalls(context)
    }
}
