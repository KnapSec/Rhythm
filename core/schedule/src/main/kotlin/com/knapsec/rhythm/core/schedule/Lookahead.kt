package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import java.time.Duration
import java.time.Instant

/**
 * Chooses which occurrences actually get an OS alarm armed right now.
 *
 * Android caps an application at 500 concurrent alarms, and every armed exact alarm is a
 * small ongoing cost to the system. A user with a dozen interval routines can easily have
 * hundreds of pending occurrences in the database, so Rhythm arms a rolling handful and
 * re-arms after each one fires, rather than arming everything it knows about.
 *
 * The selection is: the next PENDING occurrence at or after `now`, plus any further PENDING
 * occurrences falling within [WINDOW] of `now`, capped at [MAX_ALARMS].
 *
 * The "plus" is why the next one is stated separately. If the rule were only "everything
 * inside the window", a user whose next reminder is five hours away would have **no** alarm
 * armed at all, and nothing would ever wake the app to notice. The next occurrence is
 * therefore always returned, however far away it is.
 */
object Lookahead {

    /**
     * How far ahead to arm beyond the next occurrence.
     *
     * Two hours comfortably covers a burst of interval nudges while keeping the armed set
     * small enough that Doze and the 500-alarm cap are never in play.
     */
    val WINDOW: Duration = Duration.ofHours(2)

    /** Ceiling on simultaneously armed alarms. Well under Android's 500 limit. */
    const val MAX_ALARMS = 6

    /**
     * @param occurrences any collection — order and status are handled here.
     * @param now the reference moment, supplied by the caller from its injected clock.
     * @return at most [MAX_ALARMS] occurrences, ascending by [Occurrence.dueAt]. Empty only
     *   when nothing pending remains at or after [now].
     */
    fun select(occurrences: List<Occurrence>, now: Instant): List<Occurrence> {
        val pending = occurrences
            .filter { it.status == OccurrenceStatus.PENDING && !it.dueAt.isBefore(now) }
            .sortedWith(compareBy({ it.dueAt }, { it.activityId }, { it.key }))

        if (pending.isEmpty()) return emptyList()

        val cutoff = now.plus(WINDOW)
        val withinWindow = pending.takeWhile { !it.dueAt.isAfter(cutoff) }

        // The next occurrence is armed unconditionally, even when it sits past the window.
        val selected = if (withinWindow.isEmpty()) listOf(pending.first()) else withinWindow
        return selected.take(MAX_ALARMS)
    }
}
