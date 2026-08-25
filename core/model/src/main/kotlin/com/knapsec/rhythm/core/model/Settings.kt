package com.knapsec.rhythm.core.model

import java.time.LocalTime

/**
 * The four bundled tones are synthesised, so licence-clean under GPL v3. CUSTOM is any
 * ringtone, notification sound, or imported audio file the user picked via the system
 * sound picker — see [AppSettings.customSoundUri].
 */
enum class SoundTone { CRYSTAL, ZEN, ENERGETIC, CLASSIC, CUSTOM }

/**
 * A nightly window in which reminders should not shout.
 *
 * Windows that cross midnight (the normal case — 22:30 to 06:30) are the reason this
 * is a value type with tested behaviour rather than two loose fields.
 */
data class QuietHours(
    val enabled: Boolean = true,
    val start: LocalTime = LocalTime.of(22, 30),
    val end: LocalTime = LocalTime.of(6, 30),
) {
    /** True when the window wraps past midnight, e.g. 22:30 → 06:30. */
    val crossesMidnight: Boolean get() = end < start

    /**
     * Whether [time] falls inside the window.
     *
     * The window is half-open — start inclusive, end exclusive — so a reminder at
     * exactly the end of quiet hours fires normally rather than being deferred by a
     * whole cycle.
     */
    fun contains(time: LocalTime): Boolean {
        if (!enabled) return false
        // A window where start == end is treated as covering nothing, not everything;
        // "quiet from 22:00 to 22:00" almost certainly means the user has not set it up.
        if (start == end) return false
        return if (start < end) {
            time >= start && time < end
        } else {
            time >= start || time < end
        }
    }
}

data class AppSettings(
    /** Anchor point for ANCHOR routines hung off waking. */
    val wakeTime: LocalTime = LocalTime.of(7, 0),

    /** Anchor point for ANCHOR routines hung off bedtime. */
    val sleepTime: LocalTime = LocalTime.of(23, 0),

    val quietHours: QuietHours = QuietHours(),

    val soundEnabled: Boolean = true,
    val soundTone: SoundTone = SoundTone.CRYSTAL,
    /** Only meaningful when [soundTone] is [SoundTone.CUSTOM]. A persisted content:// Uri string. */
    val customSoundUri: String? = null,
    /** Display name for [customSoundUri], e.g. "Marimba" — shown in Settings, never parsed. */
    val customSoundName: String? = null,
    val vibrationEnabled: Boolean = true,

    val autoSnoozeMinutes: Int = 10,

    /**
     * When on, reminders are armed with `setAlarmClock`, which Android never defers in
     * Doze. The cost is a next-alarm indicator in the status bar. Default on, because a
     * reminder that does not arrive is worse than an extra icon.
     */
    val maxReliabilityMode: Boolean = true,
) {
    init {
        require(autoSnoozeMinutes in 1..120) {
            "Snooze must be between 1 and 120 minutes, was $autoSnoozeMinutes"
        }
    }
}
