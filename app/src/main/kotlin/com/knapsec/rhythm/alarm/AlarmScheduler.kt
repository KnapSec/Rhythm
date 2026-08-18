package com.knapsec.rhythm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import androidx.core.net.toUri
import com.knapsec.rhythm.MainActivity
import com.knapsec.rhythm.core.model.AlarmMethod
import com.knapsec.rhythm.data.repository.ArmedAlarm

/**
 * Arms and cancels OS alarms.
 *
 * Two decisions here are load-bearing, and both came out of the platform docs rather
 * than intuition:
 *
 * **`setAlarmClock` is the primary path, not `setExactAndAllowWhileIdle`.** The latter is
 * documented as unable to fire "more than once per nine minutes, per app" while the
 * device is in Doze, and the system may reorder those alarms freely. Rhythm routinely
 * has reminders minutes apart — an interval nudge landing near a fixed reminder — so
 * that floor would silently swallow them. `setAlarmClock` is the only alarm API Google
 * documents as never deferred by Doze. The cost is a next-alarm indicator in the status
 * bar, which is a fair trade for reminders that actually arrive, and is exposed as a
 * user setting anyway.
 *
 * **PendingIntent identity comes from a data Uri, not from extras.** `filterEquals()`
 * ignores extras entirely, so two occurrences whose Intents differ only by a Long extra
 * are THE SAME PendingIntent to the system. That is the classic "only the last alarm
 * fires" and "cancel cancelled the wrong one" bug. The occurrence key goes in the Uri,
 * where it actually distinguishes them.
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(AlarmManager::class.java)

    /** Whether the OS will currently grant us exact alarms at all. */
    fun canScheduleExact(): Boolean {
        val am = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * Chooses the strongest delivery mechanism currently available.
     *
     * Recorded on the alarm so the reliability log can attribute a missed reminder to the
     * mechanism that was actually used, rather than the one we hoped for.
     */
    fun methodFor(maxReliabilityMode: Boolean): AlarmMethod = when {
        !canScheduleExact() -> AlarmMethod.WINDOW
        maxReliabilityMode -> AlarmMethod.ALARM_CLOCK
        else -> AlarmMethod.EXACT_IDLE
    }

    fun arm(alarm: ArmedAlarm) {
        val am = alarmManager ?: return
        val fire = firePendingIntent(alarm)
        val triggerAt = alarm.triggerAt.toEpochMilli()

        when (alarm.method) {
            AlarmMethod.ALARM_CLOCK -> {
                // The "show" intent is what the system opens if the user taps the alarm
                // indicator. Pointing it at the app is friendlier than a null.
                val show = PendingIntent.getActivity(
                    context,
                    alarm.slot,
                    Intent(context, MainActivity::class.java).apply {
                        action = ACTION_SHOW_OCCURRENCE
                        data = occurrenceUri(alarm.occurrenceKey, "show")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), fire)
            }

            AlarmMethod.EXACT_IDLE -> AlarmManagerCompat.setExactAndAllowWhileIdle(
                am,
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                fire,
            )

            // No exact-alarm capability at all. A ten-minute window centred slightly
            // early is the best that can be promised, and the Reliability screen says so
            // rather than letting the user believe reminders are exact.
            AlarmMethod.WINDOW -> am.setWindow(
                AlarmManager.RTC_WAKEUP,
                triggerAt - 5 * 60_000L,
                10 * 60_000L,
                fire,
            )
        }
    }

    fun cancel(slot: Int, occurrenceKey: String) {
        val am = alarmManager ?: return
        // Rebuilding a byte-identical Intent is what makes this cancel the right alarm.
        // Because the key lives in the Uri and the slot is the request code, and both are
        // deterministic, the reconstructed PendingIntent matches the armed one exactly.
        am.cancel(
            PendingIntent.getBroadcast(
                context,
                slot,
                fireIntent(occurrenceKey, slot),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    }

    private fun firePendingIntent(alarm: ArmedAlarm): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarm.slot,
            fireIntent(alarm.occurrenceKey, alarm.slot),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun fireIntent(occurrenceKey: String, slot: Int) =
        Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            // Identity lives here. filterEquals() ignores extras, so putting the key only
            // in an extra would make every occurrence the same PendingIntent.
            data = occurrenceUri(occurrenceKey, "fire")
            putExtra(EXTRA_OCCURRENCE_KEY, occurrenceKey)
            putExtra(EXTRA_SLOT, slot)
        }

    companion object {
        const val ACTION_FIRE = "com.knapsec.rhythm.FIRE"
        const val ACTION_DONE = "com.knapsec.rhythm.DONE"
        const val ACTION_SNOOZE = "com.knapsec.rhythm.SNOOZE"
        const val ACTION_DISMISS = "com.knapsec.rhythm.DISMISS"
        const val ACTION_SHOW_OCCURRENCE = "com.knapsec.rhythm.SHOW"

        const val EXTRA_OCCURRENCE_KEY = "occurrence_key"
        const val EXTRA_SLOT = "slot"

        /**
         * How many times one occurrence may be snoozed before Rhythm stops offering it.
         *
         * Unbounded snoozing is a real failure mode, not a hypothetical one: without a
         * cap the Snooze button lets a reminder be deferred forever, which is the exact
         * outcome the app exists to prevent. The last offered snooze escalates its
         * copy (see `Notifier`) so the cap is not a silent surprise.
         */
        const val MAX_SNOOZES = 3

        /**
         * The fragment is what separates Done from Snooze for the same occurrence: both
         * target the same receiver with the same key, so without it `filterEquals()`
         * would treat them as one PendingIntent and the buttons would collide.
         */
        fun occurrenceUri(key: String, verb: String) =
            "rhythm://occurrence/${android.net.Uri.encode(key)}#$verb".toUri()
    }
}
