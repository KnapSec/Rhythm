package com.knapsec.rhythm.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {

    @Query("SELECT * FROM activities ORDER BY createdAtEpochMillis ASC")
    fun observeAll(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE enabled = 1")
    suspend fun enabled(): List<ActivityEntity>

    @Query("SELECT * FROM activities")
    suspend fun all(): List<ActivityEntity>

    @Query("SELECT * FROM activities WHERE id = :id")
    suspend fun byId(id: Long): ActivityEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(routine: ActivityEntity): Long

    @Upsert
    suspend fun upsertAll(routines: List<ActivityEntity>)

    @Upsert
    suspend fun upsert(routine: ActivityEntity)

    @Delete
    suspend fun delete(routine: ActivityEntity)

    @Query("DELETE FROM activities WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM activities")
    suspend fun count(): Int
}

/** One day's scheduled-versus-completed counts, computed by the database. */
data class DayTallyRow(
    val localDate: String,
    val scheduled: Int,
    val completed: Int,
)

@Dao
interface OccurrenceDao {

    @Upsert
    suspend fun upsertAll(occurrences: List<OccurrenceEntity>)

    @Query("SELECT * FROM occurrences WHERE occurrenceKey = :key")
    suspend fun byKey(key: String): OccurrenceEntity?

    @Query(
        """
        SELECT * FROM occurrences
        WHERE localDate = :date
        ORDER BY dueAtEpochMillis ASC
        """,
    )
    fun observeDay(date: String): Flow<List<OccurrenceEntity>>

    /**
     * Occurrences we scheduled and failed to deliver. The late-delivery sweep uses this;
     * it is what rescues the user when the alarm chain was broken by a reboot or a kill.
     *
     * The `firstSeen < dueAt` clause is what keeps it honest. Installing the app at 3pm
     * backfills the whole of today, and those morning occurrences are history rather than
     * failures — they must never be notified late, and must never be branded "missed".
     * They stay PENDING so the user can still tick off something they genuinely did.
     */
    @Query(
        """
        SELECT * FROM occurrences
        WHERE status = 'PENDING'
          AND dueAtEpochMillis < :nowMillis
          AND firstSeenEpochMillis < dueAtEpochMillis
        ORDER BY dueAtEpochMillis ASC
        """,
    )
    suspend fun pendingBefore(nowMillis: Long): List<OccurrenceEntity>

    @Query(
        """
        SELECT * FROM occurrences
        WHERE status = 'PENDING' AND dueAtEpochMillis >= :nowMillis
        ORDER BY dueAtEpochMillis ASC
        """,
    )
    suspend fun pendingAfter(nowMillis: Long): List<OccurrenceEntity>

    /**
     * Still-pending occurrences quiet hours deferred to [date].
     *
     * This is what lets the notification layer post ONE catch-up notification per
     * morning instead of one per deferred reminder — the exact failure mode quiet hours
     * exist to prevent. Filtering on PENDING means an occurrence the user already acted
     * on (or a duplicate alarm firing a moment later) never appears twice.
     */
    @Query(
        """
        SELECT * FROM occurrences
        WHERE status = 'PENDING' AND quietPolicyApplied = 'DEFER' AND localDate = :date
        ORDER BY dueAtEpochMillis ASC, activityId ASC
        """,
    )
    suspend fun pendingDeferredOnDate(date: String): List<OccurrenceEntity>

    @Query(
        """
        UPDATE occurrences
        SET status = 'DONE', completedAtEpochMillis = :atMillis
        WHERE occurrenceKey = :key
        """,
    )
    suspend fun markDone(key: String, atMillis: Long)

    @Query(
        """
        UPDATE occurrences
        SET status = 'PENDING', completedAtEpochMillis = NULL
        WHERE occurrenceKey = :key
        """,
    )
    suspend fun markNotDone(key: String)

    @Query(
        """
        UPDATE occurrences
        SET status = 'SNOOZED',
            snoozedUntilEpochMillis = :untilMillis,
            snoozeCount = snoozeCount + 1
        WHERE occurrenceKey = :key
        """,
    )
    suspend fun markSnoozed(key: String, untilMillis: Long)

    @Query("UPDATE occurrences SET status = :status WHERE occurrenceKey = :key")
    suspend fun setStatus(key: String, status: String)

    @Query("UPDATE occurrences SET deliveredLate = 1 WHERE occurrenceKey = :key")
    suspend fun markDeliveredLate(key: String)

    /**
     * Removes future occurrences that no longer correspond to any current routine rule —
     * the routine was edited, disabled or deleted.
     *
     * Strictly future-only. Rewriting the past would corrupt streaks, and a completed
     * occurrence is a fact about what the user did, not a projection.
     */
    @Query(
        """
        DELETE FROM occurrences
        WHERE dueAtEpochMillis > :nowMillis
          AND status = 'PENDING'
          AND occurrenceKey NOT IN (:keepKeys)
        """,
    )
    suspend fun deleteFutureOrphans(nowMillis: Long, keepKeys: List<String>)

    @Query("DELETE FROM occurrences WHERE activityId = :activityId AND dueAtEpochMillis > :nowMillis AND status = 'PENDING'")
    suspend fun deleteFutureForActivity(activityId: Long, nowMillis: Long)

    /**
     * Per-day tallies for streaks and badges.
     *
     * Two exclusions, both deliberate:
     *
     *  - **Only ROUTINE counts.** A streak is meant to measure a habit. Letting a one-off
     *    errand or a "leave in ten minutes" nudge feed it would make the number
     *    flattering and meaningless — you could hold a 30-day streak having built no
     *    habit whatsoever.
     *  - **SKIPPED_QUIET is excluded from the denominator.** A reminder the app itself
     *    withheld overnight must never count against a perfect day.
     */
    @Query(
        """
        SELECT localDate AS localDate,
               COUNT(*) AS scheduled,
               SUM(CASE WHEN status = 'DONE' THEN 1 ELSE 0 END) AS completed
        FROM occurrences
        WHERE status != 'SKIPPED_QUIET' AND kind = 'ROUTINE'
        GROUP BY localDate
        ORDER BY localDate ASC
        """,
    )
    suspend fun dayTallies(): List<DayTallyRow>

    /** Badge progress is habit progress, so it counts routines for the same reason. */
    @Query("SELECT * FROM occurrences WHERE status = 'DONE' AND kind = 'ROUTINE'")
    suspend fun completed(): List<OccurrenceEntity>

    @Query("SELECT COUNT(*) FROM occurrences")
    suspend fun count(): Int
}

@Dao
interface BadgeDao {

    @Query("SELECT * FROM badge_unlocks")
    suspend fun all(): List<BadgeUnlockEntity>

    @Query("SELECT * FROM badge_unlocks")
    fun observeAll(): Flow<List<BadgeUnlockEntity>>

    /** IGNORE, not REPLACE: the first unlock date is the true one and must never move. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun recordUnlocks(unlocks: List<BadgeUnlockEntity>)
}

@Dao
interface AlarmDao {

    @Query("SELECT * FROM scheduled_alarms ORDER BY triggerAtEpochMillis ASC")
    suspend fun all(): List<ScheduledAlarmEntity>

    @Query("SELECT slot FROM scheduled_alarms WHERE slot BETWEEN :lo AND :hi")
    suspend fun usedSlots(lo: Int, hi: Int): List<Int>

    @Query("SELECT * FROM scheduled_alarms WHERE occurrenceKey = :key")
    suspend fun byOccurrence(key: String): ScheduledAlarmEntity?

    @Upsert
    suspend fun upsert(alarm: ScheduledAlarmEntity)

    @Query("DELETE FROM scheduled_alarms WHERE slot = :slot")
    suspend fun deleteSlot(slot: Int)

    @Query("DELETE FROM scheduled_alarms")
    suspend fun clear()
}

@Dao
interface ReliabilityDao {

    @Insert
    suspend fun record(entry: ReliabilityLogEntity)

    @Query("SELECT * FROM reliability_log ORDER BY recordedAtEpochMillis DESC LIMIT :limit")
    suspend fun recent(limit: Int = 500): List<ReliabilityLogEntity>

    @Query("DELETE FROM reliability_log WHERE recordedAtEpochMillis < :cutoffMillis")
    suspend fun prune(cutoffMillis: Long)

    @Query("SELECT MAX(firedAtEpochMillis) FROM reliability_log WHERE event = 'FIRED'")
    suspend fun lastDeliveryMillis(): Long?

    /**
     * When [event] was last recorded, by the moment it describes (`scheduledForEpochMillis`),
     * not when the row was written. Lets a caller dedupe against something that happened
     * once (like a force-stop) rather than re-recording it every time it re-checks.
     */
    @Query("SELECT MAX(scheduledForEpochMillis) FROM reliability_log WHERE event = :event")
    suspend fun lastEventMillis(event: String): Long?
}
