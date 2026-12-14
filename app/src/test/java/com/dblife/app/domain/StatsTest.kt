package com.dblife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {

    private fun mision(
        id: Long,
        frecuencia: MissionFrequency = MissionFrequency.DAILY,
    ) = Mission(
        id = id,
        name = "Misión $id",
        iconKey = "water",
        frequency = frecuencia,
        targetQty = 1,
        verifyType = VerifyType.MANUAL,
        createdAtEpochMs = 0L,
    )

    private fun registro(missionId: Long, periodKey: String, rewarded: Boolean = true) =
        CompletionRecord(missionId = missionId, periodKey = periodKey, rewarded = rewarded)

    @Test
    fun `sin completados las estadisticas son ceros y el ultimo periodo es nulo`() {
        val stats = missionStatistics(
            missions = listOf(mision(1)),
            completions = emptyList(),
        )
        assertEquals(1, stats.size)
        assertEquals(0, stats.single().totalCompletions)
        assertEquals(0, stats.single().currentStreakPeriods)
        assertEquals(0, stats.single().bestStreakPeriods)
        assertNull(stats.single().lastCompletedPeriodKey)
    }

    @Test
    fun `solo cuentan los periodos recompensados`() {
        val stats = missionStatistics(
            missions = listOf(mision(1)),
            completions = listOf(
                registro(1, "2026-12-07"),
                registro(1, "2026-12-08", rewarded = false),
                registro(1, "2026-12-09"),
            ),
        )
        assertEquals(2, stats.single().totalCompletions)
        assertEquals("2026-12-09", stats.single().lastCompletedPeriodKey)
        // El 8 sin recompensa rompe la secuencia: racha actual y mejor de 1.
        assertEquals(1, stats.single().currentStreakPeriods)
        assertEquals(1, stats.single().bestStreakPeriods)
    }

    @Test
    fun `racha diaria actual y mejor con huecos`() {
        val stats = missionStatistics(
            missions = listOf(mision(1)),
            completions = listOf(
                registro(1, "2026-12-07"),
                registro(1, "2026-12-08"),
                registro(1, "2026-12-09"),
                // hueco el 10
                registro(1, "2026-12-11"),
                registro(1, "2026-12-12"),
            ),
        )
        assertEquals(5, stats.single().totalCompletions)
        assertEquals(2, stats.single().currentStreakPeriods)
        assertEquals(3, stats.single().bestStreakPeriods)
        assertEquals("2026-12-12", stats.single().lastCompletedPeriodKey)
    }

    @Test
    fun `racha semanal por semanas ISO consecutivas cruzando el cambio de anno`() {
        // 2026 tiene 53 semanas ISO: tras 2026-W53 viene 2027-W01.
        val stats = missionStatistics(
            missions = listOf(mision(2, MissionFrequency.WEEKLY)),
            completions = listOf(
                registro(2, "2026-W48"),
                registro(2, "2026-W49"),
                registro(2, "2026-W50"),
                registro(2, "2026-W51"),
                // hueco en 2026-W52
                registro(2, "2026-W53"),
                registro(2, "2027-W01"),
            ),
        )
        assertEquals(6, stats.single().totalCompletions)
        assertEquals(2, stats.single().currentStreakPeriods)
        assertEquals(4, stats.single().bestStreakPeriods)
        assertEquals("2027-W01", stats.single().lastCompletedPeriodKey)
    }

    @Test
    fun `racha mensual por meses consecutivos`() {
        val stats = missionStatistics(
            missions = listOf(mision(3, MissionFrequency.MONTHLY)),
            completions = listOf(
                registro(3, "2026-10"),
                registro(3, "2026-11"),
                registro(3, "2026-12"),
                // hueco en 2027-01
                registro(3, "2027-02"),
                registro(3, "2027-03"),
            ),
        )
        assertEquals(5, stats.single().totalCompletions)
        assertEquals(2, stats.single().currentStreakPeriods)
        assertEquals(3, stats.single().bestStreakPeriods)
        assertEquals("2027-03", stats.single().lastCompletedPeriodKey)
    }

    @Test
    fun `cada mision lleva sus propios numeros aunque los registros se mezclen`() {
        val stats = missionStatistics(
            missions = listOf(mision(1), mision(2, MissionFrequency.WEEKLY)),
            completions = listOf(
                registro(2, "2026-W50"),
                registro(1, "2026-12-08"),
                registro(1, "2026-12-07"),
                registro(2, "2026-W51"),
                registro(999, "2026-12-07"), // de una misión que ya no existe: se ignora
            ),
        )
        assertEquals(2, stats.size)
        val diaria = stats.single { it.missionId == 1L }
        assertEquals(MissionFrequency.DAILY, diaria.frequency)
        assertEquals(2, diaria.totalCompletions)
        assertEquals(2, diaria.currentStreakPeriods)
        assertEquals(2, diaria.bestStreakPeriods)
        val semanal = stats.single { it.missionId == 2L }
        assertEquals(MissionFrequency.WEEKLY, semanal.frequency)
        assertEquals(2, semanal.totalCompletions)
        assertEquals(2, semanal.currentStreakPeriods)
        assertEquals("2026-W51", semanal.lastCompletedPeriodKey)
    }
}
