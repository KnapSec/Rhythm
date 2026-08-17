package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.StreakSummary
import java.time.Clock
import java.time.LocalDate

/**
 * Turns a history of daily tallies into the three numbers the badge wall cares about:
 * the streak the user is currently on, the best streak they have ever managed, and how
 * many days were completed in full.
 *
 * "Today" is read from the injected [clock] — never from the system clock — so every
 * boundary case (a streak that ends yesterday, a streak that ends today, a streak that
 * ended last week) is testable deterministically.
 */
class StreakCalculator(private val clock: Clock) {

    /**
     * [tallies] may arrive in any order and may contain more than one entry for the same
     * date; both are normalised here rather than being made the caller's problem.
     */
    fun summarise(tallies: List<DayTally>): StreakSummary {
        if (tallies.isEmpty()) return StreakSummary()

        // A day counts toward a streak as soon as anything at all was completed on it.
        val activeDates: List<LocalDate> =
            tallies.filter { it.hasAnyActivity }
                .map { it.date }
                .distinct()
                .sorted()

        // Perfect means "everything scheduled that day got done" — see DayTally.isPerfect.
        // Deliberately NOT "at least N completions": a busy day with 6 of 9 done is not
        // perfect, and a quiet day with 2 of 2 done is.
        val perfectDays = tallies.filter { it.isPerfect }.map { it.date }.distinct().size

        if (activeDates.isEmpty()) return StreakSummary(current = 0, best = 0, perfectDays = perfectDays)

        return StreakSummary(
            current = currentStreak(activeDates),
            best = bestStreak(activeDates),
            perfectDays = perfectDays,
        )
    }

    /**
     * The longest consecutive run anywhere in the history.
     *
     * The maximum is folded in on *every* iteration, including the one that breaks a run.
     * The prototype only refreshed its best value inside the "run continues" branch, so a
     * long run followed by a gap could be discarded entirely and the best streak
     * under-reported.
     */
    private fun bestStreak(activeDates: List<LocalDate>): Int {
        var best = 1
        var run = 1
        for (i in 1 until activeDates.size) {
            run = if (activeDates[i - 1].plusDays(1) == activeDates[i]) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    /**
     * The run ending today, or — if today has not been touched yet — the run ending
     * yesterday. A streak is only lost once a whole day passes with nothing done, so an
     * untouched today does not zero the counter mid-morning.
     *
     * Walking backwards from the anchor also makes dates in the future (a pre-generated
     * tally, say) harmless: they simply are not part of the run ending today.
     */
    private fun currentStreak(activeDates: List<LocalDate>): Int {
        val active = activeDates.toHashSet()
        val today = LocalDate.now(clock)
        val anchor = when {
            active.contains(today) -> today
            active.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> return 0
        }

        var count = 0
        var day = anchor
        while (active.contains(day)) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}
