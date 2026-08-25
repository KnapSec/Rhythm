package com.knapsec.rhythm.notification

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.knapsec.rhythm.MainActivity
import com.knapsec.rhythm.R
import com.knapsec.rhythm.alarm.AlarmScheduler
import com.knapsec.rhythm.alarm.ReminderActionReceiver
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.Priority
import java.time.LocalDate

/**
 * Turns an occurrence into the notification the user actually sees.
 *
 * Note there is no `setGroup()` anywhere here. Grouping suppresses the heads-up pop-up
 * for everything except the group summary, which would defeat the entire point of the
 * app — a reminder sitting silently in the shade is a reminder that did not work.
 */
class Notifier(private val context: Context) {

    // Lint's MissingPermission check for POST_NOTIFICATIONS only recognises
    // ActivityCompat/ContextCompat.checkSelfPermission as a valid guard — it doesn't
    // know that NotificationManagerCompat.areNotificationsEnabled() (below) already
    // reflects that exact permission state on API 33+, which is the actually-correct
    // check here since this is the compat wrapper's own notify(), not the framework's.
    @SuppressLint("MissingPermission")
    fun notify(occurrence: Occurrence, settings: AppSettings, isLate: Boolean = false) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val slot = notificationId(occurrence.key)

        val sound = settings.soundEnabled && occurrenceWantsSound(occurrence)
        val vibrate = settings.vibrationEnabled && occurrenceWantsVibrate(occurrence)
        val channelId = Channels.idFor(occurrence.priority, sound, vibrate, settings.soundTone, settings.customSoundUri)
        Channels.ensure(
            context,
            channelId,
            occurrence.priority,
            sound,
            vibrate,
            settings.soundTone,
            settings.customSoundUri,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(occurrence.title)
            .setContentText(occurrence.description ?: defaultBody(occurrence))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            // Still set for pre-O parity and for OEM skins that consult it.
            .setPriority(priorityCompat(occurrence.priority))
            .setWhen(occurrence.dueAt.toEpochMilli())
            .setShowWhen(true)
            // The user dismisses by acting, not by tapping the body — otherwise a stray
            // tap silently marks nothing done and the reminder is gone.
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setContentIntent(openIntent(occurrence, slot))
            .setDeleteIntent(actionIntent(occurrence, slot, AlarmScheduler.ACTION_DISMISS, "dismiss"))
            .addAction(
                R.drawable.ic_check,
                context.getString(R.string.action_done),
                actionIntent(occurrence, slot, AlarmScheduler.ACTION_DONE, "done"),
            )

        // Once the cap is reached, the button simply isn't offered — the notification
        // still opens and can still be marked Done, it just cannot be pushed off again.
        if (occurrence.snoozeCount < AlarmScheduler.MAX_SNOOZES) {
            builder.addAction(
                R.drawable.ic_snooze,
                context.getString(R.string.action_snooze),
                actionIntent(occurrence, slot, AlarmScheduler.ACTION_SNOOZE, "snooze"),
            )
        }

        when {
            // Late takes priority: it is more actionable information than the snooze
            // count, and the two are rare enough together that showing only one is fine.
            isLate -> builder.setSubText(context.getString(R.string.notification_late))
            occurrence.snoozeCount == AlarmScheduler.MAX_SNOOZES - 1 ->
                builder.setSubText(context.getString(R.string.notification_last_snooze))
        }
        if (occurrence.description != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(occurrence.description))
        }

