package com.dblife.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Reloj falso para tests: el «hoy» es el que diga el test, no el del sistema. */
class FakeClock(
    var date: LocalDate,
    var instant: Instant = date.atStartOfDay(ZoneId.systemDefault()).toInstant(),
) : Clock {
    override fun today(): LocalDate = date
    override fun now(): Instant = instant
}
