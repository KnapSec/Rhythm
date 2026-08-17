package com.knapsec.rhythm.core.model

import java.time.LocalDate

enum class BadgeCategory { STREAK, HABITS, VOLUME, MASTERY }

/**
 * A badge definition. Note that [progress] and [unlocked] are *derived* from the
 * completion history on every evaluation rather than stored as mutable state — that
 * way the badge wall is self-healing and can never drift from reality. Only the
 * unlock moment is persisted, because it cannot be recomputed.
 */
data class Badge(
    val id: BadgeId,
    val name: String,
    val description: String,
    val category: BadgeCategory,
    val icon: String,
    val target: Int,
    val progress: Int = 0,
    val unlockedOn: LocalDate? = null,
) {
    val unlocked: Boolean get() = unlockedOn != null
    val progressFraction: Float get() = (progress.toFloat() / target).coerceIn(0f, 1f)
}

/** Stable badge identifiers. Persisted, so these strings must never change. */
enum class BadgeId(val key: String) {
    STREAK_3("streak_3"),
    STREAK_7("streak_7"),
    STREAK_14("streak_14"),
    STREAK_30("streak_30"),
    MORNING_PERSON("morning_person"),
    PRODUCTIVITY_PRO("productivity_pro"),
    CENTURY_CLUB("century_club"),
    MINDFULNESS_MASTER("mindfulness_master"),
    HEALTH_HERO("health_hero"),
    INTERVAL_ACE("interval_ace"),
    NIGHT_OWL("night_owl"),
    PERFECT_DAY("perfect_day"),
    ;

    companion object {
        fun fromKey(key: String): BadgeId? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A day's completion tally. The denominator matters: "perfect day" means everything
 * that was actually scheduled got done, not simply that a lot got done.
 */
data class DayTally(
    val date: LocalDate,
    val scheduled: Int,
    val completed: Int,
) {
    val isPerfect: Boolean get() = scheduled > 0 && completed == scheduled
    val hasAnyActivity: Boolean get() = completed > 0
    val fraction: Float get() = if (scheduled == 0) 0f else completed.toFloat() / scheduled
}

data class StreakSummary(
    val current: Int = 0,
    val best: Int = 0,
    val perfectDays: Int = 0,
)

data class LevelInfo(
    val level: Int,
    val title: String,
    val xpIntoLevel: Int,
    val xpForLevel: Int,
) {
    val progressFraction: Float get() =
        if (xpForLevel == 0) 0f else (xpIntoLevel.toFloat() / xpForLevel).coerceIn(0f, 1f)
}

data class GamificationState(
    val totalCompleted: Int = 0,
    val streaks: StreakSummary = StreakSummary(),
    val xp: Int = 0,
    val level: LevelInfo,
    val badges: List<Badge> = emptyList(),
    val categoryTotals: Map<ActivityCategory, Int> = emptyMap(),
) {
    val unlockedBadges: List<Badge> get() = badges.filter { it.unlocked }
}
