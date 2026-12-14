package com.dblife.app.domain

import com.dblife.app.core.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelsTest {

    @Test
    fun `los numeros del bonus de racha viven en GameConfig`() {
        assertEquals(10, GameConfig.streakBonusStepPercent)
        assertEquals(50, GameConfig.maxStreakBonusPercent)
    }

    @Test
    fun `el bonus sube un 10 por ciento por cada 7 dias de racha`() {
        assertEquals(0, Levels.streakBonusPercent(0))
        assertEquals(0, Levels.streakBonusPercent(6))
        assertEquals(10, Levels.streakBonusPercent(7))
        assertEquals(10, Levels.streakBonusPercent(13))
        assertEquals(20, Levels.streakBonusPercent(14))
        assertEquals(40, Levels.streakBonusPercent(34))
    }

    @Test
    fun `el bonus de racha tiene tope del 50 por ciento`() {
        assertEquals(50, Levels.streakBonusPercent(35))
        assertEquals(50, Levels.streakBonusPercent(100))
    }

    @Test
    fun `una racha negativa no da bonus negativo`() {
        assertEquals(0, Levels.streakBonusPercent(-7))
    }
}
