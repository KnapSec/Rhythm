package com.knapsec.rhythm.data.seed

import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Routine
import com.knapsec.rhythm.core.model.RoutineCategory
import com.knapsec.rhythm.core.model.Schedule
import java.time.Duration
import java.time.LocalTime

/**
 * A ready-made routine the user can add in one tap.
 *
 * Templates carry no id — they become real [Routine]s only when added, so the library
 * can grow between releases without migrating anyone's data.
 */
data class RoutineTemplate(
    val title: String,
    val description: String,
    val schedule: Schedule,
    val category: RoutineCategory,
    val priority: Priority = Priority.NORMAL,
    val repeatDays: Set<java.time.DayOfWeek> = Routine.ALL_DAYS,
    val quietPolicy: QuietPolicy = QuietPolicy.DEFER,
) {
    fun toRoutine(createdAtEpochMillis: Long): Routine = Routine(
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

object RoutineTemplates {

    /** Every template, for the Templates screen. Grouped by category in the UI. */
    val ALL: List<RoutineTemplate> = listOf(
        RoutineTemplate(
            title = "Hydrate & morning light",
            description = "A glass of water and ten minutes of daylight",
            schedule = Schedule.Anchor(AnchorPoint.WAKE, Duration.ofMinutes(10)),
            category = RoutineCategory.HEALTH,
            priority = Priority.NORMAL,
        ),
        RoutineTemplate(
            title = "Morning medication",
            description = "Take with breakfast",
            schedule = Schedule.Fixed(LocalTime.of(8, 0)),
            category = RoutineCategory.HEALTH,
            priority = Priority.URGENT,
            // Medication should still reach you at night. This is exactly the case
            // IGNORE_QUIET_HOURS exists for.
            quietPolicy = QuietPolicy.IGNORE_QUIET_HOURS,
        ),
        RoutineTemplate(
            title = "Deep work",
            description = "One uninterrupted block. No inbox, no chat.",
            schedule = Schedule.Range(LocalTime.of(9, 30), LocalTime.of(12, 0)),
            category = RoutineCategory.FOCUS,
            repeatDays = Routine.WEEKDAYS,
        ),
        RoutineTemplate(
            title = "Hydration nudge",
            description = "A few sips of water",
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(90),
                start = LocalTime.of(9, 0),
                end = LocalTime.of(18, 0),
            ),
            category = RoutineCategory.NUTRITION,
            priority = Priority.GENTLE,
        ),
        RoutineTemplate(
            title = "Posture & eye reset",
            description = "Stand up, roll your shoulders, look 20 feet away for 20 seconds",
            schedule = Schedule.Interval(
                every = Duration.ofMinutes(50),
                start = LocalTime.of(9, 30),
                end = LocalTime.of(18, 30),
            ),
            category = RoutineCategory.MOVEMENT,
            priority = Priority.GENTLE,
            repeatDays = Routine.WEEKDAYS,
        ),
        RoutineTemplate(
            title = "Move for ten minutes",
            description = "A walk counts. So do stairs.",
            schedule = Schedule.Fixed(LocalTime.of(17, 30)),
            category = RoutineCategory.MOVEMENT,
        ),
        RoutineTemplate(
            title = "Breathe",
            description = "Two minutes. In for four, out for six.",
            schedule = Schedule.Fixed(LocalTime.of(13, 0)),
            category = RoutineCategory.MINDFULNESS,
            priority = Priority.GENTLE,
        ),
        RoutineTemplate(
            title = "Lunch, away from the screen",
            description = "Eat somewhere that isn't your desk",
            schedule = Schedule.Range(LocalTime.of(13, 0), LocalTime.of(13, 45)),
            category = RoutineCategory.NUTRITION,
            repeatDays = Routine.WEEKDAYS,
        ),
        RoutineTemplate(
            title = "Plan tomorrow",
            description = "Three things, no more",
            schedule = Schedule.Fixed(LocalTime.of(17, 45)),
            category = RoutineCategory.FOCUS,
            repeatDays = Routine.WEEKDAYS,
        ),
        RoutineTemplate(
            title = "Screens down",
            description = "Put the phone on the charger, out of reach",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-60)),
            category = RoutineCategory.SLEEP,
        ),
        RoutineTemplate(
            title = "Wind down",
            description = "Dim the lights, something on paper",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-30)),
            category = RoutineCategory.SLEEP,
            priority = Priority.GENTLE,
        ),
        RoutineTemplate(
            title = "Evening reflection",
            description = "What went well today?",
            schedule = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-15)),
            category = RoutineCategory.MINDFULNESS,
            priority = Priority.GENTLE,
        ),
    )

    /**
     * What a brand-new install starts with.
     *
     * Deliberately small. A first run that fills the day with a dozen reminders teaches
     * the user to dismiss notifications, which is the one habit this app must not build.
     */
    val STARTER: List<RoutineTemplate> = listOf(
        ALL[0], // hydrate & morning light
        ALL[3], // hydration nudge
        ALL[9], // screens down
    )
}
