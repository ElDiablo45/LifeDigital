package com.dblife.app.domain

import com.dblife.app.core.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class MissionCompletionTest {

    private fun estado(
        currentQty: Int = 0,
        targetQty: Int = 1,
        alreadyRewarded: Boolean = false,
    ) = MissionProgressState(
        missionId = 7L,
        periodKey = "2026-12-11",
        targetQty = targetQty,
        currentQty = currentQty,
        alreadyRewarded = alreadyRewarded,
    )

    @Test
    fun `completar una diaria por primera vez paga 10 monedas`() {
        assertEquals(10, GameConfig.rewardCoins(MissionFrequency.DAILY))
        val out = MissionCompletionPolicy.addProgress(
            estado(), delta = 1, rewardCoins = GameConfig.rewardCoins(MissionFrequency.DAILY),
        )
        assertTrue(out.justCompleted)
        assertEquals(10, out.coinsAwarded)
        assertEquals(1, out.newQty)
    }

    @Test
    fun `sumar si ya estaba completada no paga otra vez`() {
        val out = MissionCompletionPolicy.addProgress(
            estado(currentQty = 1, alreadyRewarded = true),
            delta = 1,
            rewardCoins = 10,
        )
        assertFalse(out.justCompleted)
        assertEquals(0, out.coinsAwarded)
        assertEquals(1, out.newQty)
    }

    @Test
    fun `el progreso no supera el objetivo`() {
        val out = MissionCompletionPolicy.addProgress(
            estado(currentQty = 4, targetQty = 5), delta = 3, rewardCoins = 10,
        )
        assertEquals(5, out.newQty)
        assertTrue(out.justCompleted)
        assertEquals(10, out.coinsAwarded)
    }

    @Test
    fun `si aun no llega al objetivo no hay premio`() {
        val out = MissionCompletionPolicy.addProgress(
            estado(currentQty = 0, targetQty = 5), delta = 2, rewardCoins = 10,
        )
        assertFalse(out.justCompleted)
        assertEquals(0, out.coinsAwarded)
        assertEquals(2, out.newQty)
    }

    @Test
    fun `delta cero o negativo es un error`() {
        assertThrows(IllegalArgumentException::class.java) {
            MissionCompletionPolicy.addProgress(estado(), delta = 0, rewardCoins = 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MissionCompletionPolicy.addProgress(estado(), delta = -1, rewardCoins = 10)
        }
    }

    @Test
    fun `las recompensas semanales y mensuales son 50 y 200`() {
        assertEquals(50, GameConfig.rewardCoins(MissionFrequency.WEEKLY))
        assertEquals(200, GameConfig.rewardCoins(MissionFrequency.MONTHLY))
    }
}
