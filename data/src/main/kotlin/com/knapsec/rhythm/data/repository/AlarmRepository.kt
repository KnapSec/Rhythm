package com.knapsec.rhythm.data.repository

import com.knapsec.rhythm.core.model.AlarmMethod
import com.knapsec.rhythm.data.db.AlarmDao
import com.knapsec.rhythm.data.db.ReliabilityDao
import com.knapsec.rhythm.data.db.ReliabilityLogEntity
import com.knapsec.rhythm.data.db.ScheduledAlarmEntity
import java.time.Instant

/** An alarm currently registered with the OS. */
data class ArmedAlarm(
    val slot: Int,
    val occurrenceKey: String,
    val activityId: Long,
    val triggerAt: Instant,
    val method: AlarmMethod,
)

/** Slot ranges for PendingIntent request codes. Bounded and non-overlapping by design. */
object AlarmSlots {
    val CHAIN = 1_000..1_063
    val SNOOZE = 2_000..2_255
    const val WATCHDOG_BACKSTOP = 9_001
    const val QUIET_HOURS_RESUME = 9_002
}

class AlarmRepository(private val dao: AlarmDao) {

    suspend fun armed(): List<ArmedAlarm> = dao.all().map { it.toArmed() }

    suspend fun byOccurrence(key: String): ArmedAlarm? = dao.byOccurrence(key)?.toArmed()

    /**
     * Lowest free slot in [range], or null when the range is exhausted.
     *
     * Slots are a small pool rather than a hash of the occurrence key on purpose:
     * `String.hashCode()` collides often enough at these volumes to cancel the wrong
     * alarm, and a millisecond timestamp truncated to Int wraps every 24.8 days.
     * A recorded slot also lets a cold start reconstruct and cancel exactly the right
     * PendingIntents, leaving no orphans firing for deleted routines.
     */
    suspend fun acquireSlot(range: IntRange): Int? {
        val used = dao.usedSlots(range.first, range.last).toHashSet()
        return range.firstOrNull { it !in used }
    }

    suspend fun record(alarm: ArmedAlarm, armedAt: Instant) = dao.upsert(
        ScheduledAlarmEntity(
            slot = alarm.slot,
            occurrenceKey = alarm.occurrenceKey,
            activityId = alarm.activityId,
            triggerAtEpochMillis = alarm.triggerAt.toEpochMilli(),
            method = alarm.method.name,
            armedAtEpochMillis = armedAt.toEpochMilli(),
        ),
    )

    suspend fun release(slot: Int) = dao.deleteSlot(slot)

    suspend fun clear() = dao.clear()

    private fun ScheduledAlarmEntity.toArmed() = ArmedAlarm(
        slot = slot,
        occurrenceKey = occurrenceKey,
        activityId = activityId,
        triggerAt = Instant.ofEpochMilli(triggerAtEpochMillis),
        method = enumValueOf<AlarmMethod>(method),
    )
}

/** Events worth recording in the delivery audit trail. */
enum class ReliabilityEvent { ARMED, FIRED, LATE, MISSED, REPAIRED, PERMISSION_LOST, BOOT, FORCE_STOP_DETECTED }

/**
 * The delivery audit trail.
 *
 * Rhythm has no crash reporting or analytics by design, so without this a "it didn't
 * fire" report is unfalsifiable. With it, drift can be measured on real hardware — which
 * is the only way to know whether Doze is actually biting on a given phone.
 */
class ReliabilityRepository(private val dao: ReliabilityDao) {

    suspend fun record(
        event: ReliabilityEvent,
        now: Instant,
        occurrenceKey: String? = null,
        method: AlarmMethod? = null,
        scheduledFor: Instant? = null,
        firedAt: Instant? = null,
        detail: String? = null,
    ) {
        dao.record(
            ReliabilityLogEntity(
                occurrenceKey = occurrenceKey,
                event = event.name,
                method = method?.name,
                scheduledForEpochMillis = scheduledFor?.toEpochMilli(),
                firedAtEpochMillis = firedAt?.toEpochMilli(),
                driftMillis = if (scheduledFor != null && firedAt != null) {
                    firedAt.toEpochMilli() - scheduledFor.toEpochMilli()
                } else {
                    null
                },
                detail = detail,
                recordedAtEpochMillis = now.toEpochMilli(),
            ),
        )
    }

    suspend fun recent(limit: Int = 500) = dao.recent(limit)

    suspend fun lastDelivery(): Instant? = dao.lastDeliveryMillis()?.let(Instant::ofEpochMilli)

    suspend fun lastEventAt(event: ReliabilityEvent): Instant? =
        dao.lastEventMillis(event.name)?.let(Instant::ofEpochMilli)

    /** 14 days is enough to diagnose a pattern without the log becoming the biggest table. */
    suspend fun prune(now: Instant, retentionDays: Long = 14) =
        dao.prune(now.minusSeconds(retentionDays * 24 * 3600).toEpochMilli())
}
