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

    /**
     * Primer día del periodo siguiente al que contiene [date] (fin exclusivo):
     * diaria +1 día, semanal +7 días, mensual +1 mes. Una fecha a mitad de
     * periodo se normaliza primero a su inicio, así que basta cualquier día.
     */
    fun periodEndExclusive(date: LocalDate, frequency: MissionFrequency): LocalDate {
        val start = periodStart(date, frequency)
        return when (frequency) {
            MissionFrequency.DAILY -> start.plusDays(1)
            MissionFrequency.WEEKLY -> start.plusDays(7)
            MissionFrequency.MONTHLY -> start.plusMonths(1)
        }
    }

    /**
     * Fin exclusivo del plazo de un castigo generado por el periodo que
     * contiene [date]: al fin del periodo se suma la gracia según la frecuencia
     * (diaria +1 día, semanal +7 días, mensual +7 días). El plazo vence al
     * llegar a esta fecha: la gracia semanal llega hasta el domingo siguiente
     * y la mensual hasta las 23:59 del séptimo día tras el cierre.
     */
    fun deadlineEndExclusive(date: LocalDate, frequency: MissionFrequency): LocalDate {
        val graceDays = when (frequency) {
            MissionFrequency.DAILY -> 1L
            MissionFrequency.WEEKLY -> 7L
            MissionFrequency.MONTHLY -> 7L
        }
        return periodEndExclusive(date, frequency).plusDays(graceDays)
    }

    /**
     * Inicios de los periodos ya cerrados desde el que contiene [created]
     * hasta el último cerrado antes de [today]. Vacío si el periodo actual
     * aún no cierra (p. ej. la misión se creó hoy). Sirve para liquidar de
     * una sola vez los periodos perdidos al volver tras varios días fuera.
     */
    fun completePeriodStarts(
        created: LocalDate,
        today: LocalDate,
        frequency: MissionFrequency,
    ): List<LocalDate> {
        val starts = mutableListOf<LocalDate>()
        var start = periodStart(created, frequency)
        var end = periodEndExclusive(start, frequency)
        while (!end.isAfter(today)) {
            starts += start
            start = end
            end = periodEndExclusive(start, frequency)
        }
        return starts
    }
}
