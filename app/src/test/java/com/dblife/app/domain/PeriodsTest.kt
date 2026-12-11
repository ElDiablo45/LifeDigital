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
    fun `periodEndExclusive es el primer dia del siguiente periodo`() {
        val lunes = LocalDate.of(2026, 12, 7)
        assertEquals(
            LocalDate.of(2026, 12, 8),
            Periods.periodEndExclusive(lunes, MissionFrequency.DAILY),
        )
        assertEquals(
            LocalDate.of(2026, 12, 14),
            Periods.periodEndExclusive(lunes, MissionFrequency.WEEKLY),
        )
        assertEquals(
            LocalDate.of(2027, 1, 1),
            Periods.periodEndExclusive(LocalDate.of(2026, 12, 1), MissionFrequency.MONTHLY),
        )
        // Una fecha a mitad de periodo normaliza al mismo fin exclusivo.
        assertEquals(
            LocalDate.of(2026, 12, 14),
            Periods.periodEndExclusive(LocalDate.of(2026, 12, 11), MissionFrequency.WEEKLY),
        )
        assertEquals(
            LocalDate.of(2027, 1, 1),
            Periods.periodEndExclusive(LocalDate.of(2026, 12, 11), MissionFrequency.MONTHLY),
        )
    }

    @Test
    fun `deadlineEndExclusive suma la gracia al fin del periodo`() {
        // Diaria del lunes: gracia el martes; exclusivo el miércoles.
        assertEquals(
            LocalDate.of(2026, 12, 9),
            Periods.deadlineEndExclusive(LocalDate.of(2026, 12, 7), MissionFrequency.DAILY),
        )
        // Semanal que cierra el domingo 13: gracia hasta el domingo 20; exclusivo el lunes 21.
        assertEquals(
            LocalDate.of(2026, 12, 21),
            Periods.deadlineEndExclusive(LocalDate.of(2026, 12, 7), MissionFrequency.WEEKLY),
        )
        // Mensual que cierra el 31 de diciembre: 7 días de gracia con el séptimo
        // día siendo el 7 de enero (23:59); exclusivo el 8 de enero.
        assertEquals(
            LocalDate.of(2027, 1, 8),
            Periods.deadlineEndExclusive(LocalDate.of(2026, 12, 1), MissionFrequency.MONTHLY),
        )
    }

    @Test
    fun `completePeriodStarts de una mision creada hoy esta vacio`() {
        val hoy = LocalDate.of(2026, 12, 11)
        assertEquals(
            emptyList<LocalDate>(),
            Periods.completePeriodStarts(hoy, hoy, MissionFrequency.DAILY),
        )
        assertEquals(
            emptyList<LocalDate>(),
            Periods.completePeriodStarts(hoy, hoy, MissionFrequency.WEEKLY),
        )
        assertEquals(
            emptyList<LocalDate>(),
            Periods.completePeriodStarts(hoy, hoy, MissionFrequency.MONTHLY),
        )
    }

    @Test
    fun `completePeriodStarts lista los dias ya cerrados tras varios dias perdido`() {
        // Creada el lunes 7; el jueves 10 están cerrados lunes, martes y miércoles.
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 8),
                LocalDate.of(2026, 12, 9),
            ),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 7),
                today = LocalDate.of(2026, 12, 10),
                frequency = MissionFrequency.DAILY,
            ),
        )
    }

    @Test
    fun `la semana en curso no se liquida hasta que cierra el domingo`() {
        assertEquals(
            emptyList<LocalDate>(),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 7),
                today = LocalDate.of(2026, 12, 13),
                frequency = MissionFrequency.WEEKLY,
            ),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 7)),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 7),
                today = LocalDate.of(2026, 12, 14),
                frequency = MissionFrequency.WEEKLY,
            ),
        )
        // Varias semanas perdidas, y creada a mitad de semana.
        assertEquals(
            listOf(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14)),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 9),
                today = LocalDate.of(2026, 12, 21),
                frequency = MissionFrequency.WEEKLY,
            ),
        )
    }

    @Test
    fun `completePeriodStarts cruza el cambio de mes`() {
        assertEquals(
            emptyList<LocalDate>(),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 11),
                today = LocalDate.of(2026, 12, 31),
                frequency = MissionFrequency.MONTHLY,
            ),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1)),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 11),
                today = LocalDate.of(2027, 1, 10),
                frequency = MissionFrequency.MONTHLY,
            ),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)),
            Periods.completePeriodStarts(
                created = LocalDate.of(2026, 12, 1),
                today = LocalDate.of(2027, 2, 1),
                frequency = MissionFrequency.MONTHLY,
            ),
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
