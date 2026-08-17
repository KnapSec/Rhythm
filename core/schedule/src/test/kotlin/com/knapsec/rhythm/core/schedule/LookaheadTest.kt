package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceKey
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class LookaheadTest {

    private val now: Instant = Instant.parse("2026-05-04T08:00:00Z")

    @Test
    fun `window and cap are the documented values`() {
        assertEquals(Duration.ofHours(2), Lookahead.WINDOW)
        assertEquals(6, Lookahead.MAX_ALARMS)
    }

    @Test
    fun `nothing pending yields nothing`() {
        assertEquals(emptyList<Occurrence>(), Lookahead.select(emptyList(), now))
    }

    @Test
    fun `selects the next occurrence plus everything else inside the window`() {
        val occurrences = listOf(
            occurrence(1, minutes = 10),
            occurrence(2, minutes = 45),
            occurrence(3, minutes = 119),
            occurrence(4, minutes = 180), // outside the 2h window
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(1L, 2L, 3L), selected.map { it.activityId })
    }

    @Test
    fun `always arms the next occurrence even when it sits beyond the window`() {
        // A reminder five hours away is still the only reminder there is. Returning an
        // empty list here would mean no alarm is armed at all and nothing ever fires.
        val occurrences = listOf(
            occurrence(1, minutes = 300),
            occurrence(2, minutes = 420),
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(1L), selected.map { it.activityId })
        assertEquals(now.plus(Duration.ofMinutes(300)), selected.single().dueAt)
    }

    @Test
    fun `an occurrence exactly at the window edge is included`() {
        val occurrences = listOf(
            occurrence(1, minutes = 5),
            occurrence(2, minutes = 120),
            occurrence(3, minutes = 121),
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(1L, 2L), selected.map { it.activityId })
    }

    @Test
    fun `an occurrence due exactly now is still selected`() {
        val selected = Lookahead.select(listOf(occurrence(1, minutes = 0)), now)

        assertEquals(listOf(1L), selected.map { it.activityId })
    }

    @Test
    fun `occurrences in the past are ignored`() {
        val occurrences = listOf(
            occurrence(1, minutes = -30),
            occurrence(2, minutes = -1),
            occurrence(3, minutes = 20),
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(3L), selected.map { it.activityId })
    }

    @Test
    fun `non-pending occurrences are ignored`() {
        val occurrences = listOf(
            occurrence(1, minutes = 10, status = OccurrenceStatus.DONE),
            occurrence(2, minutes = 20, status = OccurrenceStatus.SKIPPED_QUIET),
            occurrence(3, minutes = 30, status = OccurrenceStatus.MISSED),
            occurrence(4, minutes = 40, status = OccurrenceStatus.IGNORED),
            occurrence(5, minutes = 50, status = OccurrenceStatus.SNOOZED),
            occurrence(6, minutes = 60),
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(6L), selected.map { it.activityId })
    }

    @Test
    fun `the armed set is capped at MAX_ALARMS`() {
        // Ten nudges ten minutes apart all fall inside the window. Android caps an app at
        // 500 concurrent alarms; Rhythm arms a rolling handful and re-arms as they fire.
        val occurrences = (1L..10L).map { occurrence(it, minutes = it * 10) }

        val selected = Lookahead.select(occurrences, now)

        assertEquals(Lookahead.MAX_ALARMS, selected.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), selected.map { it.activityId })
    }

    @Test
    fun `input order does not matter and output is ascending by dueAt`() {
        val occurrences = listOf(
            occurrence(3, minutes = 90),
            occurrence(1, minutes = 5),
            occurrence(2, minutes = 30),
        )

        val selected = Lookahead.select(occurrences, now)

        assertEquals(listOf(1L, 2L, 3L), selected.map { it.activityId })
        assertEquals(selected.map { it.dueAt }, selected.map { it.dueAt }.sorted())
    }

    @Test
    fun `ties are broken deterministically by routine id`() {
        val occurrences = listOf(
            occurrence(9, minutes = 15),
            occurrence(2, minutes = 15),
            occurrence(5, minutes = 15),
        )

        val first = Lookahead.select(occurrences, now)
        val second = Lookahead.select(occurrences.reversed(), now)

        assertEquals(listOf(2L, 5L, 9L), first.map { it.activityId })
        assertEquals(first, second)
    }

    @Test
    fun `selection composes with generated and jittered occurrences`() {
        val occurrences = listOf(
            occurrence(1, minutes = 30),
            occurrence(2, minutes = 30),
        ).jitterCollisions()

        val selected = Lookahead.select(occurrences, now)

        assertEquals(2, selected.size)
        assertTrue(selected[0].dueAt.isBefore(selected[1].dueAt))
    }

    // ---------------------------------------------------------------- helpers

    private fun occurrence(
        activityId: Long,
        minutes: Long,
        status: OccurrenceStatus = OccurrenceStatus.PENDING,
    ): Occurrence {
        val dueAt = now.plus(Duration.ofMinutes(minutes))
        val local = LocalDateTime.ofInstant(dueAt, ZoneOffset.UTC)
        return Occurrence(
            key = OccurrenceKey.of(activityId, local),
            activityId = activityId,
            title = "Routine $activityId",
            type = ScheduleType.FIXED,
            category = ActivityCategory.GENERAL,
            priority = Priority.NORMAL,
            dueAt = dueAt,
            localDateTime = local,
            status = status,
        )
    }
}
