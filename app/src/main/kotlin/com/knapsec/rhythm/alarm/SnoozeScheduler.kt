package com.knapsec.rhythm.alarm

import com.knapsec.rhythm.data.repository.AlarmRepository
import com.knapsec.rhythm.data.repository.AlarmSlots
import com.knapsec.rhythm.data.repository.ArmedAlarm
import com.knapsec.rhythm.data.repository.OccurrenceRepository
import com.knapsec.rhythm.data.settings.SettingsRepository
import com.knapsec.rhythm.notification.Notifier
import java.time.Clock
import java.time.Instant

/**
 * Re-arms a snoozed reminder.
 *
 * Snoozes get their own slot range so they cannot starve the main chain: a user who
 * snoozes ten things in a row must not exhaust the pool the scheduler needs to arm the
 * next real reminder.
 *
 * A snooze uses the same delivery method as the chain, so it inherits the same Doze
 * guarantees — a snoozed reminder that quietly becomes inexact would be worse than not
 * offering snooze at all.
 */
class SnoozeScheduler(
    private val clock: Clock,
    private val alarms: AlarmRepository,
    private val occurrences: OccurrenceRepository,
    private val settings: SettingsRepository,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
) {

    /**
     * Records the snooze and arms it — in that order, and both here.
     *
     * `occurrences.markSnoozed` (which increments `snoozeCount`) used to run in the
     * caller *before* this was invoked, so the cap check below was comparing against an
     * already-incremented count — off by one. `Notifier` offers Snooze through count 2
     * (of `MAX_SNOOZES = 3`) and labels that one "your last snooze," but with the
     * increment happening first, `arm()` saw `snoozeCount == 3` on exactly that tap and
     * refused it, immediately re-notifying instead. The count is only incremented here,
     * after the check passes, so what the check sees matches what the user was told.
     */
    suspend fun arm(occurrenceKey: String, until: Instant) {
        val occurrence = occurrences.byKey(occurrenceKey) ?: return

        // Belt-and-braces: `Notifier` already stops offering the Snooze button once the
        // cap is reached, so this should be unreachable in normal use. It exists for a
        // stale action intent (an old notification tapped after the count moved on) —
        // re-notify immediately instead of silently granting one more snooze.
        if (occurrence.snoozeCount >= AlarmScheduler.MAX_SNOOZES) {
            notifier.notify(occurrence, settings.current())
            return
        }

        occurrences.markSnoozed(occurrenceKey, until)

        // Release any previous snooze for this occurrence, or repeated snoozing would
        // leak a slot each time round.
        alarms.byOccurrence(occurrenceKey)?.let {
            scheduler.cancel(it.slot, occurrenceKey)
            alarms.release(it.slot)
        }

        val slot = alarms.acquireSlot(AlarmSlots.SNOOZE) ?: return
        val method = scheduler.methodFor(settings.current().maxReliabilityMode)
        val alarm = ArmedAlarm(
            slot = slot,
            occurrenceKey = occurrenceKey,
            activityId = occurrence.activityId,
            triggerAt = until,
            method = method,
        )
        alarms.record(alarm, armedAt = clock.instant())
        scheduler.arm(alarm)
    }
}
