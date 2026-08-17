package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * All dates below are real calendar dates in America/New_York:
 *  - 2026-05-04 is a Monday, 2026-05-03 a Sunday, 2026-05-02 a Saturday.
 *  - 2026-03-08 (Sunday) is US spring-forward: 02:00 → 03:00, so 02:30 does not exist.
 *  - 2026-11-01 (Sunday) is US fall-back: 02:00 → 01:00, so 01:00–02:00 happens twice.
 */
class OccurrenceGeneratorTest {

    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val clock: Clock = Clock.fixed(Instant.parse("2026-05-04T12:00:00Z"), zone)
    private val generator = OccurrenceGenerator(clock)
    private val settings = AppSettings()

    // ------------------------------------------------------------------ FIXED

    @Test
    fun `fixed schedule produces one occurrence per matching day`() {
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(8, 0)))

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-05-04", "00:00"),
            at("2026-05-07", "00:00"),
        )

        assertEquals(
            listOf("2026-05-04 08:00", "2026-05-05 08:00", "2026-05-06 08:00"),
            result.map { it.wall() },
        )
        assertEquals(listOf(ScheduleType.FIXED), result.map { it.type }.distinct())
    }

    @Test
    fun `disabled routine produces nothing`() {
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(8, 0)))
            .copy(enabled = false)

        val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())

        assertEquals(emptyList<Occurrence>(), result)
    }

    @Test
    fun `weekday outside repeatDays produces nothing`() {
        // 2026-05-04 is a Monday; this routine only runs at the weekend.
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(8, 0)))
            .copy(repeatDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))

        val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())

        assertEquals(emptyList<Occurrence>(), result)
    }

    @Test
    fun `window is half-open - from inclusive, to exclusive`() {
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(8, 0)))
        val due = at("2026-05-04", "08:00")

        val startInclusive = generator.generate(listOf(routine), settings, due, due.plusMillis(1))
        val endExclusive = generator.generate(listOf(routine), settings, due.minusSeconds(3600), due)

        assertEquals(1, startInclusive.size)
        assertEquals(0, endExclusive.size)
    }

    // --------------------------------------------------------------- INTERVAL

    @Test
    fun `every 90 minutes from 0900 to 1800 yields exactly seven nudges`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(90),
                start = LocalTime.of(9, 0),
                end = LocalTime.of(18, 0),
            ),
        )

        val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())

        assertEquals(
            listOf(
                "2026-05-04 09:00",
                "2026-05-04 10:30",
                "2026-05-04 12:00",
                "2026-05-04 13:30",
                "2026-05-04 15:00",
                "2026-05-04 16:30",
                "2026-05-04 18:00",
            ),
            result.map { it.wall() },
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), result.map { it.intervalIndex })
        assertEquals(List(7) { 7 }, result.map { it.intervalTotal })
        assertTrue(result.all { it.isInterval })
    }

    @Test
    fun `interval end is included only when it lands exactly on a step`() {
        val onStep = Schedule.Interval(Duration.ofMinutes(45), LocalTime.of(9, 0), LocalTime.of(10, 30))
        val offStep = Schedule.Interval(Duration.ofMinutes(50), LocalTime.of(9, 0), LocalTime.of(10, 30))

        val onStepTimes = generator
            .generate(routine(1, onStep), settings, dayStart(), dayEnd())
            .map { it.wall() }
        val offStepTimes = generator
            .generate(routine(2, offStep), settings, dayStart(), dayEnd())
            .map { it.wall() }

        assertEquals(
            listOf("2026-05-04 09:00", "2026-05-04 09:45", "2026-05-04 10:30"),
            onStepTimes,
        )
        // 09:00, 09:50, then 10:40 overshoots — 10:30 is never a step, so it is dropped.
        assertEquals(listOf("2026-05-04 09:00", "2026-05-04 09:50"), offStepTimes)
    }

    @Test
    fun `interval generation is bounded even at the smallest legal step`() {
        // The tightest window the model permits: one-minute nudges across the whole day.
        // If step expansion could run away, this is where it would.
        val routine = routine(
            id = 1,
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(1),
                start = LocalTime.of(0, 0),
                end = LocalTime.of(23, 59),
            ),
        )

        val elapsed = measureMillis {
            val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())
            assertEquals(1440, result.size)
            assertEquals(1440, result.first().intervalTotal)
        }

        assertTrue("expansion took ${elapsed}ms", elapsed < 1_000)
    }

    // ----------------------------------------------------------------- ANCHOR

    @Test
    fun `anchor applies a positive offset to the wake time`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Anchor(AnchorPoint.WAKE, Duration.ofMinutes(10)),
        )

        val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())

        // wake 07:00 + 10 min
        assertEquals(listOf("2026-05-04 07:10"), result.map { it.wall() })
        assertEquals(ScheduleType.ANCHOR, result.single().type)
    }

    @Test
    fun `anchor offset that stays on the same day - sleep 2300 minus 30 minutes`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-30)),
        )

        val result = generator.generate(listOf(routine), settings, dayStart(), dayEnd())

        assertEquals(listOf("2026-05-04 22:30"), result.map { it.wall() })
    }

    @Test
    fun `anchor offset can spill onto the previous day and the weekday test uses the anchor date`() {
        // "8 hours before I wake up." Wake is 07:00, so this fires at 23:00 the night
        // BEFORE. The routine repeats on Mondays only: the Monday anchor (2026-05-04)
        // must fire on Sunday evening, and the Sunday anchor must not fire at all.
        val routine = routine(
            id = 1,
            schedule = Schedule.Anchor(AnchorPoint.WAKE, Duration.ofHours(-8)),
        ).copy(repeatDays = setOf(DayOfWeek.MONDAY))

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-05-02", "00:00"), // Saturday
            at("2026-05-05", "00:00"), // Tuesday
        )

        // Exactly one: Sunday 23:00, owned by Monday. Not Saturday 23:00 (Sunday anchor),
        // and not Monday 23:00 (that would be Tuesday's anchor, outside repeatDays).
        assertEquals(listOf("2026-05-03 23:00"), result.map { it.wall() })
        assertEquals(DayOfWeek.SUNDAY, result.single().localDateTime.dayOfWeek)
    }

    @Test
    fun `anchor offset can spill onto the following day`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofHours(2)),
        ).copy(repeatDays = setOf(DayOfWeek.MONDAY))

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-05-03", "00:00"),
            at("2026-05-06", "00:00"),
        )

        // sleep 23:00 + 2h → 01:00 on Tuesday, still owned by Monday.
        assertEquals(listOf("2026-05-05 01:00"), result.map { it.wall() })
    }

    // ------------------------------------------------------------------ RANGE

    @Test
    fun `range fires at its start and records endsAt`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Range(LocalTime.of(9, 30), LocalTime.of(12, 0)),
        )

        val occurrence = generator
            .generate(listOf(routine), settings, dayStart(), dayEnd())
            .single()

        assertEquals("2026-05-04 09:30", occurrence.wall())
        assertEquals(at("2026-05-04", "12:00"), occurrence.endsAt)
        assertEquals(ScheduleType.RANGE, occurrence.type)
    }

    @Test
    fun `range crossing midnight ends on the following day`() {
        val schedule = Schedule.Range(LocalTime.of(22, 0), LocalTime.of(6, 0))
        assertTrue(schedule.crossesMidnight)

        val occurrence = generator
            .generate(routine(1, schedule), settings, dayStart(), dayEnd())
            .single()

        assertEquals("2026-05-04 22:00", occurrence.wall())
        assertEquals(at("2026-05-05", "06:00"), occurrence.endsAt)
    }

    @Test
    fun `endsAt is only set for range schedules`() {
        val fixed = generator
            .generate(routine(1, Schedule.Fixed(LocalTime.of(8, 0))), settings, dayStart(), dayEnd())
            .single()

        assertNull(fixed.endsAt)
    }

    // -------------------------------------------------------------------- DST

    @Test
    fun `spring forward - a local time inside the gap still produces exactly one occurrence`() {
        // 02:30 does not exist on 2026-03-08 in New York. It must not vanish, and it must
        // not double up: the zone resolves it forward to 03:30 EDT.
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(2, 30)))

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-03-08", "00:00"),
            at("2026-03-09", "00:00"),
        )

        assertEquals(1, result.size)
        assertEquals("2026-03-08 03:30", result.single().wall())
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"), result.single().dueAt)
        // The recorded local time is the one that really happened, not the impossible one.
        assertEquals(LocalDateTime.parse("2026-03-08T03:30"), result.single().localDateTime)
    }

    @Test
    fun `fall back - an ambiguous local time produces one occurrence at the earlier offset`() {
        // 01:30 happens twice on 2026-11-01 in New York: once at EDT (-04:00) and again at
        // EST (-05:00). Exactly one occurrence, and it is the earlier of the two.
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(1, 30)))

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-11-01", "00:00"),
            at("2026-11-02", "00:00"),
        )

        assertEquals(1, result.size)
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"), result.single().dueAt) // EDT
        assertEquals(LocalDateTime.parse("2026-11-01T01:30"), result.single().localDateTime)
    }

    @Test
    fun `interval across fall back keeps wall-clock steps, not fixed elapsed time`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Interval(
                every = Duration.ofHours(2),
                start = LocalTime.of(0, 0),
                end = LocalTime.of(6, 0),
            ),
        )

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-11-01", "00:00"),
            at("2026-11-02", "00:00"),
        )

        assertEquals(
            listOf(
                "2026-11-01 00:00",
                "2026-11-01 02:00",
                "2026-11-01 04:00",
                "2026-11-01 06:00",
            ),
            result.map { it.wall() },
        )
        // The proof: two wall-clock hours took three real hours across the repeated hour.
        // Fixed-elapsed stepping would have produced 01:00 on the wall here.
        assertEquals(
            Duration.ofHours(3),
            Duration.between(result[0].dueAt, result[1].dueAt),
        )
        assertEquals(Instant.parse("2026-11-01T04:00:00Z"), result[0].dueAt)
        assertEquals(Instant.parse("2026-11-01T07:00:00Z"), result[1].dueAt)
    }

    @Test
    fun `interval across spring forward keeps wall-clock steps`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Interval(
                every = Duration.ofHours(2),
                start = LocalTime.of(0, 0),
                end = LocalTime.of(6, 0),
            ),
        )

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-03-08", "00:00"),
            at("2026-03-09", "00:00"),
        )

        // The 02:00 step is swallowed by the gap and resolves to 03:00; 04:00 and 06:00
        // remain exactly where the wall clock says they should be.
        assertEquals(
            listOf(
                "2026-03-08 00:00",
                "2026-03-08 03:00",
                "2026-03-08 04:00",
                "2026-03-08 06:00",
            ),
            result.map { it.wall() },
        )
        assertEquals(listOf(1, 2, 3, 4), result.map { it.intervalIndex })
        assertEquals(
            Duration.ofHours(1),
            Duration.between(result[1].dueAt, result[2].dueAt),
        )
    }

    // --------------------------------------------------------------- ordering

    @Test
    fun `results are sorted ascending by dueAt across routines`() {
        val routines = listOf(
            routine(3, Schedule.Fixed(LocalTime.of(21, 0))),
            routine(1, Schedule.Fixed(LocalTime.of(7, 0))),
            routine(2, Schedule.Interval(Duration.ofHours(6), LocalTime.of(8, 0), LocalTime.of(20, 0))),
        )

        val result = generator.generate(routines, settings, dayStart(), dayEnd())

        assertEquals(
            listOf(
                "2026-05-04 07:00",
                "2026-05-04 08:00",
                "2026-05-04 14:00",
                "2026-05-04 20:00",
                "2026-05-04 21:00",
            ),
            result.map { it.wall() },
        )
        assertEquals(result.map { it.dueAt }, result.map { it.dueAt }.sorted())
    }

    @Test
    fun `generation is deterministic - identical input yields identical output`() {
        val routines = listOf(
            routine(7, Schedule.Fixed(LocalTime.of(8, 0))),
            routine(9, Schedule.Interval(Duration.ofMinutes(90), LocalTime.of(9, 0), LocalTime.of(18, 0))),
        )

        val first = generator.generate(routines, settings, dayStart(), dayEnd())
        val second = generator.generate(routines, settings, dayStart(), dayEnd())

        assertEquals(first, second)
        assertEquals(first.map { it.key }, second.map { it.key })
        assertEquals("7|2026-05-04T08:00", first.first().key)
    }

    // ----------------------------------------------------------------- jitter

    @Test
    fun `colliding occurrences are spread deterministically inside their minute`() {
        val routines = listOf(
            routine(1, Schedule.Fixed(LocalTime.of(8, 0))),
            routine(2, Schedule.Fixed(LocalTime.of(8, 0))),
            routine(4, Schedule.Fixed(LocalTime.of(8, 0))),
        )

        val jittered = generator
            .generate(routines, settings, dayStart(), dayEnd())
            .jitterCollisions()

        // slot = activityId mod 4, each slot 15 seconds wide.
        assertEquals(listOf(4L, 1L, 2L), jittered.map { it.activityId })
        assertEquals(
            listOf(
                Instant.parse("2026-05-04T12:00:00Z"), // 08:00:00 EDT, id 4 → slot 0
                Instant.parse("2026-05-04T12:00:15Z"), // id 1 → slot 1
                Instant.parse("2026-05-04T12:00:30Z"), // id 2 → slot 2
            ),
            jittered.map { it.dueAt },
        )
        assertEquals(
            listOf("2026-05-04T08:00", "2026-05-04T08:00:15", "2026-05-04T08:00:30"),
            jittered.map { it.localDateTime.toString() },
        )
    }

    @Test
    fun `jitter is pure and idempotent`() {
        val routines = (1L..5L).map { routine(it, Schedule.Fixed(LocalTime.of(8, 0))) }
        val generated = generator.generate(routines, settings, dayStart(), dayEnd())

        val once = generated.jitterCollisions()
        val twice = generated.jitterCollisions().jitterCollisions()
        val again = generated.jitterCollisions()

        assertEquals(once, again) // same input → same output
        assertEquals(once, twice) // re-applying does not drift
    }

    @Test
    fun `jitter leaves occurrences that do not share a minute alone`() {
        val routines = listOf(
            routine(1, Schedule.Fixed(LocalTime.of(8, 0))),
            routine(2, Schedule.Fixed(LocalTime.of(9, 0))),
        )
        val generated = generator.generate(routines, settings, dayStart(), dayEnd())

        val jittered = generated.jitterCollisions()

        assertEquals(generated, jittered)
    }

    @Test
    fun `jitter preserves the occurrence key so alarm identity survives`() {
        val routines = listOf(
            routine(1, Schedule.Fixed(LocalTime.of(8, 0))),
            routine(2, Schedule.Fixed(LocalTime.of(8, 0))),
        )
        val generated = generator.generate(routines, settings, dayStart(), dayEnd())

        val jittered = generated.jitterCollisions()

        assertEquals(generated.map { it.key }.sorted(), jittered.map { it.key }.sorted())
    }

    // ------------------------------------------------------------ performance

    @Test
    fun `twenty routines with forty occurrences each generate well under 500ms`() {
        val routines = (1L..20L).map { id ->
            routine(
                id = id,
                schedule = Schedule.Interval(
                    every = Duration.ofMinutes(15),
                    start = LocalTime.of(8, 0),
                    end = LocalTime.of(18, 0),
                ),
            )
        }

        // Warm the JIT so the measurement is of the engine, not of class loading.
        repeat(3) { generator.generate(routines, settings, dayStart(), dayEnd()) }

        var produced = 0
        val elapsed = measureMillis {
            produced = generator.generate(routines, settings, dayStart(), dayEnd()).size
        }

        assertEquals(20 * 41, produced)
        assertTrue("generation took ${elapsed}ms", elapsed < 500)
    }

    @Test
    fun `generateAhead reads the window from the injected clock`() {
        val routine = routine(id = 1, schedule = Schedule.Fixed(LocalTime.of(20, 0)))

        // The fixed clock sits at 2026-05-04T12:00Z, i.e. 08:00 local.
        val result = generator.generateAhead(listOf(routine), settings, Duration.ofDays(2))

        assertEquals(listOf("2026-05-04 20:00", "2026-05-05 20:00"), result.map { it.wall() })
    }

    // ---------------------------------------------------------------- helpers

    /**
     * On a spring-forward day an interval short enough to straddle the gap asks for two
     * different wall-clock times that resolve to the SAME instant: 02:00 and 03:00 both
     * become 03:00. Without de-duplication the user gets the same nudge twice at exactly
     * the same moment, from two alarms with different keys.
     */
    @Test
    fun `interval across spring-forward never yields two occurrences at the same instant`() {
        val routine = routine(
            id = 1,
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(30),
                start = LocalTime.of(1, 0),
                end = LocalTime.of(4, 0),
            ),
        )

        val result = generator.generate(
            listOf(routine),
            settings,
            at("2026-03-08", "00:00"),
            at("2026-03-09", "00:00"),
        )

        assertEquals(
            "duplicate instants: " + result.map { it.wall() },
            result.size,
            result.map { it.dueAt }.distinct().size,
        )
        // 01:00 and 01:30 in EST, then 03:00, 03:30, 04:00 in EDT. The 02:00 and 02:30
        // steps collapse onto 03:00 and 03:30, which already exist as their own steps.
        assertEquals(
            listOf("2026-03-08 01:00", "2026-03-08 01:30", "2026-03-08 03:00", "2026-03-08 03:30", "2026-03-08 04:00"),
            result.map { it.wall() },
        )
        // Index/total must describe the surviving list, not the pre-collapse one.
        assertEquals(listOf(1, 2, 3, 4, 5), result.map { it.intervalIndex })
        assertEquals(listOf(5, 5, 5, 5, 5), result.map { it.intervalTotal })
    }

    private fun routine(id: Long, schedule: Schedule) = Activity(
        id = id,
        title = "Routine $id",
        schedule = schedule,
    )

    private fun at(date: String, time: String): Instant =
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(zone).toInstant()

    private fun dayStart(): Instant = at("2026-05-04", "00:00")

    private fun dayEnd(): Instant = at("2026-05-05", "00:00")

    private fun Occurrence.wall(): String = dueAt.atZone(zone).format(WALL_CLOCK)

    private inline fun measureMillis(block: () -> Unit): Long {
        val started = System.nanoTime()
        block()
        return (System.nanoTime() - started) / 1_000_000
    }

    private companion object {
        val WALL_CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
