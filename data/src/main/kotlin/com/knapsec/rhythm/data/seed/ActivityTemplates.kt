package com.knapsec.rhythm.data.seed

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Schedule
import java.time.Duration
import java.time.LocalTime

/**
 * A ready-made routine the user can add in one tap.
 *
 * Templates carry no id — they become real [Activity]s only when added, so the library
 * can grow between releases without migrating anyone's data.
 */
data class ActivityTemplate(
    val title: String,
    val description: String,
    val schedule: Schedule,
    val category: ActivityCategory,
    val priority: Priority = Priority.NORMAL,
    val repeatDays: Set<java.time.DayOfWeek> = Activity.ALL_DAYS,
    val quietPolicy: QuietPolicy = QuietPolicy.DEFER,
) {
    fun toActivity(createdAtEpochMillis: Long): Activity = Activity(
        id = 0,
        title = title,
        description = description,
        schedule = schedule,
        category = category,
        priority = priority,
        repeatDays = repeatDays,
        quietPolicy = quietPolicy,
        createdAtEpochMillis = createdAtEpochMillis,
    )
}

object ActivityTemplates {

    /** Every template, for the Templates screen. Grouped by category in the UI. */
    val ALL: List<ActivityTemplate> = listOf(
        ActivityTemplate(
            title = "Hydrate & morning light",
            description = "A glass of water and ten minutes of daylight",
            schedule = Schedule.Anchor(AnchorPoint.WAKE, Duration.ofMinutes(10)),
            category = ActivityCategory.HEALTH,
            priority = Priority.NORMAL,
        ),
        ActivityTemplate(
            title = "Morning medication",
            description = "Take with breakfast",
            schedule = Schedule.Fixed(LocalTime.of(8, 0)),
            category = ActivityCategory.HEALTH,
            priority = Priority.URGENT,
            // Medication should still reach you at night. This is exactly the case
            // IGNORE_QUIET_HOURS exists for.
            quietPolicy = QuietPolicy.IGNORE_QUIET_HOURS,
        ),
        ActivityTemplate(
            title = "Deep work",
            description = "One uninterrupted block. No inbox, no chat.",
            schedule = Schedule.Range(LocalTime.of(9, 30), LocalTime.of(12, 0)),
            category = ActivityCategory.FOCUS,
            repeatDays = Activity.WEEKDAYS,
        ),
        ActivityTemplate(
            title = "Hydration nudge",
            description = "A few sips of water",
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(90),
                start = LocalTime.of(9, 0),
                end = LocalTime.of(18, 0),
            ),
            category = ActivityCategory.NUTRITION,
            priority = Priority.GENTLE,
        ),
        ActivityTemplate(
            title = "Posture & eye reset",
            description = "Stand up, roll your shoulders, look 20 feet away for 20 seconds",
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(50),
                start = LocalTime.of(9, 30),
                end = LocalTime.of(18, 30),
            ),
            category = ActivityCategory.MOVEMENT,
            priority = Priority.GENTLE,
            repeatDays = Activity.WEEKDAYS,
        ),
        ActivityTemplate(
            title = "Move for ten minutes",
            description = "A walk counts. So do stairs.",
            schedule = Schedule.Fixed(LocalTime.of(17, 30)),
            category = ActivityCategory.MOVEMENT,
        ),
        ActivityTemplate(
            title = "Breathe",
            description = "Two minutes. In for four, out for six.",
            schedule = Schedule.Fixed(LocalTime.of(13, 0)),
            category = ActivityCategory.MINDFULNESS,
            priority = Priority.GENTLE,
        ),
        ActivityTemplate(
            title = "Lunch, away from the screen",
            description = "Eat somewhere that isn't your desk",
            schedule = Schedule.Range(LocalTime.of(13, 0), LocalTime.of(13, 45)),
            category = ActivityCategory.NUTRITION,
            repeatDays = Activity.WEEKDAYS,
        ),
        ActivityTemplate(
            title = "Plan tomorrow",
            description = "Three things, no more",
            schedule = Schedule.Fixed(LocalTime.of(17, 45)),
            category = ActivityCategory.FOCUS,
            repeatDays = Activity.WEEKDAYS,
        ),
        ActivityTemplate(
            title = "Screens down",
            description = "Put the phone on the charger, out of reach",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-60)),
            category = ActivityCategory.SLEEP,
        ),
        ActivityTemplate(
            title = "Wind down",
            description = "Dim the lights, something on paper",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-30)),
            category = ActivityCategory.SLEEP,
            priority = Priority.GENTLE,
        ),
        ActivityTemplate(
            title = "Evening reflection",
            description = "What went well today?",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-15)),
            category = ActivityCategory.MINDFULNESS,
            priority = Priority.GENTLE,
        ),
    )

    /**
     * What a brand-new install starts with.
     *
     * Deliberately small. A first run that fills the day with a dozen reminders teaches
     * the user to dismiss notifications, which is the one habit this app must not build.
     */
    val STARTER: List<ActivityTemplate> = listOf(
        ALL[0], // hydrate & morning light
        ALL[3], // hydration nudge
        ALL[9], // screens down
    )
}
