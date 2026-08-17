package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.LevelInfo

/**
 * The XP-to-level curve.
 *
 * Level 1 begins at 0 XP and costs 100 XP to leave. Every level after that costs
 * `100 + (level * 35)`, so the cost rises linearly and the curve never plateaus — but
 * it also never stalls, because each level is still finite. The linear growth is what
 * keeps [levelFor] terminating quickly even for absurd XP totals.
 */
object LevelCurve {

    private const val BASE_COST = 100
    private const val COST_PER_LEVEL = 35

    /** The XP needed to advance out of [level]. */
    private fun costOfLevel(level: Int): Int =
        if (level <= 1) BASE_COST else BASE_COST + (level * COST_PER_LEVEL)

    /**
     * Total function: any Int is valid input. Negative or zero XP clamps to a fresh
     * level 1 rather than throwing, because a corrupt or migrated XP value must never be
     * able to crash the badge screen.
     */
    fun levelFor(xp: Int): LevelInfo {
        var level = 1
        var cost = costOfLevel(1)
        var remaining = if (xp > 0) xp else 0

        while (remaining >= cost) {
            remaining -= cost
            level++
            cost = costOfLevel(level)
        }

        return LevelInfo(
            level = level,
            title = titleFor(level),
            xpIntoLevel = remaining,
            xpForLevel = cost,
        )
    }

    fun titleFor(level: Int): String = when {
        level <= 1 -> "Novice Rhythm"
        level == 2 -> "Steady Pacer"
        level == 3 -> "Habit Architect"
        level == 4 -> "Flow State Adept"
        level == 5 -> "Master of Cadence"
        level == 6 -> "Circadian Champion"
        level == 7 -> "Titan of Discipline"
        else -> "Transcendent Achiever"
    }
}
