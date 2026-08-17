package com.knapsec.rhythm.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Storage types are deliberately primitive — Long, Int, String — with explicit mappers
 * to and from the domain model rather than Room `@TypeConverter`s.
 *
 * The reason is migrations. A converter hides the on-disk representation behind an
 * implicit conversion, so a change to a domain type can silently change the schema.
 * Here the column types are visible in the entity, and the mapping is a function a
 * reviewer can read.
 *
 * Conventions used throughout:
 *  - Instants  → `Long`   epoch millis (UTC, unambiguous)
 *  - LocalTime → `Int`    minutes since midnight (compact and sortable)
 *  - LocalDate → `String` ISO-8601 "2026-08-17" (sorts lexicographically, readable)
 *  - Durations → `Int`    minutes, may be negative for anchor offsets
 *  - Enums     → `String` the enum's `name`, never its ordinal, so reordering the
 *                         enum in source cannot corrupt existing rows
 *  - Weekdays  → `Int`    7-bit mask, bit 0 = Monday … bit 6 = Sunday
 */

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String?,

    /** User-chosen emoji, or null to fall back to the category icon. */
    val emoji: String? = null,

    /** [com.knapsec.rhythm.core.model.ActivityKind] name — ROUTINE, TASK or REMINDER. */
    val kind: String = "ROUTINE",

    /**
     * Discriminator for the type-specific columns below, or **null for an undated item**
     * — a task in the backlog that has no time yet and therefore fires nothing.
     */
    val scheduleType: String? = null,

    // FIXED
    val fixedTimeMinutes: Int? = null,

    // ONCE — a single moment, stored as an ISO local date-time
    val onceLocalDateTime: String? = null,

    // ANCHOR
    val anchorPoint: String? = null,
    val anchorOffsetMinutes: Int? = null,

    // INTERVAL
    val intervalEveryMinutes: Int? = null,
    val intervalStartMinutes: Int? = null,
    val intervalEndMinutes: Int? = null,

    // RANGE
    val rangeStartMinutes: Int? = null,
    val rangeEndMinutes: Int? = null,

    val category: String,
    val priority: String,
    val repeatDaysMask: Int,
    val enabled: Boolean,
    val soundEnabled: Boolean,
    val vibrateEnabled: Boolean,
    val quietPolicy: String,
    val createdAtEpochMillis: Long,
)

/**
 * A materialised occurrence.
 *
 * These are not merely a cache. They are the completion history: streaks and badges are
 * derived from them, so a routine edited or deleted later must not rewrite what already
 * happened. Rows are kept, not pruned on routine deletion — hence no foreign key with
 * cascade.
 */
@Entity(
    tableName = "occurrences",
    indices = [
        Index("dueAtEpochMillis"),
        Index("localDate"),
        Index("status"),
        Index("activityId"),
    ],
)
data class OccurrenceEntity(
    /** Deterministic: "activityId|localDateTime". See core.model.OccurrenceKey. */
    @PrimaryKey val occurrenceKey: String,
    val activityId: Long,

    // Denormalised from the routine so a broadcast receiver can post a notification
    // without a second query while the device is waking from Doze.
    val title: String,
    val description: String?,
    val emoji: String? = null,
    val kind: String = "ROUTINE",
    val type: String,
    val category: String,
    val priority: String,

    val dueAtEpochMillis: Long,
    val localDateTime: String,
    /** Derived from localDateTime, stored separately so per-day tallies can be indexed. */
    val localDate: String,
    val endsAtEpochMillis: Long?,

    val status: String,
    val intervalIndex: Int?,
    val intervalTotal: Int?,
    val quietPolicyApplied: String?,
    val deliveredLate: Boolean = false,

    val completedAtEpochMillis: Long? = null,
    val snoozedUntilEpochMillis: Long? = null,
    val snoozeCount: Int = 0,

    /**
     * When Rhythm first became aware of this occurrence.
     *
     * This distinguishes a reminder we scheduled and failed to deliver from one that was
     * simply backfilled as history. Installing the app at 3pm materialises the whole of
     * today, including this morning — but those were never scheduled, so calling them
     * "missed" would tell a brand-new user they have already failed. If firstSeen is at
     * or after dueAt, the occurrence is history, not a failure.
     */
    val firstSeenEpochMillis: Long = 0,
)

/**
 * When a badge was earned.
 *
 * Only the unlock date is stored. Progress is always recomputed from history, so the
 * badge wall is self-healing — but an earned badge must never be revoked by a later
 * broken streak, and that fact cannot be recomputed, so it lives here.
 */
@Entity(tableName = "badge_unlocks")
data class BadgeUnlockEntity(
    @PrimaryKey val badgeId: String,
    val unlockedOn: String,
)

/**
 * An alarm currently armed with the OS.
 *
 * Recording the slot alongside the occurrence key is what lets a cold start rebuild and
 * cancel exactly the right PendingIntents. Without it, orphaned alarms would keep firing
 * for deleted routines with no way to identify them.
 */
@Entity(tableName = "scheduled_alarms", indices = [Index("occurrenceKey", unique = true)])
data class ScheduledAlarmEntity(
    /** Request code used for the PendingIntent. Allocated from a bounded pool. */
    @PrimaryKey val slot: Int,
    val occurrenceKey: String,
    val activityId: Long,
    val triggerAtEpochMillis: Long,
    /** [com.knapsec.rhythm.core.model.AlarmMethod] name — which API actually armed it. */
    val method: String,
    val armedAtEpochMillis: Long,
)

/**
 * Delivery audit trail.
 *
 * Rhythm ships with no crash reporting or analytics by design, so this is the only way a
 * "it didn't fire" report from a stranger can be diagnosed. Retained for 14 days and
 * exportable as text.
 */
@Entity(tableName = "reliability_log", indices = [Index("recordedAtEpochMillis")])
data class ReliabilityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val occurrenceKey: String?,
    val event: String,
    val method: String?,
    val scheduledForEpochMillis: Long?,
    val firedAtEpochMillis: Long?,
    /** Actual minus scheduled, in millis. The number that proves whether Doze is biting. */
    val driftMillis: Long?,
    val detail: String?,
    val recordedAtEpochMillis: Long,
)
