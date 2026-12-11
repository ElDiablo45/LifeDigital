package com.dblife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Claves e inicios de periodo (día / semana ISO / mes).
 *
 * Formatos de `periodKey`:
 * - diaria: `2026-12-11`
 * - semanal: `2026-W50` (semana ISO lunes–domingo; la semana acaba el domingo)
 * - mensual: `2026-12`
 *
 * Todas las funciones son puras: reciben la fecha (del [com.dblife.app.core.Clock]
 * inyectado en el repositorio) y nunca leen el reloj del sistema.
 */
object Periods {

    private val DailyFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun periodKey(date: LocalDate, frequency: MissionFrequency): String = when (frequency) {
        MissionFrequency.DAILY -> date.format(DailyFormatter)
        MissionFrequency.WEEKLY -> {
            val weekBasedYear = date.get(IsoFields.WEEK_BASED_YEAR)
            val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            String.format(Locale.ROOT, "%04d-W%02d", weekBasedYear, week)
        }
        MissionFrequency.MONTHLY -> String.format(Locale.ROOT, "%04d-%02d", date.year, date.monthValue)
    }

    fun periodStart(date: LocalDate, frequency: MissionFrequency): LocalDate = when (frequency) {
        MissionFrequency.DAILY -> date
        MissionFrequency.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MissionFrequency.MONTHLY -> date.withDayOfMonth(1)
    }
}
