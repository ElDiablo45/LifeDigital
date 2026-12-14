package com.dblife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

/**
 * Estadísticas por misión (Fase 5), cálculo puro sin reloj ni Room.
 *
 * Para cada misión solo cuentan los registros recompensados
 * ([CompletionRecord.rewarded]): el total es su número de periodos distintos
 * y las rachas se miden en periodos consecutivos de su frecuencia contando
 * hacia atrás desde el último periodo completado (diaria: días seguidos por
 * fecha; semanal: semanas ISO seguidas; mensual: meses seguidos). La mejor
 * racha es la mayor tirada consecutiva de la historia; la actual, la tirada
 * que termina en el último periodo completado (aunque ese periodo no sea el
 * corriente: las estadísticas no liquidan nada). Sin completados: ceros y
 * último periodo nulo (ver [MissionStatistics.lastCompletedPeriodKey]).
 * Los registros de misiones que no están en la lista se ignoran y las
 * claves de periodo que no encajan con la frecuencia de la misión tampoco.
 */
fun missionStatistics(
    missions: List<Mission>,
    completions: List<CompletionRecord>,
): List<MissionStatistics> = missions.map { mission ->
    // Periodos recompensados distintos, ordenados por su ordinal temporal.
    val indexed = completions
        .filter { it.missionId == mission.id && it.rewarded }
        .map { it.periodKey }
        .distinct()
        .mapNotNull { periodKey ->
            periodOrdinal(periodKey, mission.frequency)?.let { ordinal -> ordinal to periodKey }
        }
        .sortedBy { it.first }
    val ordinals = indexed.map { it.first }

    // Racha actual: tramos seguidos hacia atrás desde el último periodo.
    var currentStreak = 0
    var cursor = ordinals.lastOrNull()
    while (cursor != null) {
        currentStreak++
        val previous = cursor - 1
        cursor = if (previous in ordinals) previous else null
    }

    // Mejor racha histórica: la tirada consecutiva más larga.
    var bestStreak = 0
    var run = 0
    var previousOrdinal: Long? = null
    for (ordinal in ordinals) {
        run = if (previousOrdinal != null && ordinal == previousOrdinal + 1) run + 1 else 1
        if (run > bestStreak) bestStreak = run
        previousOrdinal = ordinal
    }

    MissionStatistics(
        missionId = mission.id,
        missionName = mission.name,
        frequency = mission.frequency,
        totalCompletions = indexed.size,
        currentStreakPeriods = currentStreak,
        bestStreakPeriods = bestStreak,
        lastCompletedPeriodKey = indexed.lastOrNull()?.second,
    )
}

/**
 * Ordinal entero y creciente de una `periodKey` de la frecuencia dada, de
 * forma que dos periodos consecutivos difieren en 1: días epoch en diarias,
 * semanas epoch (lunes epoch / 7) en semanales y meses absolutos en mensuales.
 * Devuelve null si la clave no encaja con el formato de [Periods].
 */
private fun periodOrdinal(periodKey: String, frequency: MissionFrequency): Long? = try {
    when (frequency) {
        MissionFrequency.DAILY -> LocalDate.parse(periodKey).toEpochDay()
        MissionFrequency.WEEKLY -> {
            val match = WEEKLY_PERIOD_KEY.matchEntire(periodKey) ?: return null
            val weekBasedYear = match.groupValues[1].toInt()
            val week = match.groupValues[2].toInt()
            if (week !in 1..WEEKS_IN_YEAR_MAX) {
                null
            } else {
                // El 4 de enero siempre cae en la semana 1 de su año ISO.
                val firstMonday = LocalDate.of(weekBasedYear, 1, 4)
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val monday = firstMonday.plusWeeks((week - 1).toLong())
                // Una semana que no existe en ese año caería en el siguiente.
                if (monday.get(IsoFields.WEEK_BASED_YEAR) == weekBasedYear) {
                    // Los lunes de semanas consecutivas difieren en 7 días
                    // epoch: entre 7 para que el ordinal avance de 1 en 1.
                    Math.floorDiv(monday.toEpochDay(), DAYS_PER_WEEK.toLong())
                } else {
                    null
                }
            }
        }
        MissionFrequency.MONTHLY -> {
            val yearMonth = YearMonth.parse(periodKey)
            yearMonth.year * MONTHS_PER_YEAR.toLong() + (yearMonth.monthValue - 1)
        }
    }
} catch (e: RuntimeException) {
    null
}

private val WEEKLY_PERIOD_KEY = Regex("""^(\d{4})-W(\d{2})$""")
private const val WEEKS_IN_YEAR_MAX: Int = 53
private const val MONTHS_PER_YEAR: Int = 12
private const val DAYS_PER_WEEK: Int = 7
