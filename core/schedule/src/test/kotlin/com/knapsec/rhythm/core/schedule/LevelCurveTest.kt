package com.knapsec.rhythm.core.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelCurveTest {

    @Test
    fun `zero xp is a fresh level one`() {
        val info = LevelCurve.levelFor(0)

        assertEquals(1, info.level)
        assertEquals("Novice Rhythm", info.title)
        assertEquals(0, info.xpIntoLevel)
        assertEquals(100, info.xpForLevel)
    }

    @Test
    fun `first level costs one hundred xp`() {
        assertEquals(1, LevelCurve.levelFor(99).level)
        assertEquals(99, LevelCurve.levelFor(99).xpIntoLevel)

        val two = LevelCurve.levelFor(100)
        assertEquals(2, two.level)
        assertEquals(0, two.xpIntoLevel)
        assertEquals(100 + (2 * 35), two.xpForLevel)
    }

    @Test
    fun `each level after the first costs one hundred plus thirty five per level`() {
        // Level 2 costs 170, level 3 costs 205, level 4 costs 240.
        assertEquals(2, LevelCurve.levelFor(100 + 169).level)
        assertEquals(3, LevelCurve.levelFor(100 + 170).level)
        assertEquals(205, LevelCurve.levelFor(100 + 170).xpForLevel)
        assertEquals(4, LevelCurve.levelFor(100 + 170 + 205).level)
        assertEquals(240, LevelCurve.levelFor(100 + 170 + 205).xpForLevel)
    }

    @Test
    fun `level thresholds are strictly increasing`() {
        var cumulative = 0
        var previousCost = 0

        for (level in 1..60) {
            val info = LevelCurve.levelFor(cumulative)
            assertEquals("level boundary at $cumulative xp", level, info.level)
            assertEquals(0, info.xpIntoLevel)
            assertTrue(
                "cost of level $level (${info.xpForLevel}) must exceed the previous ($previousCost)",
                info.xpForLevel > previousCost,
            )
            previousCost = info.xpForLevel
            cumulative += info.xpForLevel
            // One XP short of the boundary must still be the lower level.
            assertEquals(level, LevelCurve.levelFor(cumulative - 1).level)
        }
    }

    @Test
    fun `xp into level is always below the cost of the level`() {
        var xp = 0
        while (xp <= 200_000) {
            val info = LevelCurve.levelFor(xp)
            assertTrue(
                "at $xp xp: ${info.xpIntoLevel} must be < ${info.xpForLevel}",
                info.xpIntoLevel < info.xpForLevel,
            )
            assertTrue("at $xp xp: xpIntoLevel must not be negative", info.xpIntoLevel >= 0)
            xp += 37 // deliberately co-prime with the curve so boundaries get straddled
        }
    }

    @Test
    fun `absurd xp terminates and stays sane`() {
        val info = LevelCurve.levelFor(10_000_000)

        assertTrue("level should be large but finite, was ${info.level}", info.level > 100)
        assertTrue(info.xpIntoLevel < info.xpForLevel)
        assertEquals("Transcendent Achiever", info.title)
    }

    @Test
    fun `max int xp does not overflow or hang`() {
        val info = LevelCurve.levelFor(Int.MAX_VALUE)

        assertTrue(info.level > 1)
        assertTrue(info.xpIntoLevel >= 0)
        assertTrue(info.xpIntoLevel < info.xpForLevel)
    }

    @Test
    fun `negative xp clamps to level one instead of crashing`() {
        val info = LevelCurve.levelFor(-5_000)

        assertEquals(1, info.level)
        assertEquals(0, info.xpIntoLevel)
        assertEquals(100, info.xpForLevel)
        assertEquals("Novice Rhythm", info.title)
    }

    @Test
    fun `titles are exact`() {
        assertEquals("Novice Rhythm", LevelCurve.titleFor(1))
        assertEquals("Steady Pacer", LevelCurve.titleFor(2))
        assertEquals("Habit Architect", LevelCurve.titleFor(3))
        assertEquals("Flow State Adept", LevelCurve.titleFor(4))
        assertEquals("Master of Cadence", LevelCurve.titleFor(5))
        assertEquals("Circadian Champion", LevelCurve.titleFor(6))
        assertEquals("Titan of Discipline", LevelCurve.titleFor(7))
        assertEquals("Transcendent Achiever", LevelCurve.titleFor(8))
        assertEquals("Transcendent Achiever", LevelCurve.titleFor(9))
        assertEquals("Transcendent Achiever", LevelCurve.titleFor(999))
    }

    @Test
    fun `titles below level one degrade gracefully`() {
        assertEquals("Novice Rhythm", LevelCurve.titleFor(0))
        assertEquals("Novice Rhythm", LevelCurve.titleFor(-3))
    }

    @Test
    fun `progress fraction stays within bounds`() {
        val info = LevelCurve.levelFor(150)

        assertTrue(info.progressFraction in 0f..1f)
    }
}
