package com.dblife.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Reloj falso para tests: el «hoy» es el que diga el test, no el del sistema. */
class FakeClock(
    var date: LocalDate,
    var instant: Instant = date.atStartOfDay(ZoneId.systemDefault()).toInstant(),
) : Clock {
    /**
     * Reloj monótono simulado: por defecto sigue a [instant] (los tests que
     * solo avanzan la hora lo tienen coherente); fijarlo a mano permite
     * escenarios de «salto de hora de pared sin avance monótono».
     */
    var elapsedRealtimeMsOverride: Long? = null

    /** Contador de arranques simulado (para los escenarios de reinicio). */
    var bootCountValue: Int = 0

    override fun today(): LocalDate = date
    override fun now(): Instant = instant
    override fun elapsedRealtimeMs(): Long = elapsedRealtimeMsOverride ?: instant.toEpochMilli()
    override fun bootCount(): Int = bootCountValue
}
