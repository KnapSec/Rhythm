package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.Badge
import com.knapsec.rhythm.core.model.BadgeId
import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.GamificationState
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.core.model.StreakSummary
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

/** The outcome of one evaluation: the whole derived state, plus what just got earned. */
data class GamificationResult(
    val state: GamificationState,
    val newlyUnlocked: List<Badge>,
)

/**
 * Recomputes the entire gamification state from the completion history.
 *
 * Nothing here is incremental. Progress, XP, level and badge state are *derived* every
 * time from [tallies] and [completed], which means the badge wall is self-healing: a
 * bad write, a restored backup or a re-imported history all converge on the same answer.
 *
 * The one thing that genuinely cannot be recomputed is *when* a badge was earned, so
 * that — and only that — is persisted and passed back in as [previousUnlocks]. A badge
 * already in that map stays unlocked with its original date for ever, even if the
 * underlying progress later falls back below the target. Breaking a streak must not
 * un-earn "7-Day Streak".
 */
class GamificationEngine(private val clock: Clock) {

    private val streakCalculator = StreakCalculator(clock)

    fun evaluate(
        tallies: List<DayTally>,
        completed: List<Occurrence>,
        previousUnlocks: Map<BadgeId, LocalDate>,
    ): GamificationResult {
        val today = LocalDate.now(clock)
        val streaks = streakCalculator.summarise(tallies)
        val totalCompleted = completed.size
        val xp = xpFor(totalCompleted, streaks)

        val hasPerfectDay = streaks.perfectDays > 0
        val progressById = deriveProgress(streaks, completed, hasPerfectDay)

        val badges = ArrayList<Badge>(BadgeCatalog.all.size)
        val newlyUnlocked = ArrayList<Badge>()

        for (template in BadgeCatalog.all) {
            val raw = progressById[template.id] ?: 0
            val progress = raw.coerceIn(0, template.target)
            val alreadyUnlockedOn = previousUnlocks[template.id]
            val justCrossed = alreadyUnlockedOn == null && progress >= template.target

            val badge = template.copy(
                progress = progress,
                unlockedOn = alreadyUnlockedOn ?: if (justCrossed) today else null,
            )
            badges += badge
            if (justCrossed) newlyUnlocked += badge
        }

        val state = GamificationState(
            totalCompleted = totalCompleted,
            streaks = streaks,
            xp = xp,
            level = LevelCurve.levelFor(xp),
            badges = badges,
            categoryTotals = completed.groupingBy { it.category }.eachCount(),
        )
        return GamificationResult(state = state, newlyUnlocked = newlyUnlocked)
    }

    /** Ported verbatim from the prototype so existing XP totals stay comparable. */
    private fun xpFor(totalCompleted: Int, streaks: StreakSummary): Int =
        (totalCompleted * 25) + (streaks.current * 50) + (streaks.perfectDays * 60)

    private fun deriveProgress(
        streaks: StreakSummary,
        completed: List<Occurrence>,
        hasPerfectDay: Boolean,
    ): Map<BadgeId, Int> {
        var beforeNine = 0
        var mindfulness = 0
        var healthOrMovement = 0
        var intervals = 0
        var evening = 0

        for (occurrence in completed) {
            val time = occurrence.localDateTime.toLocalTime()
            if (time < MORNING_CUTOFF) beforeNine++
            when (occurrence.category) {
                ActivityCategory.MINDFULNESS -> mindfulness++
                ActivityCategory.HEALTH, ActivityCategory.MOVEMENT -> healthOrMovement++
                else -> Unit
            }
            if (occurrence.type == ScheduleType.INTERVAL) intervals++
            // A single occurrence counts once toward the wind-down badge whether it
            // qualifies by category, by clock time, or by both — a 21:30 sleep routine is
            // one evening routine, not two.
            if (occurrence.category == ActivityCategory.SLEEP || time >= EVENING_CUTOFF) evening++
        }

        val currentStreak = streaks.current
        return mapOf(
            BadgeId.STREAK_3 to currentStreak,
            BadgeId.STREAK_7 to currentStreak,
            BadgeId.STREAK_14 to currentStreak,
            BadgeId.STREAK_30 to currentStreak,
            BadgeId.MORNING_PERSON to beforeNine,
            BadgeId.PRODUCTIVITY_PRO to completed.size,
            BadgeId.CENTURY_CLUB to completed.size,
            BadgeId.MINDFULNESS_MASTER to mindfulness,
            BadgeId.HEALTH_HERO to healthOrMovement,
            BadgeId.INTERVAL_ACE to intervals,
            BadgeId.NIGHT_OWL to evening,
            BadgeId.PERFECT_DAY to if (hasPerfectDay) 1 else 0,
        )
    }

    private companion object {
        val MORNING_CUTOFF: LocalTime = LocalTime.of(9, 0)
        val EVENING_CUTOFF: LocalTime = LocalTime.of(21, 0)
    }
}
