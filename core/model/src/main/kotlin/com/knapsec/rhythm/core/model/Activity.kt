package com.knapsec.rhythm.core.model

import java.time.DayOfWeek

/**
 * A thing the user wants to do, and the rule for when to be reminded of it.
 *
 * This is a pure value type — no persistence annotations, no Android. The data layer
 * maps to and from it, which keeps the scheduling engine testable in isolation.
 *
 * ### Name collision with `android.app.Activity`
 * This type shares its simple name with the Android framework's `android.app.Activity`.
 * Nothing imports both today, but in any file that needs both, alias this one —
 * `import com.knapsec.rhythm.core.model.Activity as RhythmActivity` — rather than
 * reaching for a wildcard import, which would hide which `Activity` won at the call site.
 */
data class Activity(
    val id: Long,
    val title: String,
    val description: String? = null,

    /**
     * A user-chosen emoji shown instead of the category icon.
     *
     * Optional on purpose: a routine is perfectly usable without one, and the category
     * icon is a sensible fallback. But letting people pick their own mark is what turns
     * a list of nine similar rows into *their* list — and it lets each person set the
     * app's tone rather than having one imposed.
     */
    val emoji: String? = null,

    val kind: ActivityKind = ActivityKind.ROUTINE,

    /**
     * Null means undated — a task sitting in the backlog with no time yet.
     *
     * An undated item generates no occurrences and fires no notification. It exists so
     * that "I must do this at some point" has somewhere to live other than the user's
     * head, and becomes real the moment they give it a time.
     */
    val schedule: Schedule?,
    val category: ActivityCategory = ActivityCategory.GENERAL,
    val priority: Priority = Priority.NORMAL,
    val repeatDays: Set<DayOfWeek> = ALL_DAYS,
    val enabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val quietPolicy: QuietPolicy = QuietPolicy.DEFER,
    val createdAtEpochMillis: Long = 0L,
) {
    init {
        require(title.isNotBlank()) { "Routine title must not be blank" }
    }

    /**
     * True if this item should produce occurrences on the given weekday.
     *
     * A one-off is pinned to its own date rather than to weekdays, so the repeat-days
     * test does not apply to it — the generator resolves it by date instead.
     */
    fun runsOn(day: DayOfWeek): Boolean = when {
        !enabled -> false
        schedule is Schedule.Once -> true
        else -> day in repeatDays
    }

    val isUndated: Boolean get() = schedule == null

    companion object {
        val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.entries.toSet()
        val WEEKDAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )
    }
}
