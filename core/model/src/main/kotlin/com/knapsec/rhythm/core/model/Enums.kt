package com.knapsec.rhythm.core.model

/** How a routine's times are derived. */
enum class ScheduleType { FIXED, ANCHOR, INTERVAL, RANGE }

/** The two movable points a routine can hang off. */
enum class AnchorPoint { WAKE, SLEEP }

enum class RoutineCategory { HEALTH, FOCUS, MINDFULNESS, MOVEMENT, NUTRITION, SLEEP, GENERAL }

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
