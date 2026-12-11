package com.dblife.app.domain

import java.time.Instant

/** Qué magnitud verificada por Health Connect lee una misión de salud. */
enum class HealthKind {
    /** Pasos del periodo. */
    STEPS,

    /** Minutos de ejercicio del periodo (la fuente devuelve segundos). */
    EXERCISE,
}

/**
 * Cómo se registró un dato de salud. Solo cuentan los que no son
 * [MANUAL]: los registros introducidos a mano se ignoran siempre
 * (antitrampas del PLAN §4).
 */
enum class RecordingKind {
    ACTIVE,
    PASSIVE,
    MANUAL,
    UNKNOWN,
}

/**
 * Una muestra verificada: pasos, o segundos de ejercicio si el tipo es
 * [HealthKind.EXERCISE].
 */
data class HealthSample(
    val value: Long,
    val recording: RecordingKind,
)

/**
 * Fuente de datos de salud del dominio (Fase 4). La implementación real
 * con Health Connect vive en `system/` (Task 2); en los tests se usa un
 * falso definido en el propio test. Sin permiso o sin Health Connect, la
 * implementación devuelve `hasPermission = false` y muestras vacías: el
 * repositorio no toca entonces ningún progreso ni lanza.
 *
 * Nota: el plan lo esbozaba como `fun interface`, pero una interfaz
 * funcional de Kotlin solo admite un método abstracto y aquí hay dos, así
 * que es una interfaz normal.
 */
interface HealthDataSource {

    suspend fun hasPermission(kind: HealthKind): Boolean

    suspend fun readSamples(kind: HealthKind, from: Instant, to: Instant): List<HealthSample>
}

/**
 * Totales verificados de una lista de muestras: suma excluyendo los
 * registros MANUAL. Para ejercicio devuelve minutos (segundos / 60,
 * truncando el resto).
 */
object HealthTotals {

    fun total(samples: List<HealthSample>, kind: HealthKind): Long {
        val verified = samples
            .filter { it.recording != RecordingKind.MANUAL }
            .sumOf { it.value }
        return when (kind) {
            HealthKind.STEPS -> verified
            HealthKind.EXERCISE -> verified / 60L
        }
    }
}

/**
 * Fuente vacía provisional mientras `system/` no aporte la real (Task 2):
 * sin permisos y sin muestras, así que la sincronización de salud no toca
 * nada. El cableado real lo hará el agente principal en `AppContainer`.
 */
object NoOpHealthDataSource : HealthDataSource {

    override suspend fun hasPermission(kind: HealthKind): Boolean = false

    override suspend fun readSamples(
        kind: HealthKind,
        from: Instant,
        to: Instant,
    ): List<HealthSample> = emptyList()
}
