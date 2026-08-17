package com.knapsec.rhythm.reliability

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

enum class CheckStatus { OK, WARNING, PROBLEM, UNKNOWN }

data class ReliabilityCheck(
    val id: String,
    val title: String,
    val status: CheckStatus,
    val explanation: String,
    /** Where to send the user to fix it, when a settings screen exists for it. */
    val fixIntent: Intent? = null,
    val fixLabel: String? = null,
)

/**
 * Works out why reminders might not be arriving, before the user has to wonder.
 *
 * Everything that Android exposes an API for is detected here rather than described.
 * A checklist that says "make sure notifications are enabled" is useless — the user
 * cannot tell whether they already did it. A row that says "Notifications are blocked"
 * with a button that opens the exact settings page is a different thing entirely.
 *
 * The manufacturer-specific steps that have no API live in [DeviceGuidance]. The split
 * is deliberate: this file only ever states things it can actually verify.
 */
class ReliabilityChecker(private val context: Context) {

    fun runAll(): List<ReliabilityCheck> = buildList {
        add(notificationsEnabled())
        add(exactAlarmsAllowed())
        add(batteryOptimisation())
        addNotNull(standbyBucket())
        addNotNull(doNotDisturb())
        addNotNull(notificationVolume())
    }

    private fun MutableList<ReliabilityCheck>.addNotNull(check: ReliabilityCheck?) {
        if (check != null) add(check)
    }

    private fun notificationsEnabled(): ReliabilityCheck {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return ReliabilityCheck(
            id = "notifications",
            title = "Notifications",
            status = if (enabled) CheckStatus.OK else CheckStatus.PROBLEM,
            explanation = if (enabled) {
                "Rhythm is allowed to notify you."
            } else {
                "Notifications are turned off, so no reminder can reach you at all."
            },
            fixIntent = if (enabled) {
                null
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            },
            fixLabel = "Open notification settings",
        )
    }

    private fun exactAlarmsAllowed(): ReliabilityCheck {
        val am = context.getSystemService(AlarmManager::class.java)
        val allowed = when {
            am == null -> false
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> am.canScheduleExactAlarms()
            else -> true
        }
        return ReliabilityCheck(
            id = "exact_alarms",
            title = "Exact alarms",
            status = if (allowed) CheckStatus.OK else CheckStatus.PROBLEM,
            explanation = if (allowed) {
                "Reminders can fire at the exact minute you chose."
            } else {
                "Without this, reminders arrive in a rough ten-minute window instead of on time."
            },
            fixIntent = if (allowed || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                null
            } else {
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", context.packageName, null),
                )
            },
            fixLabel = "Allow exact alarms",
        )
    }

    private fun batteryOptimisation(): ReliabilityCheck {
        val pm = context.getSystemService(PowerManager::class.java)
        val exempt = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        return ReliabilityCheck(
            id = "battery",
            title = "Battery optimisation",
            status = if (exempt) CheckStatus.OK else CheckStatus.WARNING,
            explanation = if (exempt) {
                "Android will not put Rhythm to sleep between reminders."
            } else {
                "Android may stop waking Rhythm after a few idle days. This is the most common reason reminder apps go quiet."
            },
            fixIntent = if (exempt) {
                null
            } else {
                // The direct request needs the manifest permission; the settings list is
                // the fallback that always works.
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${context.packageName}"))
            },
            fixLabel = "Allow unrestricted battery",
        )
    }

    /**
     * RESTRICTED is the bucket Android puts apps in when it has decided they are rarely
     * used. It severely limits alarms and jobs, and nothing in the app can undo it —
     * only the user opening Rhythm more often, or granting the battery exemption.
     */
    private fun standbyBucket(): ReliabilityCheck? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val bucket = runCatching { usm.appStandbyBucket }.getOrNull() ?: return null

        val (status, text) = when {
            bucket <= UsageStatsManager.STANDBY_BUCKET_ACTIVE ->
                CheckStatus.OK to "Android considers Rhythm actively used."
            bucket <= UsageStatsManager.STANDBY_BUCKET_FREQUENT ->
                CheckStatus.OK to "Android is happy to wake Rhythm on schedule."
            bucket <= UsageStatsManager.STANDBY_BUCKET_RARE ->
                CheckStatus.WARNING to "Android has marked Rhythm as rarely used, which can delay reminders."
            else ->
                CheckStatus.PROBLEM to "Android has restricted Rhythm in the background. Granting unrestricted battery use is the fastest way out of this."
        }
        return ReliabilityCheck(
            id = "standby",
            title = "App standby",
            status = status,
            explanation = text,
        )
    }

    /**
     * Reported, never fought. Rhythm deliberately does not hold
     * ACCESS_NOTIFICATION_POLICY, so it cannot override Do Not Disturb — but silently
     * saying nothing while DND swallows every reminder would be worse than useless.
     */
    private fun doNotDisturb(): ReliabilityCheck? {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return null
        val filter = runCatching { nm.currentInterruptionFilter }.getOrNull() ?: return null
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) return null

        return ReliabilityCheck(
            id = "dnd",
            title = "Do Not Disturb is on",
            status = CheckStatus.WARNING,
            explanation = "Reminders will stay silent while it is on. Rhythm never overrides Do Not Disturb — use quiet hours in Settings if you want Rhythm itself to stay quiet at night.",
            // ACTION_ZEN_MODE_SETTINGS is not part of the public SDK, so the constant is
            // written out. It resolves on stock Android and every major OEM skin; the
            // caller guards with resolveActivity and falls back to app details, so a
            // device without it degrades rather than crashes.
            fixIntent = Intent("android.settings.ZEN_MODE_SETTINGS"),
            fixLabel = "Open Do Not Disturb settings",
        )
    }

    private fun notificationVolume(): ReliabilityCheck? {
        val am = context.getSystemService(AudioManager::class.java) ?: return null
        val silent = am.ringerMode != AudioManager.RINGER_MODE_NORMAL ||
            am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0
        if (!silent) return null

        return ReliabilityCheck(
            id = "volume",
            title = "Notification sound is off",
            status = CheckStatus.WARNING,
            explanation = "Reminders will still appear on screen, but you will not hear the chime.",
        )
    }

    /** Last-resort destination when a specific settings screen is unavailable. */
    fun appDetailsIntent(): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )

    /**
     * Makes a fix button safe to press on any device.
     *
     * Several of the settings screens above are either version-gated or, in the case of
     * Do Not Disturb, not part of the public SDK at all. A missing one must degrade to
     * the app's own details page rather than throw ActivityNotFoundException in the face
     * of a user who is already trying to fix something.
     */
    fun resolvable(intent: Intent): Intent =
        if (intent.resolveActivity(context.packageManager) != null) {
            intent
        } else {
            appDetailsIntent()
        }
}
