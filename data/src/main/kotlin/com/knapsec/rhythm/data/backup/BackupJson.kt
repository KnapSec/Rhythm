package com.knapsec.rhythm.data.backup

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.ScheduleType
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The JSON shape of a Rhythm backup, and nothing else.
 *
 * `org.json` rather than a new dependency: it ships with Android, and this project adds
 * nothing it does not need (see `libs.versions.toml` — no serialization library exists
 * here at all). Every reader uses `optX`/`runCatching` rather than `getX`, on purpose —
 * see [BackupManager] for why that is the whole point, not a shortcut. Top-level
 * functions rather than one grouping object: these are extensions on types that already
 * name what they belong to, so an object around them would only add an unused namespace.
 */

// ── Enums — by name, with a safe fallback ────────────────────────────────────────
// The same pattern `SettingsRepository` already uses for `SoundTone`. A field this app
// adds a new enum value to later must not turn an old export into a crash.

internal inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
    name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) getString(key) else null

// ── Schedule ──────────────────────────────────────────────────────────────────────

internal fun Schedule.toJson(): JSONObject = JSONObject().apply {
    put("type", type.name)
    when (this@toJson) {
        is Schedule.Fixed -> put("time", time.toString())
        is Schedule.Once -> put("at", at.toString())
        is Schedule.Anchor -> {
            put("anchor", anchor.name)
            put("offsetMinutes", offset.toMinutes())
        }

        is Schedule.Interval -> {
            put("everyMinutes", every.toMinutes())
            put("start", start.toString())
            put("end", end.toString())
        }

        is Schedule.Range -> {
            put("start", start.toString())
            put("end", end.toString())
        }
    }
}

/** Null on anything unreadable — a malformed schedule must drop the routine's timing, not the import. */
internal fun JSONObject.toSchedule(): Schedule? = runCatching {
    when (enumOrNull<ScheduleType>(optString("type", null)) ?: error("missing schedule type")) {
        ScheduleType.FIXED -> Schedule.Fixed(LocalTime.parse(getString("time")))
        ScheduleType.ONCE -> Schedule.Once(LocalDateTime.parse(getString("at")))
        ScheduleType.ANCHOR -> Schedule.Anchor(
            anchor = enumOrNull<AnchorPoint>(optString("anchor", null)) ?: error("missing anchor"),
            offset = Duration.ofMinutes(getLong("offsetMinutes")),
        )

        ScheduleType.INTERVAL -> Schedule.Interval(
            every = Duration.ofMinutes(getLong("everyMinutes")),
            start = LocalTime.parse(getString("start")),
            end = LocalTime.parse(getString("end")),
        )

        ScheduleType.RANGE -> Schedule.Range(
            start = LocalTime.parse(getString("start")),
            end = LocalTime.parse(getString("end")),
        )
    }
}.getOrNull()

// ── Activity ──────────────────────────────────────────────────────────────────────

internal fun Activity.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("description", description)
    put("emoji", emoji)
    put("kind", kind.name)
    put("schedule", schedule?.toJson())
    put("category", category.name)
    put("priority", priority.name)
    put("repeatDays", JSONArray(repeatDays.map { it.name }))
    put("enabled", enabled)
    put("soundEnabled", soundEnabled)
    put("vibrateEnabled", vibrateEnabled)
    put("quietPolicy", quietPolicy.name)
    put("createdAtEpochMillis", createdAtEpochMillis)
}

/** Null if the id or title — the two things every other field is meaningless without — are missing. */
internal fun JSONObject.toActivity(): Activity? = runCatching {
    Activity(
        id = if (has("id")) optLong("id") else error("missing id"),
        title = optString("title", "").ifBlank { error("missing title") },
        description = optStringOrNull("description"),
        emoji = optStringOrNull("emoji"),
        kind = enumOrNull<ActivityKind>(optString("kind", null)) ?: ActivityKind.ROUTINE,
        schedule = optJSONObject("schedule")?.toSchedule(),
        category = enumOrNull<ActivityCategory>(optString("category", null))
            ?: ActivityCategory.GENERAL,
        priority = enumOrNull<Priority>(optString("priority", null)) ?: Priority.NORMAL,
        repeatDays = optJSONArray("repeatDays")?.toDayOfWeekSet() ?: Activity.ALL_DAYS,
        enabled = optBoolean("enabled", true),
        soundEnabled = optBoolean("soundEnabled", true),
        vibrateEnabled = optBoolean("vibrateEnabled", true),
        quietPolicy = enumOrNull<QuietPolicy>(optString("quietPolicy", null)) ?: QuietPolicy.DEFER,
        createdAtEpochMillis = optLong("createdAtEpochMillis", 0L),
    )
}.getOrNull()

private fun JSONArray.toDayOfWeekSet(): Set<DayOfWeek> =
    (0 until length()).mapNotNull { enumOrNull<DayOfWeek>(optString(it, null)) }.toSet()
