package com.knapsec.rhythm.data.backup

import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.core.model.SoundTone
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The other half of [BackupJson]'s mapping — completed-occurrence history and settings.
 * Split into its own file purely to stay under detekt's per-file function-count limit;
 * see [BackupJson]'s doc comment for the shared design notes (`org.json`, `optX`/
 * `runCatching` throughout, top-level functions rather than a grouping object).
 */

// ── Occurrence (completed history only — see BackupManager) ─────────────────────

internal fun Occurrence.toJson(): JSONObject = JSONObject().apply {
    put("key", key)
    put("activityId", activityId)
    put("title", title)
    put("description", description)
    put("emoji", emoji)
    put("kind", kind.name)
    put("type", type.name)
    put("category", category.name)
    put("priority", priority.name)
    put("dueAtEpochMillis", dueAt.toEpochMilli())
    put("localDateTime", localDateTime.toString())
    put("endsAtEpochMillis", endsAt?.toEpochMilli())
    put("status", status.name)
    put("intervalIndex", intervalIndex)
    put("intervalTotal", intervalTotal)
    put("quietPolicyApplied", quietPolicyApplied?.name)
    put("deliveredLate", deliveredLate)
    put("snoozeCount", snoozeCount)
}

/** Null on anything unreadable — one bad row must drop, not fail the whole import. */
internal fun JSONObject.toOccurrence(): Occurrence? = runCatching {
    Occurrence(
        key = optString("key", "").ifBlank { error("missing key") },
        activityId = getLong("activityId"),
        title = optString("title", ""),
        description = optStringOrNull("description"),
        emoji = optStringOrNull("emoji"),
        kind = enumOrNull<ActivityKind>(optString("kind", null)) ?: ActivityKind.ROUTINE,
        type = enumOrNull<ScheduleType>(optString("type", null)) ?: error("missing type"),
        category = enumOrNull<ActivityCategory>(optString("category", null)) ?: error("missing category"),
        priority = enumOrNull<Priority>(optString("priority", null)) ?: error("missing priority"),
        dueAt = Instant.ofEpochMilli(getLong("dueAtEpochMillis")),
        localDateTime = LocalDateTime.parse(getString("localDateTime")),
        endsAt = if (has("endsAtEpochMillis") && !isNull("endsAtEpochMillis")) {
            Instant.ofEpochMilli(getLong("endsAtEpochMillis"))
        } else {
            null
        },
        status = enumOrNull<OccurrenceStatus>(optString("status", null)) ?: OccurrenceStatus.DONE,
        intervalIndex = if (has("intervalIndex") && !isNull("intervalIndex")) getInt("intervalIndex") else null,
        intervalTotal = if (has("intervalTotal") && !isNull("intervalTotal")) getInt("intervalTotal") else null,
        quietPolicyApplied = enumOrNull<QuietPolicy>(optString("quietPolicyApplied", null)),
        deliveredLate = optBoolean("deliveredLate", false),
        snoozeCount = optInt("snoozeCount", 0),
    )
}.getOrNull()

// ── Settings ──────────────────────────────────────────────────────────────────────

internal fun AppSettings.toJson(): JSONObject = JSONObject().apply {
    put("wakeTime", wakeTime.toString())
    put("sleepTime", sleepTime.toString())
    put(
        "quietHours",
        JSONObject().apply {
            put("enabled", quietHours.enabled)
            put("start", quietHours.start.toString())
            put("end", quietHours.end.toString())
        },
    )
    put("soundEnabled", soundEnabled)
    put("soundTone", soundTone.name)
    put("vibrationEnabled", vibrationEnabled)
    put("autoSnoozeMinutes", autoSnoozeMinutes)
    put("maxReliabilityMode", maxReliabilityMode)
}

/**
 * Falls back to [AppSettings]' own defaults field-by-field, never all-or-nothing — an
 * export missing one new field, or one with an unparsable value, should not discard the
 * wake time (or the rest of the backup's activities/history) it does have. Every parse
 * is its own [runCatching] so one bad time string can't take out its siblings.
 */
internal fun JSONObject.toAppSettings(): AppSettings {
    val defaults = AppSettings()
    val quiet = optJSONObject("quietHours")
    return AppSettings(
        wakeTime = parseTimeOrNull(optStringOrNull("wakeTime")) ?: defaults.wakeTime,
        sleepTime = parseTimeOrNull(optStringOrNull("sleepTime")) ?: defaults.sleepTime,
        quietHours = QuietHours(
            enabled = quiet?.optBoolean("enabled", true) ?: defaults.quietHours.enabled,
            start = parseTimeOrNull(quiet?.optStringOrNull("start")) ?: defaults.quietHours.start,
            end = parseTimeOrNull(quiet?.optStringOrNull("end")) ?: defaults.quietHours.end,
        ),
        soundEnabled = optBoolean("soundEnabled", defaults.soundEnabled),
        soundTone = enumOrNull<SoundTone>(optString("soundTone", null)) ?: defaults.soundTone,
        vibrationEnabled = optBoolean("vibrationEnabled", defaults.vibrationEnabled),
        // Mirrors the `require` in `AppSettings` — see `SettingsViewModel.SNOOZE_MIN/MAX`
        // for the same clamp applied at the UI layer.
        autoSnoozeMinutes = optInt("autoSnoozeMinutes", defaults.autoSnoozeMinutes)
            .coerceIn(MIN_SNOOZE_MINUTES, MAX_SNOOZE_MINUTES),
        maxReliabilityMode = optBoolean("maxReliabilityMode", defaults.maxReliabilityMode),
    )
}

private fun parseTimeOrNull(value: String?): LocalTime? =
    value?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

private const val MIN_SNOOZE_MINUTES = 1
private const val MAX_SNOOZE_MINUTES = 120
