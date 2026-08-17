package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Quiet hours default to 22:30 → 06:30, which crosses midnight — the case that makes this
 * worth testing at all. Dates are in America/New_York; 2026-05-04 is a Monday.
 */
class QuietHoursPolicyTest {

    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val clock: Clock = Clock.fixed(Instant.parse("2026-05-04T12:00:00Z"), zone)
    private val generator = OccurrenceGenerator(clock)
    private val policy = QuietHoursPolicy(clock)

    private val nightQuiet = AppSettings(
        quietHours = QuietHours(enabled = true, start = LocalTime.of(22, 30), end = LocalTime.of(6, 30)),
    )

    // ------------------------------------------------------- window membership

    @Test
    fun `a 2230 to 0630 window contains 0300`() {
        val quiet = nightQuiet.quietHours

        assertTrue(quiet.crossesMidnight)
        assertTrue(quiet.contains(LocalTime.of(3, 0)))
        assertTrue(quiet.contains(LocalTime.of(22, 30)))
        assertTrue(quiet.contains(LocalTime.of(23, 59)))
        assertTrue(quiet.contains(LocalTime.of(0, 0)))
    }

    @Test
    fun `an occurrence at 0300 inside the window is acted on`() {
        val routine = routine(1, at(3, 0), QuietPolicy.DEFER)

        val result = applyTo(routine)

        assertEquals(QuietPolicy.DEFER, result.single().quietPolicyApplied)
    }

    @Test
    fun `an occurrence outside the window is untouched`() {
        val routine = routine(1, at(12, 0), QuietPolicy.DEFER)

        val before = generate(routine)
        val after = policy.apply(before, listOf(routine), nightQuiet)

        assertEquals(before, after)
        assertNull(after.single().quietPolicyApplied)
    }

    @Test
    fun `quiet hours disabled leaves everything alone`() {
        val routine = routine(1, at(3, 0), QuietPolicy.SUPPRESS)
        val settings = AppSettings(quietHours = nightQuiet.quietHours.copy(enabled = false))

        val before = generate(routine)
        val after = policy.apply(before, listOf(routine), settings)

        assertEquals(before, after)
    }

    // ------------------------------------------------------------------ DEFER

    @Test
    fun `defer moves a small-hours reminder to the first minute after quiet hours end`() {
        val routine = routine(1, at(3, 0), QuietPolicy.DEFER)

        val result = applyTo(routine).single()

        assertEquals("2026-05-04 06:30", result.wall())
        assertEquals(QuietPolicy.DEFER, result.quietPolicyApplied)
        assertEquals(OccurrenceStatus.PENDING, result.status)
    }

    @Test
    fun `defer moves a late-evening reminder to the following morning`() {
        val routine = routine(1, at(23, 0), QuietPolicy.DEFER)

        val result = applyTo(routine).single()

        assertEquals("2026-05-05 06:30", result.wall())
    }

    @Test
    fun `defer keeps the occurrence key so the alarm identity survives the move`() {
        val routine = routine(1, at(3, 0), QuietPolicy.DEFER)
        val before = generate(routine).single()

        val after = policy.apply(listOf(before), listOf(routine), nightQuiet).single()

        assertEquals(before.key, after.key)
        assertTrue(after.dueAt.isAfter(before.dueAt))
    }

    @Test
    fun `deferred reminders across one night coalesce into a single group`() {
        // Four reminders spread across one night: two before midnight, two after. All of
        // them must land in ONE group so the notification layer posts a single catch-up
        // rather than four separate pings at 06:30.
        val routines = listOf(
            routine(1, at(23, 0), QuietPolicy.DEFER),
            routine(2, at(23, 30), QuietPolicy.DEFER),
            routine(3, at(1, 0), QuietPolicy.DEFER),
            routine(4, at(3, 0), QuietPolicy.DEFER),
        )

        // Midday Monday → midday Tuesday, so each routine contributes exactly one.
        val generated = generator.generate(
            routines,
            nightQuiet,
            instant("2026-05-04", "12:00"),
            instant("2026-05-05", "12:00"),
        )
        assertEquals(4, generated.size)

        val applied = policy.apply(generated, routines, nightQuiet)
        val groups = policy.deferredGroups(applied)

        assertEquals(setOf(LocalDate.parse("2026-05-05")), groups.keys)
        val group = groups.getValue(LocalDate.parse("2026-05-05"))
        assertEquals(4, group.size)
        assertEquals(listOf(1L, 2L, 3L, 4L), group.map { it.activityId })
        // Every member shares one moment — that is what makes coalescing possible.
        assertEquals(1, group.map { it.dueAt }.distinct().size)
        assertEquals("2026-05-05 06:30", group.first().wall())
    }

