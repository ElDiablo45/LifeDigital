package com.dblife.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reloj inyectable de la app.
 *
 * Todo el dominio recibe un [Clock] y nunca lee la hora del sistema
 * directamente: así los tests pueden simular el cambio de día, semana
 * y mes con un reloj falso (ver FakeClock en los tests).
 */
interface Clock {
    fun today(): LocalDate
    fun now(): Instant
}

/** Reloj real del dispositivo. Es el ÚNICO sitio que lee la hora del sistema. */
class SystemClock(
    private val zone: ZoneId = ZoneId.systemDefault(),
) : Clock {

    override fun today(): LocalDate = LocalDate.now(zone)

    override fun now(): Instant = Instant.now()
}
