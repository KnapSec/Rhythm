package com.knapsec.rhythm.core.model

/**
 * What kind of thing this is.
 *
 * All three share the schedule engine, the alarm pipeline and the notification stack —
 * the kind changes only three behaviours, and each one exists for a reason:
 *
 *  - **Streaks count routines only.** A streak is meant to measure a habit. Letting a
 *    one-off errand or a "leave in ten minutes" nudge feed it would make the number
 *    flattering and meaningless.
 *  - **Completed tasks disappear.** A finished errand is done; leaving it ticked on
 *    Today is clutter. A completed routine stays, because seeing the day you had is
 *    the point.
 *  - **Reminders have nothing to tick.** "Leave now" is not an achievement, and
 *    offering a checkbox invites guilt for not pressing it.
 */
enum class ActivityKind {
    /** A recurring habit. Repeats, builds streaks, stays visible once done. */
    ROUTINE,

    /** A one-off thing to do. May be undated. Drops off the list once completed. */
    TASK,

    /** A nudge at a time. Fires, then goes. No completion, never affects streaks. */
    REMINDER,
    ;

    val countsTowardStreaks: Boolean get() = this == ROUTINE
    val isCompletable: Boolean get() = this != REMINDER
    val hidesWhenDone: Boolean get() = this == TASK
}

/** How an item's times are derived. */
enum class ScheduleType { FIXED, ANCHOR, INTERVAL, RANGE, ONCE }

/** The two movable points a routine can hang off. */
enum class AnchorPoint { WAKE, SLEEP }

enum class ActivityCategory { HEALTH, FOCUS, MINDFULNESS, MOVEMENT, NUTRITION, SLEEP, GENERAL }

/**
 * How loudly a reminder announces itself.
 *
 * URGENT and NORMAL both produce a heads-up pop-up; they differ in vibration default
 * and whether escalation beyond a heads-up is permitted. GENTLE never pops — it waits
 * quietly in the shade.
 */
enum class Priority { URGENT, NORMAL, GENTLE }

/** What a routine should do when its time falls inside quiet hours. */
enum class QuietPolicy {
    /** Skip it entirely, but record it as skipped so the history explains the silence. */
    SUPPRESS,

    /** Move it to just after quiet hours end, coalesced with other deferred reminders. */
    DEFER,

    /** Fire at the normal time, but silently. */
    SILENCE,

    /** Fire normally regardless — for genuinely critical routines such as medication. */
    IGNORE_QUIET_HOURS,
}

enum class OccurrenceStatus {
    PENDING,
    DONE,
    SNOOZED,

    /** Was due, never fired, and is now past the late-delivery grace period. */
    MISSED,

    /** Deliberately not fired because of quiet hours. Not a failure. */
    SKIPPED_QUIET,

    /** The user swiped the notification away without acting on it. */
    IGNORED,
}

/** Which alarm API actually armed an occurrence — recorded so misses can be attributed. */
enum class AlarmMethod {
    /** Never deferred by Doze. The default and preferred path. */
    ALARM_CLOCK,

    /** Subject to a documented ~9-minute floor in Doze. First fallback. */
    EXACT_IDLE,

    /** Inexact window. Last resort, when exact alarms are unavailable entirely. */
    WINDOW,
}
