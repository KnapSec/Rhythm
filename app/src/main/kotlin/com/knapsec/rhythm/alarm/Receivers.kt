package com.knapsec.rhythm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.data.repository.ReliabilityEvent
import com.knapsec.rhythm.notification.Notifier
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Runs work that must outlive `onReceive` without tripping the broadcast ANR watchdog.
 *
 * `onReceive` is on the main thread with a hard time budget. `goAsync()` does not extend
 * that budget so much as let us return from `onReceive` while keeping the process alive
 * and the broadcast un-finished — so `finish()` must be called on every path, including
 * failure, or the system eventually kills us for holding the broadcast open.
 *
 * The coroutine runs on the application scope, never a receiver-local one: a scope tied
 * to the receiver instance would be cancelled the moment the instance is collected,
 * which is frequently before the database write completes.
 */
private fun BroadcastReceiver.runAsync(
    context: Context,
    timeoutMillis: Long = 8_000,
    block: suspend (RhythmApp) -> Unit,
) {
    val app = context.applicationContext as? RhythmApp ?: return
    val pending = goAsync()
    app.appScope.launch {
        try {
            withTimeout(timeoutMillis) { block(app) }
        } catch (t: Throwable) {
            runCatching {
                app.container.reliability.record(
                    event = ReliabilityEvent.MISSED,
                    now = app.container.clock.instant(),
                    detail = "receiver failed: ${t.javaClass.simpleName}: ${t.message}",
                )
            }
        } finally {
            pending.finish()
        }
    }
}

/**
 * An alarm came due.
 *
 * Not exported: the only thing that can reach it is AlarmManager, delivering a
 * PendingIntent that carries this app's own uid.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE) return
        val key = intent.getStringExtra(AlarmScheduler.EXTRA_OCCURRENCE_KEY) ?: return
        val slot = intent.getIntExtra(AlarmScheduler.EXTRA_SLOT, -1)

        runAsync(context) { app ->
            val c = app.container
            val now = c.clock.instant()
            val occurrence = c.occurrences.byKey(key)

            if (occurrence != null) {
                if (occurrence.quietPolicyApplied == QuietPolicy.DEFER) {
                    // Every occurrence quiet hours pushed to this same morning fires its
                    // own alarm, but they must read as ONE catch-up notification, not
                    // one ping each — that duplication is the exact bug being fixed.
                    // Querying "still pending" here rather than passing just this one
                    // occurrence is what makes it correct however many of the group's
                    // alarms have already fired.
                    val group = c.occurrences.pendingDeferredOn(occurrence.localDateTime.toLocalDate())
                    c.notifier.notifyDeferredGroup(group, c.settings.current())
                } else {
                    c.notifier.notify(occurrence, c.settings.current())
                }
                c.reliability.record(
                    event = ReliabilityEvent.FIRED,
                    now = now,
                    occurrenceKey = key,
                    scheduledFor = occurrence.dueAt,
                    firedAt = now,
                )
            }

            // Free the slot before re-syncing, so the reconcile can reuse it immediately.
            if (slot >= 0) c.alarms.release(slot)

            // Re-arm the next link. This is the normal chain; the watchdog exists for
            // when this path never runs at all.
            c.syncer.sync(SyncReason.ALARM_FIRED)
        }
    }
}

/** "Done", "Snooze" and swipe-away, handled without opening the app. */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(AlarmScheduler.EXTRA_OCCURRENCE_KEY) ?: return
        val action = intent.action ?: return

        // Cancel synchronously. The user's mental model is "I tapped Done, it goes away
        // now" — not "it goes away once a database round-trip finishes".
        if (action != AlarmScheduler.ACTION_DISMISS) {
            NotificationManagerCompat.from(context).cancel(Notifier.notificationId(key))
        }

        runAsync(context) { app ->
            val c = app.container
            val now = c.clock.instant()
            when (action) {
                AlarmScheduler.ACTION_DONE -> {
                    c.occurrences.markDone(key, now)
                    c.syncer.sync(SyncReason.DATA_EDIT)
                }

                // `SnoozeScheduler.arm()` owns recording the snooze itself (see its own
                // doc comment) — calling `markSnoozed` here too would double-increment
                // `snoozeCount` and reintroduce the off-by-one it was written to fix.
                AlarmScheduler.ACTION_SNOOZE -> {
                    val settings = c.settings.current()
                    val until = now.plusSeconds(settings.autoSnoozeMinutes * 60L)
                    c.snoozes.arm(key, until)
                    c.syncer.sync(SyncReason.DATA_EDIT)
                }

                AlarmScheduler.ACTION_DISMISS -> {
                    c.occurrences.setStatus(key, OccurrenceStatus.IGNORED)
                    c.syncer.sync(SyncReason.DATA_EDIT)
                }
            }
        }
    }
}

/**
 * Rebuilds the alarm chain after anything that could have destroyed it.
 *
 * Boot and package-replace are the obvious ones. `TIME_SET` and `TIMEZONE_CHANGED`
 * matter just as much: every armed alarm is an absolute instant, so moving the clock or
 * flying to another timezone silently shifts every reminder off its intended wall-clock
 * time until this runs. `DATE_CHANGED` rolls the day over for a day-based app.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reason = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            -> SyncReason.BOOT

            Intent.ACTION_MY_PACKAGE_REPLACED -> SyncReason.PACKAGE_REPLACED
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> SyncReason.TIME_CHANGED
            Intent.ACTION_DATE_CHANGED -> SyncReason.TIME_CHANGED
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" ->
                SyncReason.PERMISSION_CHANGED

            else -> return
        }

        runAsync(context, timeoutMillis = 20_000) { app ->
            val c = app.container
            if (reason == SyncReason.BOOT) {
                // Every alarm the OS held is gone after a reboot. Clearing our record of
                // them first prevents the reconcile from believing they are still armed.
                c.alarms.clear()
                c.reliability.record(ReliabilityEvent.BOOT, c.clock.instant())
            }
            c.syncer.sync(reason)
            app.container.watchdog.ensureScheduled()
        }
    }
}