    @Test
    fun `deferred groups separate consecutive nights`() {
        val routine = routine(1, at(23, 0), QuietPolicy.DEFER)

        val generated = generator.generate(
            listOf(routine),
            nightQuiet,
            instant("2026-05-04", "12:00"),
            instant("2026-05-07", "12:00"),
        )
        val groups = policy.deferredGroups(policy.apply(generated, listOf(routine), nightQuiet))

        assertEquals(
            listOf(
                LocalDate.parse("2026-05-05"),
                LocalDate.parse("2026-05-06"),
                LocalDate.parse("2026-05-07"),
            ),
            groups.keys.toList(),
        )
        assertTrue(groups.values.all { it.size == 1 })
    }

    @Test
    fun `deferredGroups is empty when nothing was deferred`() {
        val routine = routine(1, at(3, 0), QuietPolicy.SUPPRESS)

        val groups = policy.deferredGroups(applyTo(routine))

        assertEquals(emptyMap<LocalDate, List<Occurrence>>(), groups)
    }

    @Test
    fun `defer shifts a range endsAt by the same amount`() {
        val routine = Activity(
            id = 1,
            title = "Wind down",
            schedule = Schedule.Range(LocalTime.of(23, 0), LocalTime.of(23, 45)),
            quietPolicy = QuietPolicy.DEFER,
        )

        val result = applyTo(routine).single()

        assertEquals("2026-05-05 06:30", result.wall())
        assertEquals(instant("2026-05-05", "07:15"), result.endsAt)
    }

    // --------------------------------------------------------------- SUPPRESS

    @Test
    fun `suppress records SKIPPED_QUIET and leaves the time alone`() {
        val routine = routine(1, at(3, 0), QuietPolicy.SUPPRESS)
        val before = generate(routine).single()

        val after = applyTo(routine).single()

        assertEquals(OccurrenceStatus.SKIPPED_QUIET, after.status)
        assertEquals(QuietPolicy.SUPPRESS, after.quietPolicyApplied)
        assertEquals(before.dueAt, after.dueAt)
        assertEquals("2026-05-04 03:00", after.wall())
    }

    // ---------------------------------------------------------------- SILENCE

    @Test
    fun `silence keeps the time and only records that the policy fired`() {
        val routine = routine(1, at(3, 0), QuietPolicy.SILENCE)
        val before = generate(routine).single()

        val after = applyTo(routine).single()

        assertEquals(before.dueAt, after.dueAt)
        assertEquals(before.localDateTime, after.localDateTime)
        assertEquals(OccurrenceStatus.PENDING, after.status)
        assertEquals(QuietPolicy.SILENCE, after.quietPolicyApplied)
    }

    // ----------------------------------------------------- IGNORE_QUIET_HOURS

    @Test
    fun `ignore survives a quiet window that covers the whole day`() {
        // Medication does not negotiate with quiet hours.
        val allDayQuiet = AppSettings(
            quietHours = QuietHours(enabled = true, start = LocalTime.of(0, 0), end = LocalTime.MAX),
        )
        val routine = routine(1, at(3, 0), QuietPolicy.IGNORE_QUIET_HOURS)
        val before = generate(routine, allDayQuiet)

        assertTrue(allDayQuiet.quietHours.contains(LocalTime.of(3, 0)))

        val after = policy.apply(before, listOf(routine), allDayQuiet)

        assertEquals(before, after)
        assertNull(after.single().quietPolicyApplied)
        assertEquals(OccurrenceStatus.PENDING, after.single().status)
    }

    // --------------------------------------------------------------- boundary

