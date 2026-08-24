package com.knapsec.rhythm.alarm

import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.schedule.Lookahead
import com.knapsec.rhythm.core.schedule.OccurrenceGenerator
import com.knapsec.rhythm.core.schedule.QuietHoursPolicy
import com.knapsec.rhythm.core.schedule.jitterCollisions
import com.knapsec.rhythm.data.repository.ActivityRepository
import com.knapsec.rhythm.data.repository.AlarmRepository
import com.knapsec.rhythm.data.repository.AlarmSlots
import com.knapsec.rhythm.data.repository.ArmedAlarm
import com.knapsec.rhythm.data.repository.OccurrenceRepository
import com.knapsec.rhythm.data.repository.ReliabilityEvent
import com.knapsec.rhythm.data.repository.ReliabilityRepository
import com.knapsec.rhythm.data.settings.SettingsRepository
import com.knapsec.rhythm.notification.Notifier
import com.knapsec.rhythm.reliability.ReliabilityChecker
import com.knapsec.rhythm.widget.WidgetUpdater
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Why a sync ran. Recorded so the reliability log can show which path is doing the work. */
enum class SyncReason { ALARM_FIRED, BOOT, TIME_CHANGED, PACKAGE_REPLACED, WATCHDOG, APP_FOREGROUND, DATA_EDIT, PERMISSION_CHANGED }

/**
 * The single function that makes reminders reliable.
 *
 * Every path that could possibly need the schedule repaired funnels into [sync]: the
 * alarm receiver after firing, the boot and time-change broadcasts, the fifteen-minute
 * watchdog, the app coming to the foreground, and any edit to routines or settings.
 * That redundancy is the design — no single one of them has to be trustworthy, because
 * five independent triggers all converge on the same idempotent repair.
 *
 * Idempotent is the operative word. Running it twice in a row must arm nothing extra and
 * deliver nothing twice, because in practice it *will* run twice: opening the app right
 * after an alarm fires does exactly that.
 */
