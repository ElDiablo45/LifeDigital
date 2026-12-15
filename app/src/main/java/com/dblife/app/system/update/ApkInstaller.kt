package com.dblife.app.system.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Apertura del instalador del sistema sobre un APK ya descargado por
 * [ApkDownloader] (flujo «Actualizar» sin salir al navegador). Android
 * siempre muestra su instalador con el botón «Instalar»: la app
 * descarga y lo abre automáticamente, pero el toque final de
 * instalación lo pone el usuario (no existe instalación silenciosa
 * para apps normales). Por eso el resultado distingue el camino sin
 * permiso para que la UI lleve al usuario a concederlo.
 *
 * Contrato para la UI (llamar en el hilo principal: son intents):
 * ```kotlin
 * when (val o = ApkInstaller().openInstaller(context, apkFile)) {
 *     ApkInstallOutcome.InstallerOpened -> Unit // instalador abierto; nada más
 *     ApkInstallOutcome.NeedsInstallPermission ->
 *         ApkInstaller().openInstallPermissionSettings(context) // y al volver, reintentar
 *     is ApkInstallOutcome.Error -> pintar error (o.detail es técnico)
 * }
 * ```
 * Sin permiso **no** se intenta el `ACTION_VIEW`: devolver
 * [ApkInstallOutcome.NeedsInstallPermission] deja que la UI explique
 * y abra Ajustes. El `FileProvider` expone solo `cacheDir/updates/`
 * (authority `${applicationId}.fileprovider`, ver `res/xml/file_paths.xml`):
 * un fichero fuera de esa carpeta produce [ApkInstallOutcome.Error].
 *
 * Ambos proveedores son inyectables para tests: Robolectric no expone
 * setter para `canRequestPackageInstalls`, y su `FileProvider` no
 * puede ejercitarse en un host Windows porque AndroidX compara las
 * rutas con `'/'` literal mientras Windows usa `'\'` (en Android el
 * separador es `'/'` y el camino real funciona; verificado el detalle
 * con bytecode de androidx.core 1.17.0). Por defecto se usan el
 * `PackageManager` y `FileProvider.getUriForFile` reales.
 */
class ApkInstaller(
    private val canRequestInstallsProvider: (Context) -> Boolean = {
        it.packageManager.canRequestPackageInstalls()
    },
    private val fileUriProvider: (Context, File) -> Uri = { context, file ->
        FileProvider.getUriForFile(context, authorityFor(context), file)
    },
) {
    /**
     * ¿Puede la app pedir instalación de paquetes? `PackageManager.
     * canRequestPackageInstalls()` es API 26+ y el minSdk es 26:
     * llamada directa. Ante cualquier excepción del proveedor se
     * degrada a `false` (sin permiso) en vez de lanzar. En tests se
     * fija con el proveedor inyectado: Robolectric no expone setter
     * para este flag.
     */
    fun canRequestInstalls(context: Context): Boolean =
        try {
            canRequestInstallsProvider(context)
        } catch (e: Exception) {
            false
        }

    /**
     * Abre el instalador del sistema (`ACTION_VIEW` sobre el APK vía
     * `FileProvider`, con `FLAG_ACTIVITY_NEW_TASK` y
     * `FLAG_GRANT_READ_URI_PERMISSION`). Sin permiso devuelve
     * [ApkInstallOutcome.NeedsInstallPermission] sin lanzar ningún
     * intent; sin actividad que resuelva el intent o ante cualquier
     * otro fallo, [ApkInstallOutcome.Error]. Nunca lanza.
     */
    fun openInstaller(context: Context, apkFile: File): ApkInstallOutcome {
        if (!canRequestInstalls(context)) {
            return ApkInstallOutcome.NeedsInstallPermission
        }
        if (!apkFile.exists()) {
            return ApkInstallOutcome.Error("El archivo descargado no existe en el móvil")
        }
        val uri = try {
            fileUriProvider(context, apkFile)
        } catch (e: Exception) {
            return ApkInstallOutcome.Error(e.message)
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        return try {
            context.startActivity(intent)
            ApkInstallOutcome.InstallerOpened
        } catch (e: ActivityNotFoundException) {
            ApkInstallOutcome.Error(e.message)
        } catch (e: Exception) {
            ApkInstallOutcome.Error(e.message)
        }
    }

    /**
     * Abre «Permitir instalar apps» de Ajustes para esta app
     * (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` con `package:<pkg>`; si ese
     * intent falla, reintenta sin datos). Devuelve `true` si algún
     * intent se lanzó. Nunca lanza.
     */
    fun openInstallPermissionSettings(context: Context): Boolean {
        val conPackage = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(conPackage)
            return true
        } catch (e: Exception) {
            // Fallback: la pantalla de ajustes sin el paquete concreto.
        }
        val sinDatos = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(sinDatos)
            true
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        /** Tipo MIME de un APK para el `ACTION_VIEW` del instalador. */
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        /** Sufijo de la authority del `FileProvider` de la app. */
        const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"

        /**
         * Authority del `FileProvider`: `<applicationId>.fileprovider`
         * (debe coincidir con el `android:authorities` del manifiesto;
         * `packageName` es el applicationId al no haber flavors).
         */
        fun authorityFor(context: Context): String =
            context.packageName + FILE_PROVIDER_AUTHORITY_SUFFIX
    }
}

/** Resultado de pedir la instalación de un APK descargado. */
sealed interface ApkInstallOutcome {
    /** El instalador del sistema quedó abierto (faltan el toque del usuario). */
    data object InstallerOpened : ApkInstallOutcome

    /** Falta el permiso de instalación: la UI debe abrir Ajustes y reintentar. */
    data object NeedsInstallPermission : ApkInstallOutcome

    /** No se pudo abrir el instalador; [detail] es técnico, para log/diagnóstico. */
    data class Error(val detail: String?) : ApkInstallOutcome
}