    @Test
    fun `a reminder exactly at quiet-hours end fires normally`() {
        // The window is half-open, so 06:30 is already outside it. Getting this wrong
        // pushes a 06:30 alarm a whole day forward.
        val routine = routine(1, at(6, 30), QuietPolicy.DEFER)
        val before = generate(routine).single()

        val after = applyTo(routine).single()

        assertEquals(before, after)
        assertNull(after.quietPolicyApplied)
        assertEquals("2026-05-04 06:30", after.wall())
    }

    @Test
    fun `a reminder exactly at quiet-hours start is inside the window`() {
        val routine = routine(1, at(22, 30), QuietPolicy.DEFER)

        val after = applyTo(routine).single()

        assertEquals(QuietPolicy.DEFER, after.quietPolicyApplied)
        assertEquals("2026-05-05 06:30", after.wall())
    }

    // ---------------------------------------------------------------- mixture

    @Test
    fun `every policy is honoured within one batch and nothing is dropped`() {
        val routines = listOf(
            routine(1, at(3, 0), QuietPolicy.DEFER),
            routine(2, at(3, 0), QuietPolicy.SUPPRESS),
            routine(3, at(3, 0), QuietPolicy.SILENCE),
            routine(4, at(3, 0), QuietPolicy.IGNORE_QUIET_HOURS),
        )
        val generated = generator.generate(routines, nightQuiet, dayStart(), dayEnd())
        assertEquals(4, generated.size)

        val applied = policy.apply(generated, routines, nightQuiet)

        assertEquals(4, applied.size)
        assertEquals(generated.map { it.activityId }, applied.map { it.activityId }) // order kept
        assertEquals(
            listOf(
                QuietPolicy.DEFER,
                QuietPolicy.SUPPRESS,
                QuietPolicy.SILENCE,
                null,
            ),
            applied.map { it.quietPolicyApplied },
        )
        assertEquals(
            listOf(
                "2026-05-04 06:30",
                "2026-05-04 03:00",
                "2026-05-04 03:00",
                "2026-05-04 03:00",
            ),
            applied.map { it.wall() },
        )
    }

    @Test
    fun `a defer landing in a spring-forward gap still resolves to a real instant`() {
        // Quiet hours ending at 02:30 on 2026-03-08 in New York: that local time does not
        // exist, so the deferral has to resolve forward rather than produce nonsense.
        val gapQuiet = AppSettings(
            quietHours = QuietHours(enabled = true, start = LocalTime.of(22, 30), end = LocalTime.of(2, 30)),
        )
        val routine = routine(1, at(1, 0), QuietPolicy.DEFER)

        val generated = generator.generate(
            listOf(routine),
            gapQuiet,
            instant("2026-03-08", "00:00"),
            instant("2026-03-09", "00:00"),
        )
        val after = policy.apply(generated, listOf(routine), gapQuiet).single()

        assertEquals("2026-03-08 03:30", after.wall())
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"), after.dueAt)
        assertEquals(QuietPolicy.DEFER, after.quietPolicyApplied)
    }

    // ---------------------------------------------------------------- helpers

    private fun at(hour: Int, minute: Int) = Schedule.Fixed(LocalTime.of(hour, minute))

    private fun routine(id: Long, schedule: Schedule, quietPolicy: QuietPolicy) = Activity(
        id = id,
        title = "Routine $id",
        schedule = schedule,
        quietPolicy = quietPolicy,
    )

    private fun generate(routine: Activity, settings: AppSettings = nightQuiet): List<Occurrence> =
        generator.generate(listOf(routine), settings, dayStart(), dayEnd())

    private fun applyTo(routine: Activity): List<Occurrence> =
        policy.apply(generate(routine), listOf(routine), nightQuiet)

    private fun instant(date: String, time: String): Instant =
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(zone).toInstant()

    private fun dayStart(): Instant = instant("2026-05-04", "00:00")

    private fun dayEnd(): Instant = instant("2026-05-05", "00:00")

    private fun Occurrence.wall(): String = dueAt.atZone(zone).format(WALL_CLOCK)

    private companion object {
        val WALL_CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
