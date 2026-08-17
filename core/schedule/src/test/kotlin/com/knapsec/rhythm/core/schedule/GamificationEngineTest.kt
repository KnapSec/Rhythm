package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.Badge
import com.knapsec.rhythm.core.model.BadgeId
import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceKey
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.ScheduleType
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamificationEngineTest {

    private val today: LocalDate = LocalDate.of(2026, 8, 17)
    private val clock: Clock = Clock.fixed(
        Instant.parse("2026-08-17T10:15:00Z"),
        ZoneOffset.UTC,
    )
    private val engine = GamificationEngine(clock)

    // -- fixtures ---------------------------------------------------------------------

    private fun tally(daysAgo: Int, scheduled: Int, completed: Int) =
        DayTally(today.minusDays(daysAgo.toLong()), scheduled, completed)

    /**
     * A run of *active but not perfect* days ending today (or [endingDaysAgo] days ago).
     * Deliberately imperfect so that streak assertions are not entangled with PERFECT_DAY.
     */
    private fun streakOf(days: Int, endingDaysAgo: Int = 0): List<DayTally> =
        (0 until days).map { tally(endingDaysAgo + it, 2, 1) }

    /** A run of fully-completed days ending today. */
    private fun perfectStreakOf(days: Int): List<DayTally> =
        (0 until days).map { tally(it, 1, 1) }

    private var nextId = 1L

    private fun done(
        at: LocalDateTime = LocalDateTime.of(today, LocalTime.of(12, 0)),
        category: ActivityCategory = ActivityCategory.GENERAL,
        type: ScheduleType = ScheduleType.FIXED,
    ): Occurrence {
        val id = nextId++
        return Occurrence(
            key = OccurrenceKey.of(id, at),
            activityId = id,
            title = "Routine $id",
            type = type,
            category = category,
            priority = Priority.NORMAL,
            dueAt = at.toInstant(ZoneOffset.UTC),
            localDateTime = at,
            status = OccurrenceStatus.DONE,
        )
    }

    private fun at(hour: Int, minute: Int = 0): LocalDateTime =
        LocalDateTime.of(today, LocalTime.of(hour, minute))

    private fun List<Badge>.byId(id: BadgeId): Badge = first { it.id == id }

    // -- catalogue --------------------------------------------------------------------

    @Test
    fun `catalogue defines every badge exactly once`() {
        assertEquals(12, BadgeCatalog.all.size)
        assertEquals(BadgeId.entries.toSet(), BadgeCatalog.all.map { it.id }.toSet())
        assertEquals(BadgeCatalog.all.size, BadgeCatalog.all.distinctBy { it.id }.size)
        assertTrue(BadgeCatalog.all.all { it.target > 0 })
        assertTrue(BadgeCatalog.all.all { it.name.isNotBlank() && it.icon.isNotBlank() })
    }

    // -- empty state ------------------------------------------------------------------

    @Test
    fun `empty input produces a valid level one state`() {
        val result = engine.evaluate(emptyList(), emptyList(), emptyMap())

        assertEquals(0, result.state.totalCompleted)
        assertEquals(0, result.state.xp)
        assertEquals(1, result.state.level.level)
        assertEquals("Novice Rhythm", result.state.level.title)
        assertEquals(12, result.state.badges.size)
        assertTrue(result.state.badges.none { it.unlocked })
        assertTrue(result.state.unlockedBadges.isEmpty())
        assertTrue(result.newlyUnlocked.isEmpty())
        assertTrue(result.state.categoryTotals.isEmpty())
        assertEquals(0, result.state.streaks.current)
    }

    // -- xp and level -----------------------------------------------------------------

    @Test
    fun `xp is completions plus streak plus perfect days`() {
        // 3 perfect days ending today -> current streak 3, perfectDays 3.
        val tallies = perfectStreakOf(3)
        val completed = List(4) { done() }

        val result = engine.evaluate(tallies, completed, emptyMap())

        val expected = (4 * 25) + (3 * 50) + (3 * 60) // 100 + 150 + 180 = 430
        assertEquals(430, expected)
        assertEquals(expected, result.state.xp)
        // Level boundaries: L2 at 100 xp, L3 at 270 xp, L4 at 475 xp.
        assertEquals(3, result.state.level.level)
        assertEquals(160, result.state.level.xpIntoLevel)
        assertEquals(205, result.state.level.xpForLevel)
        assertEquals("Habit Architect", result.state.level.title)
    }

    @Test
    fun `xp ignores days that were only partly completed`() {
        // Same completions, but no day was finished in full -> no perfect-day bonus.
        val result = engine.evaluate(streakOf(3), List(4) { done() }, emptyMap())

        assertEquals((4 * 25) + (3 * 50), result.state.xp)
    }

    // -- progress derivation ----------------------------------------------------------

    @Test
    fun `morning person counts completions before nine`() {
        val completed = listOf(
            done(at(6, 30)),
            done(at(8, 59)),
            done(at(9, 0)),   // 09:00 is not "before 9"
            done(at(11, 0)),
        )

        val badges = engine.evaluate(emptyList(), completed, emptyMap()).state.badges

        assertEquals(2, badges.byId(BadgeId.MORNING_PERSON).progress)
    }

    @Test
    fun `night owl counts sleep routines and late completions without double counting`() {
        val completed = listOf(
            done(at(21, 0), ActivityCategory.GENERAL),      // late
            done(at(22, 30), ActivityCategory.GENERAL),     // late
            done(at(21, 30), ActivityCategory.SLEEP),       // late AND sleep -> counts once
            done(at(14, 0), ActivityCategory.SLEEP),        // sleep prep in the afternoon
            done(at(20, 59), ActivityCategory.GENERAL),     // neither
        )

        val badges = engine.evaluate(emptyList(), completed, emptyMap()).state.badges

        assertEquals(4, badges.byId(BadgeId.NIGHT_OWL).progress)
    }

    @Test
    fun `mindfulness health and interval progress come from the right slices`() {
        val completed = listOf(
            done(category = ActivityCategory.MINDFULNESS),
            done(category = ActivityCategory.MINDFULNESS),
            done(category = ActivityCategory.HEALTH),
            done(category = ActivityCategory.MOVEMENT),
            done(category = ActivityCategory.MOVEMENT),
            done(category = ActivityCategory.NUTRITION, type = ScheduleType.INTERVAL),
            done(category = ActivityCategory.HEALTH, type = ScheduleType.INTERVAL),
            done(type = ScheduleType.RANGE),
        )

        val badges = engine.evaluate(emptyList(), completed, emptyMap()).state.badges

        assertEquals(2, badges.byId(BadgeId.MINDFULNESS_MASTER).progress)
        assertEquals(4, badges.byId(BadgeId.HEALTH_HERO).progress) // 2 HEALTH + 2 MOVEMENT
        assertEquals(2, badges.byId(BadgeId.INTERVAL_ACE).progress)
        assertEquals(8, badges.byId(BadgeId.CENTURY_CLUB).progress)
    }

    @Test
    fun `category totals mirror the completed occurrences`() {
        val completed = listOf(
            done(category = ActivityCategory.FOCUS),
            done(category = ActivityCategory.FOCUS),
            done(category = ActivityCategory.SLEEP),
        )

        val totals = engine.evaluate(emptyList(), completed, emptyMap()).state.categoryTotals

        assertEquals(2, totals[ActivityCategory.FOCUS])
        assertEquals(1, totals[ActivityCategory.SLEEP])
        assertNull(totals[ActivityCategory.HEALTH])
    }

    @Test
    fun `perfect day badge needs a fully completed day not merely a busy one`() {
        val busyButIncomplete = engine.evaluate(
            listOf(tally(0, 9, 6)),
            List(6) { done() },
            emptyMap(),
        )
        assertEquals(0, busyButIncomplete.state.badges.byId(BadgeId.PERFECT_DAY).progress)
        assertFalse(busyButIncomplete.state.badges.byId(BadgeId.PERFECT_DAY).unlocked)

        val fullyCompleted = engine.evaluate(
            listOf(tally(0, 2, 2)),
            List(2) { done() },
            emptyMap(),
        )
        assertEquals(1, fullyCompleted.state.badges.byId(BadgeId.PERFECT_DAY).progress)
        assertTrue(fullyCompleted.state.badges.byId(BadgeId.PERFECT_DAY).unlocked)
    }

    @Test
    fun `progress is clamped to the target`() {
        val completed = List(60) { done() }

        val badges = engine.evaluate(streakOf(40), completed, emptyMap()).state.badges

        assertEquals(50, badges.byId(BadgeId.PRODUCTIVITY_PRO).progress) // capped
        assertEquals(60, badges.byId(BadgeId.CENTURY_CLUB).progress)     // still short of 100
        assertEquals(30, badges.byId(BadgeId.STREAK_30).progress)        // capped from 40
        assertEquals(3, badges.byId(BadgeId.STREAK_3).progress)          // capped from 40
        assertTrue(badges.all { it.progress <= it.target })
        assertTrue(badges.all { it.progressFraction in 0f..1f })
    }

    // -- unlocking --------------------------------------------------------------------

    @Test
    fun `a badge is newly unlocked only on the evaluation that crosses its target`() {
        val twoDayStreak = engine.evaluate(streakOf(2), listOf(done()), emptyMap())
        assertTrue(twoDayStreak.newlyUnlocked.none { it.id == BadgeId.STREAK_3 })
        assertNull(twoDayStreak.state.badges.byId(BadgeId.STREAK_3).unlockedOn)

        val crossing = engine.evaluate(streakOf(3), listOf(done()), emptyMap())
        assertEquals(listOf(BadgeId.STREAK_3), crossing.newlyUnlocked.map { it.id })
        assertEquals(today, crossing.state.badges.byId(BadgeId.STREAK_3).unlockedOn)

        // Feed the unlock date back in, as the repository would.
        val persisted = crossing.newlyUnlocked.associate { it.id to it.unlockedOn!! }
        val afterwards = engine.evaluate(streakOf(4), listOf(done()), persisted)

        assertTrue(
            "already-earned badges must not be re-announced",
            afterwards.newlyUnlocked.isEmpty(),
        )
        assertEquals(today, afterwards.state.badges.byId(BadgeId.STREAK_3).unlockedOn)
    }

    /**
     * The single most important behaviour in this file: badges are derived, but the
     * unlock is permanent. Missing a day may reset the streak counter; it must never
     * take a badge away.
     */
    @Test
    fun `a broken streak does not un-earn an already unlocked badge`() {
        val earnedOn = today.minusDays(10)
        val previousUnlocks = mapOf(BadgeId.STREAK_7 to earnedOn, BadgeId.STREAK_3 to earnedOn)

        // History whose most recent activity is far in the past -> current streak is 0.
        val brokenHistory = streakOf(days = 7, endingDaysAgo = 10)
        val result = engine.evaluate(brokenHistory, listOf(done()), previousUnlocks)

        assertEquals("streak really is broken", 0, result.state.streaks.current)

        val sevenDay = result.state.badges.byId(BadgeId.STREAK_7)
        assertTrue("7-Day Streak must stay unlocked", sevenDay.unlocked)
        assertEquals("original unlock date must survive", earnedOn, sevenDay.unlockedOn)
        assertEquals("progress is honest about the current streak", 0, sevenDay.progress)

        assertEquals(earnedOn, result.state.badges.byId(BadgeId.STREAK_3).unlockedOn)
        assertTrue(result.newlyUnlocked.isEmpty())

        // ...and a badge never earned is still locked.
        assertFalse(result.state.badges.byId(BadgeId.STREAK_14).unlocked)
        assertEquals(2, result.state.unlockedBadges.size)
    }

    @Test
    fun `a persisted unlock date is never overwritten by a later re-earn`() {
        val earnedOn = today.minusDays(30)
        val previousUnlocks = mapOf(BadgeId.STREAK_3 to earnedOn)

        // Progress is comfortably back above the target again.
        val result = engine.evaluate(streakOf(9), listOf(done()), previousUnlocks)

        assertEquals(earnedOn, result.state.badges.byId(BadgeId.STREAK_3).unlockedOn)
        assertTrue(result.newlyUnlocked.none { it.id == BadgeId.STREAK_3 })
        // STREAK_7 crosses for the first time on this evaluation.
        assertEquals(listOf(BadgeId.STREAK_7), result.newlyUnlocked.map { it.id })
        assertEquals(today, result.state.badges.byId(BadgeId.STREAK_7).unlockedOn)
    }

    @Test
    fun `several badges can unlock in a single evaluation`() {
        val completed = List(50) { done(at(7, 0), ActivityCategory.MINDFULNESS) }

        val result = engine.evaluate(perfectStreakOf(3), completed, emptyMap())

        val unlocked = result.newlyUnlocked.map { it.id }.toSet()
        assertTrue(unlocked.containsAll(
            setOf(
                BadgeId.STREAK_3,
                BadgeId.MORNING_PERSON,
                BadgeId.PRODUCTIVITY_PRO,
                BadgeId.MINDFULNESS_MASTER,
                BadgeId.PERFECT_DAY,
            ),
        ))
        assertFalse(unlocked.contains(BadgeId.CENTURY_CLUB))
        assertFalse(unlocked.contains(BadgeId.STREAK_7))
        assertTrue(result.newlyUnlocked.all { it.unlockedOn == today })
    }

    @Test
    fun `evaluation is deterministic and repeatable`() {
        val tallies = streakOf(5)
        val completed = List(12) { done(at(8, 0), ActivityCategory.HEALTH) }

        val first = engine.evaluate(tallies, completed, emptyMap())
        val second = engine.evaluate(tallies, completed, emptyMap())

        assertEquals(first.state, second.state)
        assertEquals(first.newlyUnlocked, second.newlyUnlocked)
    }

    @Test
    fun `badges are returned in catalogue order and always complete`() {
        val result = engine.evaluate(streakOf(1), listOf(done()), emptyMap())

        assertEquals(BadgeCatalog.all.map { it.id }, result.state.badges.map { it.id })
        BadgeCatalog.all.forEach { template ->
            val live = result.state.badges.byId(template.id)
            assertEquals(template.name, live.name)
            assertEquals(template.description, live.description)
            assertEquals(template.category, live.category)
            assertEquals(template.icon, live.icon)
            assertEquals(template.target, live.target)
        }
        assertNotNull(result.state.level.title)
    }
}
