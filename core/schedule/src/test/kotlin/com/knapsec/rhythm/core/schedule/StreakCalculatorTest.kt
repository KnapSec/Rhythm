package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.DayTally
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakCalculatorTest {

    private val today: LocalDate = LocalDate.of(2026, 8, 17)
    private val clock: Clock = Clock.fixed(
        Instant.parse("2026-08-17T10:15:00Z"),
        ZoneOffset.UTC,
    )
    private val calculator = StreakCalculator(clock)

    private fun tally(daysAgo: Int, scheduled: Int, completed: Int) =
        DayTally(date = today.minusDays(daysAgo.toLong()), scheduled = scheduled, completed = completed)

    @Test
    fun `empty history is all zeros`() {
        val summary = calculator.summarise(emptyList())

        assertEquals(0, summary.current)
        assertEquals(0, summary.best)
        assertEquals(0, summary.perfectDays)
    }

    @Test
    fun `history with no completions has no streak`() {
        val summary = calculator.summarise(
            listOf(tally(0, 3, 0), tally(1, 3, 0), tally(2, 2, 0)),
        )

        assertEquals(0, summary.current)
        assertEquals(0, summary.best)
        assertEquals(0, summary.perfectDays)
    }

    @Test
    fun `a single active day today counts as a streak of one`() {
        val summary = calculator.summarise(listOf(tally(0, 4, 1)))

        assertEquals(1, summary.current)
        assertEquals(1, summary.best)
    }

    @Test
    fun `streak ending yesterday is not yet lost`() {
        // Nothing done today yet — the streak survives until a whole day is missed.
        val summary = calculator.summarise(
            listOf(tally(1, 2, 2), tally(2, 2, 2), tally(3, 2, 1)),
        )

        assertEquals(3, summary.current)
        assertEquals(3, summary.best)
    }

    @Test
    fun `streak ending two days ago is lost`() {
        val summary = calculator.summarise(
            listOf(tally(2, 2, 2), tally(3, 2, 2), tally(4, 2, 2)),
        )

        assertEquals(0, summary.current)
        assertEquals(3, summary.best)
    }

    @Test
    fun `unsorted and duplicated input is normalised`() {
        val shuffled = listOf(
            tally(1, 1, 1),
            tally(3, 1, 1),
            tally(0, 1, 1),
            tally(2, 1, 1),
            tally(2, 1, 1), // same date twice must not inflate anything
        )

        val summary = calculator.summarise(shuffled)

        assertEquals(4, summary.current)
        assertEquals(4, summary.best)
        assertEquals(4, summary.perfectDays)
    }

    // ---------------------------------------------------------------------------------
    // BUG FIX 1 — best streak must survive a gap.
    // ---------------------------------------------------------------------------------

    @Test
    fun `best streak is retained across a gap`() {
        // 5 active days, a 3-day gap, then 2 active days ending today.
        //   active:   Aug 8, 9, 10, 11, 12
        //   gap:      Aug 13, 14, 15
        //   active:   Aug 16, 17 (today)
        val history = buildList {
            for (daysAgo in 9 downTo 5) add(tally(daysAgo, 2, 2))
            for (daysAgo in 4 downTo 2) add(tally(daysAgo, 2, 0))
            add(tally(1, 2, 2))
            add(tally(0, 2, 2))
        }

        val summary = calculator.summarise(history)

        assertEquals("gap must not erase the longest run", 5, summary.best)
        assertEquals(2, summary.current)
    }

    /**
     * Guards the guard: proves the history above actually discriminates between the fixed
     * implementation and the prototype's, rather than passing for either. The prototype
     * reset its running counter on a gap and only folded it into the maximum at the end,
     * so everything before the last gap was thrown away.
     */
    @Test
    fun `the gap history really does defeat the prototype algorithm`() {
        val history = buildList {
            for (daysAgo in 9 downTo 5) add(tally(daysAgo, 2, 2))
            for (daysAgo in 4 downTo 2) add(tally(daysAgo, 2, 0))
            add(tally(1, 2, 2))
            add(tally(0, 2, 2))
        }
        val activeDates = history.filter { it.hasAnyActivity }.map { it.date }.sorted()

        // The prototype's shape, reproduced here so the regression cannot silently rot.
        var temp = 1
        for (i in 1 until activeDates.size) {
            temp = if (activeDates[i - 1].plusDays(1) == activeDates[i]) temp + 1 else 1
        }
        val prototypeBest = temp

        assertEquals("prototype under-reports this history", 2, prototypeBest)
        assertEquals(5, calculator.summarise(history).best)
    }

    @Test
    fun `best streak is the maximum of several separated runs`() {
        val history = listOf(
            // oldest run of 2
            tally(20, 1, 1), tally(19, 1, 1),
            // longest run of 6, buried in the middle
            tally(16, 1, 1), tally(15, 1, 1), tally(14, 1, 1),
            tally(13, 1, 1), tally(12, 1, 1), tally(11, 1, 1),
            // most recent run of 3, ending today
            tally(2, 1, 1), tally(1, 1, 1), tally(0, 1, 1),
        )

        val summary = calculator.summarise(history)

        assertEquals(6, summary.best)
        assertEquals(3, summary.current)
    }

    // ---------------------------------------------------------------------------------
    // BUG FIX 2 — "perfect" means everything scheduled was done, not "at least 4 done".
    // ---------------------------------------------------------------------------------

    @Test
    fun `six of nine completed is not a perfect day`() {
        val summary = calculator.summarise(listOf(tally(0, 9, 6)))

        assertEquals("6 of 9 is a busy day, not a perfect one", 0, summary.perfectDays)
    }

    @Test
    fun `two of two completed is a perfect day`() {
        val summary = calculator.summarise(listOf(tally(0, 2, 2)))

        assertEquals(1, summary.perfectDays)
    }

    @Test
    fun `perfect days counts only fully completed days`() {
        val summary = calculator.summarise(
            listOf(
                tally(0, 9, 6),   // not perfect, despite 6 completions
                tally(1, 2, 2),   // perfect
                tally(2, 5, 5),   // perfect
                tally(3, 4, 0),   // nothing done
                tally(4, 0, 0),   // nothing scheduled — vacuously "complete", but not perfect
            ),
        )

        assertEquals(2, summary.perfectDays)
    }

    /**
     * The prototype called any day with four or more completions "perfect", ignoring the
     * denominator entirely. These two days are exactly where the two rules disagree.
     */
    @Test
    fun `the perfect day rule differs from the prototype's completion threshold`() {
        val busyButIncomplete = tally(0, 9, 6)
        val quietButComplete = tally(1, 2, 2)

        // Prototype rule: completed >= 4.
        assertTrue("prototype would call 6 of 9 perfect", busyButIncomplete.completed >= 4)
        assertFalse("prototype would call 2 of 2 imperfect", quietButComplete.completed >= 4)

        // Fixed rule: everything scheduled was done.
        assertFalse(busyButIncomplete.isPerfect)
        assertTrue(quietButComplete.isPerfect)

        assertEquals(1, calculator.summarise(listOf(busyButIncomplete, quietButComplete)).perfectDays)
    }

    @Test
    fun `a day with nothing scheduled is never perfect`() {
        val summary = calculator.summarise(listOf(tally(0, 0, 0)))

        assertEquals(0, summary.perfectDays)
        assertEquals(0, summary.current)
    }

    @Test
    fun `future dated tallies do not break the current streak`() {
        val history = listOf(
            DayTally(today.plusDays(1), 2, 2), // pre-generated tomorrow
            tally(0, 2, 2),
            tally(1, 2, 2),
        )

        val summary = calculator.summarise(history)

        assertEquals(2, summary.current)
    }
}
