package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Badge
import com.knapsec.rhythm.core.model.BadgeCategory
import com.knapsec.rhythm.core.model.BadgeId

/**
 * The twelve badge definitions.
 *
 * These are pure templates: name, description, category, icon and target only. Progress
 * and unlock state are never stored here — [GamificationEngine] derives them from the
 * completion history on every evaluation, so the wall cannot drift from reality.
 */
object BadgeCatalog {

    val all: List<Badge> = listOf(
        Badge(
            id = BadgeId.STREAK_3,
            name = "3-Day Kickstart",
            description = "Maintain a daily routine completion streak for 3 consecutive days.",
            category = BadgeCategory.STREAK,
            icon = "⚡",
            target = 3,
        ),
        Badge(
            id = BadgeId.STREAK_7,
            name = "7-Day Streak",
            description = "Achieve a full week of continuous routine consistency.",
            category = BadgeCategory.STREAK,
            icon = "🔥",
            target = 7,
        ),
        Badge(
            id = BadgeId.STREAK_14,
            name = "Fortnight Flow",
            description = "Crush your habits for 14 continuous days without breaking cadence.",
            category = BadgeCategory.STREAK,
            icon = "🚀",
            target = 14,
        ),
        Badge(
            id = BadgeId.STREAK_30,
            name = "30-Day Legend",
            description = "Complete 30 consecutive days of mindful execution.",
            category = BadgeCategory.STREAK,
            icon = "👑",
            target = 30,
        ),
        Badge(
            id = BadgeId.MORNING_PERSON,
            name = "Morning Person",
            description = "Complete 5 morning routines before 9:00 AM.",
            category = BadgeCategory.HABITS,
            icon = "🌅",
            target = 5,
        ),
        Badge(
            id = BadgeId.PRODUCTIVITY_PRO,
            name = "Productivity Pro",
            description = "Complete 50 total routines across your daily timeline.",
            category = BadgeCategory.VOLUME,
            icon = "🎯",
            target = 50,
        ),
        Badge(
            id = BadgeId.CENTURY_CLUB,
            name = "Century Club",
            description = "Reach 100 total completed routine milestones.",
            category = BadgeCategory.VOLUME,
            icon = "🏆",
            target = 100,
        ),
        Badge(
            id = BadgeId.MINDFULNESS_MASTER,
            name = "Mindfulness Master",
            description = "Complete 10 mindfulness, breathing, or meditation routines.",
            category = BadgeCategory.MASTERY,
            icon = "🧘",
            target = 10,
        ),
        Badge(
            id = BadgeId.HEALTH_HERO,
            name = "Health & Movement",
            description = "Complete 20 health, workout, or active movement routines.",
            category = BadgeCategory.MASTERY,
            icon = "🏃",
            target = 20,
        ),
        Badge(
            id = BadgeId.INTERVAL_ACE,
            name = "Hydration & Nudge Ace",
            description = "Check off 15 interval nudges (water, posture, stretch breaks).",
            category = BadgeCategory.HABITS,
            icon = "💧",
            target = 15,
        ),
        Badge(
            id = BadgeId.NIGHT_OWL,
            name = "Evening Wind-Down",
            description = "Complete 5 evening routines or sleep preparation anchors.",
            category = BadgeCategory.HABITS,
            icon = "🌙",
            target = 5,
        ),
        Badge(
            id = BadgeId.PERFECT_DAY,
            name = "Flawless Execution",
            description = "Achieve 100% completion on all scheduled routines in a single day.",
            category = BadgeCategory.MASTERY,
            icon = "⭐",
            target = 1,
        ),
    )

    private val byId: Map<BadgeId, Badge> = all.associateBy { it.id }

    init {
        // A missing definition would silently drop a badge from the wall, so fail loudly
        // and immediately if the catalogue ever falls behind the enum.
        require(byId.size == BadgeId.entries.size) {
            "BadgeCatalog is missing definitions for: " +
                BadgeId.entries.filterNot(byId::containsKey).joinToString()
        }
    }

    operator fun get(id: BadgeId): Badge = byId.getValue(id)
}
