package com.knapsec.rhythm.core.model

import java.time.DayOfWeek

/**
 * A thing the user wants to do, and the rule for when to be reminded of it.
 *
 * This is a pure value type — no persistence annotations, no Android. The data layer
 * maps to and from it, which keeps the scheduling engine testable in isolation.
 */
data class Routine(
    val id: Long,
    val title: String,
    val description: String? = null,
    val schedule: Schedule,
    val category: RoutineCategory = RoutineCategory.GENERAL,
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

    /** True if this routine should produce occurrences on the given weekday. */
    fun runsOn(day: DayOfWeek): Boolean = enabled && day in repeatDays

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
