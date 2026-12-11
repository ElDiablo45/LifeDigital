package com.dblife.app.domain

import com.dblife.app.core.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodsTest {

    @Test
    fun `la clave diaria es la fecha`() {
        assertEquals(
            "2026-12-11",
            Periods.periodKey(LocalDate.of(2026, 12, 11), MissionFrequency.DAILY),
        )
    }

    @Test
    fun `la clave mensual es anno-mes`() {
        assertEquals(
            "2026-12",
            Periods.periodKey(LocalDate.of(2026, 12, 11), MissionFrequency.MONTHLY),
        )
    }

    @Test
    fun `lunes y domingo de la misma semana comparten clave semanal`() {
        // Semana ISO: lunes 2026-12-07 … domingo 2026-12-13 (la semana acaba el domingo).
        val lunes = Periods.periodKey(LocalDate.of(2026, 12, 7), MissionFrequency.WEEKLY)
        val domingo = Periods.periodKey(LocalDate.of(2026, 12, 13), MissionFrequency.WEEKLY)
        assertEquals(lunes, domingo)
        assertEquals("2026-W50", lunes)
    }

    @Test
    fun `el lunes siguiente ya es otra semana`() {
        assertEquals(
            "2026-W51",
            Periods.periodKey(LocalDate.of(2026, 12, 14), MissionFrequency.WEEKLY),
        )
    }

    @Test
    fun `el reloj falso manda sobre la fecha del sistema`() {
        val clock = FakeClock(LocalDate.of(2026, 1, 1))
        assertEquals(
            "2026-01-01",
            Periods.periodKey(clock.today(), MissionFrequency.DAILY),
        )
        clock.date = LocalDate.of(2026, 1, 2)
        assertEquals(
            "2026-01-02",
            Periods.periodKey(clock.today(), MissionFrequency.DAILY),
        )
    }

    @Test
    fun `la semana ISO que cruza el cambio de anno sigue siendo la misma`() {
        // 2026 tiene 53 semanas ISO: del lunes 2026-12-28 al domingo 2027-01-03 es 2026-W53.
        assertEquals(
            "2026-W53",
            Periods.periodKey(LocalDate.of(2026, 12, 31), MissionFrequency.WEEKLY),
        )
        assertEquals(
            "2026-W53",
            Periods.periodKey(LocalDate.of(2027, 1, 3), MissionFrequency.WEEKLY),
        )
        assertEquals(
            "2027-W01",
            Periods.periodKey(LocalDate.of(2027, 1, 4), MissionFrequency.WEEKLY),
        )
    }

    @Test
    fun `periodStart devuelve el primer dia del periodo`() {
        val viernes = LocalDate.of(2026, 12, 11)
        assertEquals(viernes, Periods.periodStart(viernes, MissionFrequency.DAILY))
        assertEquals(
            LocalDate.of(2026, 12, 7),
            Periods.periodStart(viernes, MissionFrequency.WEEKLY),
        )
        assertEquals(
            LocalDate.of(2026, 12, 1),
            Periods.periodStart(viernes, MissionFrequency.MONTHLY),
        )
    }
}
