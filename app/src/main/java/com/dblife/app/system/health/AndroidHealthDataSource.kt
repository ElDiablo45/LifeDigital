package com.dblife.app.system.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.HealthSample
import com.dblife.app.domain.RecordingKind
import java.time.Duration
import java.time.Instant

/**
 * Fuente real de Health Connect (Fase 4, connect-client 1.1.0 estable).
 *
 * Contrato con el dominio:
 * - SOLO lectura (`readRecords` en bruto); nunca escribe registros.
 * - `hasPermission` devuelve `false` sin lanzar si Health Connect no está
 *   disponible en el dispositivo ([HealthConnectClient.getSdkStatus] distinto
 *   de `SDK_AVAILABLE`: en Android < 14 hay que instalar la app de Health
 *   Connect) o si no está concedido el permiso mínimo del tipo pedido
 *   ([PERMISSION_READ_STEPS] / [PERMISSION_READ_EXERCISE], los mismos que
 *   declara el `AndroidManifest.xml`). La UI muestra entonces el estado
 *   «sin permiso» con texto explicativo; la misión nunca se completa a mano.
 * - `readSamples` devuelve la lista vacía sin lanzar en los mismos casos
 *   (sin SDK, sin permiso o ante cualquier fallo de lectura): el repo de
 *   dominio no toca ningún progreso con una fuente vacía.
 * - Cada registro en bruto se mapea a [HealthSample] con su
 *   [RecordingKind] desde `metadata.recordingMethod`, verificado en el AAR
 *   1.1.0 (`Metadata.RECORDING_METHOD_*`): manual → [RecordingKind.MANUAL]
 *   (el dominio lo excluye siempre en `HealthTotals`), activamente
 *   registrado → [RecordingKind.ACTIVE], automáticamente registrado →
 *   [RecordingKind.PASSIVE] y desconocido/otro → [RecordingKind.UNKNOWN]
 *   (cuenta, como ACTIVO/PASIVO, porque no consta que sea manual).
 * - PASOS: valor = `count` de cada `StepsRecord`. EJERCICIO: valor =
 *   duración en segundos de cada `ExerciseSessionRecord`
 *   (`endTime − startTime`); `HealthTotals` convierte a minutos.
 *
 * El cliente de Health Connect es perezoso: no se crea en el constructor
 * (los humos Robolectric instancian el contenedor real de la app y eso debe
 * ser ligero y seguro); se crea en el primer uso real.
 */
class AndroidHealthDataSource(context: Context) : HealthDataSource {

    private val appContext: Context = context.applicationContext

    private val client: HealthConnectClient by lazy {
        HealthConnectClient.getOrCreate(appContext)
    }

    override suspend fun hasPermission(kind: HealthKind): Boolean {
        if (!isSdkAvailable()) return false
        return try {
            permissionFor(kind) in client.permissionController.getGrantedPermissions()
        } catch (e: Exception) {
            // Sin permiso legible (servicio caído, SecurityException…):
            // se expone «sin permiso», jamás se concede por defecto.
            false
        }
    }

    override suspend fun readSamples(
        kind: HealthKind,
        from: Instant,
        to: Instant,
    ): List<HealthSample> {
        if (!from.isBefore(to)) return emptyList()
        if (!hasPermission(kind)) return emptyList()
        return try {
            when (kind) {
                HealthKind.STEPS -> readSteps(from, to)
                HealthKind.EXERCISE -> readExercise(from, to)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun isSdkAvailable(): Boolean = try {
        HealthConnectClient.getSdkStatus(appContext) == HealthConnectClient.SDK_AVAILABLE
    } catch (e: Exception) {
        false
    }

    private suspend fun readSteps(from: Instant, to: Instant): List<HealthSample> {
        val samples = mutableListOf<HealthSample>()
        var pageToken: String? = null
        var pages = 0
        while (true) {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageToken = pageToken,
                ),
            )
            response.records.forEach { record ->
                samples += HealthSample(
                    value = record.count,
                    recording = recordingKindOf(record.metadata),
                )
            }
            val nextPageToken = response.pageToken
            pages++
            // Termina al acabarse las páginas; el tope y el token repetido
            // protegen de un bucle infinito ante un proveedor patológico.
            if (nextPageToken == null || nextPageToken == pageToken || pages >= MAX_PAGES) {
                break
            }
            pageToken = nextPageToken
        }
        return samples
    }

    private suspend fun readExercise(from: Instant, to: Instant): List<HealthSample> {
        val samples = mutableListOf<HealthSample>()
        var pageToken: String? = null
        var pages = 0
        while (true) {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageToken = pageToken,
                ),
            )
            response.records.forEach { record ->
                samples += HealthSample(
                    value = Duration.between(record.startTime, record.endTime)
                        .seconds
                        .coerceAtLeast(0L),
                    recording = recordingKindOf(record.metadata),
                )
            }
            val nextPageToken = response.pageToken
            pages++
            if (nextPageToken == null || nextPageToken == pageToken || pages >= MAX_PAGES) {
                break
            }
            pageToken = nextPageToken
        }
        return samples
    }

    private fun recordingKindOf(metadata: Metadata): RecordingKind = when (metadata.recordingMethod) {
        Metadata.RECORDING_METHOD_MANUAL_ENTRY -> RecordingKind.MANUAL
        Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> RecordingKind.ACTIVE
        Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> RecordingKind.PASSIVE
        Metadata.RECORDING_METHOD_UNKNOWN -> RecordingKind.UNKNOWN
        else -> RecordingKind.UNKNOWN
    }

    companion object {
        /** Permiso mínimo de lectura de pasos (declarado en el manifiesto). */
        const val PERMISSION_READ_STEPS: String = "android.permission.health.READ_STEPS"

        /** Permiso mínimo de lectura de ejercicio (declarado en el manifiesto). */
        const val PERMISSION_READ_EXERCISE: String = "android.permission.health.READ_EXERCISE"

        private fun permissionFor(kind: HealthKind): String = when (kind) {
            HealthKind.STEPS -> PERMISSION_READ_STEPS
            HealthKind.EXERCISE -> PERMISSION_READ_EXERCISE
        }

        /** Tope defensivo de páginas de lectura (1000 registros/página). */
        private const val MAX_PAGES: Int = 100
    }
}