class ScheduleSyncer(
    private val clock: Clock,
    private val activities: ActivityRepository,
    private val occurrences: OccurrenceRepository,
    private val settingsRepo: SettingsRepository,
    private val alarms: AlarmRepository,
    private val reliability: ReliabilityRepository,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
    private val generator: OccurrenceGenerator,
    private val quietHours: QuietHoursPolicy,
    private val forceStopChecker: ReliabilityChecker,
    private val widgetUpdater: WidgetUpdater,
) {

    private val mutex = Mutex()

    suspend fun sync(reason: SyncReason) = mutex.withLock {
        val now = clock.instant()
        val settings = settingsRepo.current()
        val active = activities.enabled()

        recordForceStopIfNew(now)

        // ── 1. Materialise the schedule ──────────────────────────────────────────
        // Two different concerns meet here, and conflating them is a bug:
        //
        //   * How far back to MATERIALISE — must cover the whole of today, or the Today
        //     screen shows a day that starts at whenever the app last synced. Opening
        //     the app at 5pm should still show this morning.
        //   * How late a reminder may still be DELIVERED — a separate, much shorter
        //     window (LATE_GRACE), applied in the sweep below.
        val startOfToday = LocalDate.now(clock).atStartOfDay(clock.zone).toInstant()
        val from = minOf(startOfToday, now.minus(LATE_GRACE))

        val wanted = generator
            .generate(active, settings, from, now.plus(HORIZON))
            .let { quietHours.apply(it, active, settings) }
            .jitterCollisions()

        occurrences.upsertAll(wanted, now)
        // Future-only, and only PENDING. A completed occurrence is a fact about what the
        // user did; a routine edited today must not rewrite yesterday.
        occurrences.pruneFutureOrphans(now, wanted.map { it.key })

        // ── 2. Late-delivery sweep ───────────────────────────────────────────────
        // This is what rescues the user when the chain was broken — a reboot, a
        // force-stop, an OEM battery killer. Without it those reminders vanish silently.
        var deliveredLate = 0
        for (overdue in occurrences.pendingBefore(now)) {
            val lateBy = Duration.between(overdue.dueAt, now)
            when {
                lateBy > LATE_GRACE -> {
                    // Too old to be useful. Recorded as missed rather than deleted, so the
                    // history is honest and the reliability screen can show a pattern.
                    occurrences.setStatus(overdue.key, OccurrenceStatus.MISSED)
                    reliability.record(
                        event = ReliabilityEvent.MISSED,
                        now = now,
                        occurrenceKey = overdue.key,
                        scheduledFor = overdue.dueAt,
                        detail = "late by ${lateBy.toMinutes()}m",
                    )
                }

                // Already alerted once for this late delivery — status stays PENDING on
                // purpose (see markDeliveredLate's own doc) so the user can still mark it
                // done, but re-notifying on every subsequent sync (the watchdog alone
                // fires every 15 minutes) would re-alert with sound and vibration up to
                // ~12 times before the grace window closes. Wait for the user to act, or
                // for the grace window to elapse into MISSED above.
                overdue.deliveredLate -> Unit

                else -> {
                    notifier.notify(overdue, settings, isLate = true)
                    occurrences.markDeliveredLate(overdue.key)
                    reliability.record(
                        event = ReliabilityEvent.LATE,
                        now = now,
                        occurrenceKey = overdue.key,
                        scheduledFor = overdue.dueAt,
                        firedAt = now,
                    )
                    deliveredLate++
                }
            }
        }

        // ── 3. Reconcile OS alarms with what we actually want armed ──────────────
        val desired = Lookahead.select(occurrences.pendingAfter(now), now)
        val desiredKeys = desired.map { it.key }.toHashSet()
        val armed = alarms.armed()

        for (stale in armed.filter { it.occurrenceKey !in desiredKeys }) {
            scheduler.cancel(stale.slot, stale.occurrenceKey)
            alarms.release(stale.slot)
        }

        val armedKeys = armed.map { it.occurrenceKey }.toHashSet()
        val method = scheduler.methodFor(settings.maxReliabilityMode)
        var newlyArmed = 0
        for (occurrence in desired.filter { it.key !in armedKeys }) {
            val slot = alarms.acquireSlot(AlarmSlots.CHAIN)
            if (slot == null) {
                // The pool is far larger than the six-alarm lookahead, so exhausting it
                // means slots leaked. Record it rather than failing silently — a reminder
                // that cannot be armed is exactly the failure this app exists to prevent.
                reliability.record(
                    event = ReliabilityEvent.MISSED,
                    now = now,
                    occurrenceKey = occurrence.key,
                    detail = "alarm slot pool exhausted",
                )
                continue
            }
            val alarm = ArmedAlarm(
                slot = slot,
                occurrenceKey = occurrence.key,
                activityId = occurrence.activityId,
                triggerAt = occurrence.dueAt,
                method = method,
            )
            alarms.record(alarm, armedAt = now)
            scheduler.arm(alarm)
            reliability.record(
                event = ReliabilityEvent.ARMED,
                now = now,
                occurrenceKey = occurrence.key,
                method = method,
                scheduledFor = occurrence.dueAt,
            )
            newlyArmed++
        }

        if (deliveredLate > 0 || newlyArmed > 0) {
            reliability.record(
                event = ReliabilityEvent.REPAIRED,
                now = now,
                detail = "${reason.name}: armed=$newlyArmed late=$deliveredLate",
            )
        }

        reliability.prune(now)

        // Same "sync is the one place everything converges" reasoning as the rest of
        // this function — a widget must never show yesterday's next-up item, or one
        // this same sync just marked done, armed, or moved.
        widgetUpdater.refreshAll()
    }

    /**
     * Writes ONE `FORCE_STOP_DETECTED` entry per real force-stop, however many times
     * [sync] runs afterward.
     *
     * Android only exposes force-stops as a short rolling history, not an event stream —
     * there is no "notify me when this happens" API. Comparing the most recent one
     * against what is already logged is what keeps this idempotent across the many
     * `sync()` calls that will see the same historical entry.
     */
    private suspend fun recordForceStopIfNew(now: Instant) {
        val exit = forceStopChecker.latestForceStop() ?: return
        val lastRecorded = reliability.lastEventAt(ReliabilityEvent.FORCE_STOP_DETECTED)
        if (lastRecorded != null && !exit.at.isAfter(lastRecorded)) return
        reliability.record(
            event = ReliabilityEvent.FORCE_STOP_DETECTED,
            now = now,
            scheduledFor = exit.at,
            detail = exit.description,
        )
    }

    companion object {
        /**
         * How far ahead occurrences are materialised. Comfortably more than the two-hour
         * lookahead, so the next alarm always exists even if no sync runs for a day.
         */
        val HORIZON: Duration = Duration.ofHours(48)

        /**
         * How late a reminder may still be delivered.
         *
         * Long enough to cover an overnight reboot, short enough that a reminder to drink
         * water does not arrive six hours after it stopped being useful.
         */
        val LATE_GRACE: Duration = Duration.ofHours(3)
    }
}
