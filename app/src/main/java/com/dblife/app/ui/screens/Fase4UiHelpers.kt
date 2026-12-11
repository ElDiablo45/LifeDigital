package com.dblife.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.dblife.app.domain.HealthKind
import kotlinx.coroutines.CancellationException

/**
 * Utilidades de la Fase 4 compartidas por Inicio y Configuración: estado
 * de Health Connect leído desde la UI y petición del permiso de
 * notificaciones (Android 13+) con el contrato del sistema.
 *
 * Health Connect se trata siempre con degradación segura: cualquier
 * excepción al consultar el SDK o los permisos concedidos (p. ej. en
 * Robolectric, donde el servicio no existe) se expone como «no
 * disponible» / «sin permiso», nunca como concedido, y jamás crashea la
 * pantalla. La cancelación de corrutinas sí se propaga.
 */

/** Permiso mínimo de lectura de pasos (el mismo declarado en el manifiesto). */
internal const val HEALTH_PERMISSION_READ_STEPS: String =
    "android.permission.health.READ_STEPS"

/** Permiso mínimo de lectura de ejercicio (el mismo del manifiesto). */
internal const val HEALTH_PERMISSION_READ_EXERCISE: String =
    "android.permission.health.READ_EXERCISE"

/** Permiso de Android que la UI pide a Health Connect para cada [HealthKind]. */
internal fun healthPermissionFor(kind: HealthKind): String = when (kind) {
    HealthKind.STEPS -> HEALTH_PERMISSION_READ_STEPS
    HealthKind.EXERCISE -> HEALTH_PERMISSION_READ_EXERCISE
}

/**
 * Foto del estado de Health Connect para la UI: si el SDK está
 * disponible y qué tipos (pasos/ejercicio) tienen el permiso concedido.
 */
internal data class HealthUiState(
    val sdkAvailable: Boolean = false,
    val grantedKinds: Set<HealthKind> = emptySet(),
) {
    fun isGranted(kind: HealthKind): Boolean = sdkAvailable && kind in grantedKinds

    /** True solo con el SDK disponible y AMBOS permisos concedidos. */
    val bothGranted: Boolean
        get() = sdkAvailable &&
            HealthKind.STEPS in grantedKinds &&
            HealthKind.EXERCISE in grantedKinds
}

/**
 * Lee el estado de Health Connect con `getSdkStatus` y
 * `getGrantedPermissions`, todo envuelto para degradar sin crashear:
 * si el SDK no está disponible o cualquier llamada falla, el resultado
 * es «no disponible» (sin permisos), como exige el humo Robolectric.
 */
internal suspend fun readHealthUiState(context: Context): HealthUiState {
    val appContext = context.applicationContext
    val sdkAvailable = try {
        HealthConnectClient.getSdkStatus(appContext) == HealthConnectClient.SDK_AVAILABLE
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
    if (!sdkAvailable) {
        return HealthUiState(sdkAvailable = false, grantedKinds = emptySet())
    }
    val grantedPermissions = try {
        HealthConnectClient.getOrCreate(appContext)
            .permissionController
            .getGrantedPermissions()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // SDK presente pero permisos no legibles en este entorno: la UI
        // lo trata como no disponible (nunca se concede por defecto).
        return HealthUiState(sdkAvailable = false, grantedKinds = emptySet())
    }
    val grantedKinds = mutableSetOf<HealthKind>()
    if (HEALTH_PERMISSION_READ_STEPS in grantedPermissions) {
        grantedKinds += HealthKind.STEPS
    }
    if (HEALTH_PERMISSION_READ_EXERCISE in grantedPermissions) {
        grantedKinds += HealthKind.EXERCISE
    }
    return HealthUiState(sdkAvailable = true, grantedKinds = grantedKinds)
}

/**
 * Devuelve un lanzador de la pantalla del sistema de permisos de Health
 * Connect para los [HealthKind] pedidos.
 *
 * Ojo: el cliente fijado (1.1.0) NO expone un `requestPermissions`
 * suspendido en `PermissionController` (verificado en el AAR: solo
 * `getGrantedPermissions`/`revokeAllPermissions`); la vía oficial de
 * esta versión es el contrato
 * `PermissionController.createRequestPermissionResultContract()`, que
 * es el que se lanza aquí. Al volver de la pantalla se invoca
 * [onResult] para que la UI refresque el estado (y el progreso). Si el
 * lanzamiento fallara (sin actividad, entorno de test), se invoca
 * [onResult] igualmente sin lanzar: la UI muestra «sin permiso» o
 * «no disponible» según la lectura posterior.
 */
@Composable
internal fun rememberHealthPermissionRequester(
    onResult: () -> Unit = {},
): ((kinds: Set<HealthKind>) -> Unit) {
    val currentOnResult by rememberUpdatedState(onResult)
    val contract = remember { PermissionController.createRequestPermissionResultContract() }
    val launcher = rememberLauncherForActivityResult(contract) {
        currentOnResult()
    }
    return remember(launcher) {
        { kinds: Set<HealthKind> ->
            val permissions = kinds.map { healthPermissionFor(it) }.toSet()
            if (permissions.isEmpty()) {
                currentOnResult()
            } else {
                val launched = runCatching { launcher.launch(permissions) }.isSuccess
                if (!launched) {
                    currentOnResult()
                }
            }
        }
    }
}

/**
 * Devuelve un lanzador «asegura el permiso de notificaciones y continúa»:
 * en Android 13+ sin `POST_NOTIFICATIONS` concedido lanza el diálogo del
 * sistema con [ActivityResultContracts.RequestPermission] y ejecuta
 * [proceed] al volver, conceda lo que conceda el usuario (si lo deniega
 * se invoca antes [onDenied] para avisar, y la acción continúa igual:
 * el temporizador y los recordatorios funcionan, solo que sin sonar).
 * Con el permiso ya concedido o en Android < 13 ejecuta [proceed] al
 * instante. Si el lanzamiento fallara, también continúa.
 */
@Composable
internal fun rememberEnsureNotificationsPermission(
    onDenied: () -> Unit = {},
): ((proceed: () -> Unit) -> Unit) {
    val context = LocalContext.current
    val currentOnDenied by rememberUpdatedState(onDenied)
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (!granted) {
            currentOnDenied()
        }
        action?.invoke()
    }
    return remember(context, launcher) {
        { proceed: () -> Unit ->
            val needsPermission =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
            if (!needsPermission) {
                proceed()
            } else {
                pendingAction = proceed
                val launched = runCatching {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }.isSuccess
                if (!launched) {
                    // Sin lanzador disponible (entorno restringido): se
                    // avisa de la denegación y se continúa igualmente.
                    pendingAction = null
                    currentOnDenied()
                    proceed()
                }
            }
        }
    }
}
