package com.knapsec.rhythm.notification

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import androidx.core.net.toUri
import com.knapsec.rhythm.R
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.SoundTone

/**
 * Notification channels for Rhythm.
 *
 * Three facts about Android drive this whole file:
 *
 *  1. A channel's sound, importance and vibration are FROZEN once the channel is
 *     created. They can never be changed, only replaced by a new channel.
 *  2. `Notification.Builder.setSound()` has been ignored since API 26. Sound is a
 *     property of the channel, not of the notification.
 *  3. Only IMPORTANCE_HIGH produces a heads-up pop-up.
 *
 * Together those mean a per-routine sound/vibrate toggle, three priority levels and a
 * user-selectable tone cannot be expressed on one channel — each combination needs its
 * own. Channels are therefore created LAZILY, so someone who only ever uses
 * "normal, with sound" sees a single entry in system settings rather than a wall of
 * unused ones.
 *
 * Rhythm never calls `setBypassDnd`. Do Not Disturb is the user's decision, and quiet
 * hours is the app's own answer to night-time reminders.
 */
object Channels {

    /**
     * Bump ONLY to change the behaviour of existing channels.
     *
     * Because channels are immutable, a bump means creating a whole new set and
     * abandoning the old — and Android shows the user a count of deleted channels as a
     * spam-prevention signal. So this should move at most once or twice in the app's
     * lifetime, batching every behavioural change into one bump.
     *
     * Bumped 1 -> 2: the vibration pattern was strengthened (see VIBRATION_PATTERN) but
     * that change is dead on arrival for anyone who already has this app installed —
     * their channels were already created under the old, weak pattern, `ensure()` below
     * short-circuits on an existing channel id, and nothing short of this bump ever
     * revisits it. This is exactly the "batch every behavioural change into one bump"
     * case the comment above warns about.
     */
    const val SCHEMA = 2

    const val GROUP_ID = "grp.reminders.v1"

    /** Quiet-hours catch-up. One coalesced notification, never one per deferred item. */
    const val DEFERRED_ID = "rem.deferred.v$SCHEMA"

    /**
     * Resource NAMES are frozen. The sound Uri below is path-form
     * (`android.resource://pkg/raw/ting_crystal_v1`) rather than the numeric-id form,
     * because R ids are reassigned between builds and a channel created against a stale
     * numeric id plays nothing. Path-form is resolved by name at playback time.
     *
     * To change a tone, add a `_v2` file and bump [SCHEMA]. Never overwrite a shipped file.
     */
    private val TONE_RESOURCE = mapOf(
        SoundTone.CRYSTAL to "ting_crystal_v1",
        SoundTone.ZEN to "ting_zen_v1",
        SoundTone.ENERGETIC to "ting_energetic_v1",
        SoundTone.CLASSIC to "ting_classic_v1",
    )

    /**
     * Three deliberate pulses, long enough to actually be felt in a pocket. The original
     * single 120ms double-tap was inaudible/unfelt in practice — this is still a nudge,
     * not an alarm-length buzz, but it needs to register at all to serve its purpose.
     */
    private val VIBRATION_PATTERN = longArrayOf(0, 300, 150, 300, 150, 300)

    /**
     * The channel a reminder should use.
     *
     * The selected tone is part of the id because a channel's sound cannot be changed
     * after creation — switching tone in Settings therefore means moving to a different
     * channel, not mutating the current one.
     */
    fun idFor(
        priority: Priority,
        sound: Boolean,
        vibrate: Boolean,
        tone: SoundTone,
        customSoundUri: String? = null,
    ): String {
        // GENTLE is silent by definition, so tone and the sound flag are irrelevant to it.
        if (priority == Priority.GENTLE) return "rem.gentle.v$SCHEMA"

        val p = priority.name.lowercase()
        // A custom sound is user-picked and open-ended, unlike the 4 bundled tone names,
        // so its identity in the channel id is a hash of the Uri rather than the enum name
        // — otherwise switching custom sounds would silently reuse the same frozen channel.
        val toneKey = if (tone == SoundTone.CUSTOM) {
            "custom${customSoundUri.hashCode()}"
        } else {
            tone.name.lowercase()
        }
        return when {
            sound && vibrate -> "rem.$p.sv.$toneKey.v$SCHEMA"
            sound -> "rem.$p.s.$toneKey.v$SCHEMA"
            vibrate -> "rem.$p.v.v$SCHEMA"
            else -> "rem.$p.q.v$SCHEMA"
        }
    }