        manager.notify(slot, builder.build())
    }

    /**
     * One coalesced notification for every reminder quiet hours held back overnight,
     * instead of one per reminder — the failure mode quiet hours exist to prevent.
     *
     * Deliberately no Done/Snooze actions: acting on a specific item here would need a
     * bottom-sheet-worth of per-item controls this notification isn't. It opens the app,
     * where every item is still visible and actionable individually.
     */
    @SuppressLint("MissingPermission") // See notify()'s comment — same guard, same reason.
    fun notifyDeferredGroup(group: List<Occurrence>, settings: AppSettings) {
        if (group.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        Channels.ensureDeferred(context, settings.soundTone, settings.vibrationEnabled, settings.customSoundUri)
        val resumeDate = group.first().localDateTime.toLocalDate()
        val id = deferredNotificationId(resumeDate)

        val summary = context.resources.getQuantityString(
            R.plurals.deferred_summary,
            group.size,
            group.size,
        )
        val body = group.joinToString(limit = 4, truncated = "…") { it.title }

        val builder = NotificationCompat.Builder(context, Channels.DEFERRED_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(summary)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(id))

        manager.notify(id, builder.build())
    }

    fun cancel(slot: Int) = NotificationManagerCompat.from(context).cancel(slot)

    // GENTLE stays silent/still by definition (see Channels' comment on idFor) regardless
    // of the per-routine toggles below. Previously vibrate also required URGENT priority
    // outright, which meant the "Vibrate" editor toggle did nothing for anything else —
    // fixed so both toggles are what actually decide it, for every priority above GENTLE.
    private fun occurrenceWantsSound(occurrence: Occurrence) =
        occurrence.priority != Priority.GENTLE && occurrence.soundEnabled

    private fun occurrenceWantsVibrate(occurrence: Occurrence) =
        occurrence.priority != Priority.GENTLE && occurrence.vibrateEnabled

    private fun defaultBody(occurrence: Occurrence): String =
        occurrence.intervalIndex?.let { index ->
            occurrence.intervalTotal?.let { total -> "$index of $total today" }
        } ?: context.getString(R.string.app_tagline)

    private fun priorityCompat(priority: Priority) = when (priority) {
        Priority.URGENT, Priority.NORMAL -> NotificationCompat.PRIORITY_HIGH
        Priority.GENTLE -> NotificationCompat.PRIORITY_LOW
    }

    /** Opens the app plainly — used by the coalesced notification, which has no single occurrence to deep-link to. */
    private fun openAppIntent(requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openIntent(occurrence: Occurrence, slot: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            slot,
            Intent(context, MainActivity::class.java).apply {
                action = AlarmScheduler.ACTION_SHOW_OCCURRENCE
                data = AlarmScheduler.occurrenceUri(occurrence.key, "open")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * The `verb` becomes a Uri fragment, which is what keeps Done, Snooze and Dismiss
     * distinct. They share a receiver and an occurrence key, and `filterEquals()` ignores
     * extras — so without the fragment all three would resolve to one PendingIntent and
     * whichever was created last would win every button.
     */
    private fun actionIntent(
        occurrence: Occurrence,
        slot: Int,
        action: String,
        verb: String,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        slot,
        Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            data = AlarmScheduler.occurrenceUri(occurrence.key, verb)
            putExtra(AlarmScheduler.EXTRA_OCCURRENCE_KEY, occurrence.key)
            putExtra(AlarmScheduler.EXTRA_SLOT, slot)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        /**
         * Notification ids are deliberately NOT drawn from the alarm slot pool, and a
         * hash is acceptable here where it would not be for an alarm.
         *
         * The two have different failure modes. A colliding alarm request code cancels
         * the wrong alarm — silent, permanent, and the user simply never gets a reminder.
         * A colliding notification id merely means one visible notification replaces
         * another, and at most a handful are ever on screen at once, so the probability
         * is negligible and the consequence is cosmetic.
         *
         * Using the key's hash also means the id can be recomputed anywhere the key is
         * known — the receiver, the late-delivery sweep, the widget — without threading
         * a slot through or reserving one from a pool that exists to serve alarms.
         */
        fun notificationId(occurrenceKey: String): Int = occurrenceKey.hashCode()

        /**
         * One id per resume date, not per occurrence, so every alarm in the same
         * deferred group updates the same notification instead of posting a new one —
         * this is what makes coalescing idempotent under near-simultaneous alarm fires.
         */
        fun deferredNotificationId(resumeDate: LocalDate): Int = "deferred:$resumeDate".hashCode()
    }
}