    /**
     * Creates the channel if it does not already exist.
     *
     * Never touches an existing channel: the user may have customised its sound or
     * turned its pop-up off, and silently reasserting our defaults over that would be
     * rude — and is impossible for the frozen properties anyway.
     */
    fun ensure(
        context: Context,
        id: String,
        priority: Priority,
        sound: Boolean,
        vibrate: Boolean,
        tone: SoundTone,
        customSoundUri: String? = null,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(id) != null) return

        nm.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_ID, context.getString(R.string.channel_group_reminders)),
        )

        val importance = when (priority) {
            // Both URGENT and NORMAL must pop up — that is the core promise of the app.
            // They differ in vibration default and in how the UI presents them.
            Priority.URGENT, Priority.NORMAL -> NotificationManager.IMPORTANCE_HIGH
            Priority.GENTLE -> NotificationManager.IMPORTANCE_LOW
        }

        val channel = NotificationChannel(id, nameFor(context, priority, sound, vibrate), importance).apply {
            group = GROUP_ID
            description = context.getString(R.string.channel_desc_reminders)
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE

            enableVibration(vibrate && priority != Priority.GENTLE)
            if (vibrate && priority != Priority.GENTLE) vibrationPattern = VIBRATION_PATTERN

            if (sound && priority != Priority.GENTLE) {
                setSound(soundUri(context, tone, customSoundUri), audioAttributes())
            } else {
                setSound(null, null)
            }
        }
        nm.createNotificationChannel(channel)
    }

    fun ensureDeferred(context: Context, tone: SoundTone, vibrate: Boolean, customSoundUri: String? = null) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(DEFERRED_ID) != null) return

        nm.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_ID, context.getString(R.string.channel_group_reminders)),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                DEFERRED_ID,
                context.getString(R.string.channel_deferred),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                group = GROUP_ID
                description = context.getString(R.string.channel_deferred_desc)
                setSound(soundUri(context, tone, customSoundUri), audioAttributes())
                enableVibration(vibrate)
                if (vibrate) vibrationPattern = VIBRATION_PATTERN
            },
        )
    }

    /**
     * USAGE_NOTIFICATION, not USAGE_ALARM.
     *
     * The alarm stream is louder and plays through silent mode, which is right for a
     * wake-up alarm and hostile for thirty routine nudges a day. FLAG_AUDIBILITY_ENFORCED
     * is deliberately not set, so the user's silent mode always wins.
     */
    private fun audioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** Falls back to the bundled CRYSTAL tone if CUSTOM was selected with no Uri saved. */
    private fun soundUri(context: Context, tone: SoundTone, customSoundUri: String? = null): Uri {
        if (tone == SoundTone.CUSTOM && customSoundUri != null) return customSoundUri.toUri()
        val name = TONE_RESOURCE.getValue(if (tone == SoundTone.CUSTOM) SoundTone.CRYSTAL else tone)
        return "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/raw/$name".toUri()
    }

    private fun nameFor(context: Context, priority: Priority, sound: Boolean, vibrate: Boolean): String {
        val base = when (priority) {
            Priority.URGENT -> context.getString(R.string.priority_urgent)
            Priority.NORMAL -> context.getString(R.string.priority_normal)
            Priority.GENTLE -> context.getString(R.string.priority_gentle)
        }
        if (priority == Priority.GENTLE) return base
        val suffix = when {
            sound && vibrate -> context.getString(R.string.channel_suffix_sound_vibrate)
            sound -> context.getString(R.string.channel_suffix_sound)
            vibrate -> context.getString(R.string.channel_suffix_vibrate)
            else -> context.getString(R.string.channel_suffix_silent)
        }
        return "$base · $suffix"
    }
}
