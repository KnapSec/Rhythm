package com.knapsec.rhythm.data.backup

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.SoundTone
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Round-trip correctness for the backup file format — the actual risk in this feature.
 * `org.json` is an android.jar stub outside Robolectric (every method throws "not
 * mocked"), hence the runner: this needs the real implementation, not a mock of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupJsonTest {

    // ── Schedule — every variant, both directions ────────────────────────────────

    @Test
    fun `Fixed schedule round-trips`() {
        val original = Schedule.Fixed(LocalTime.of(8, 0))
        assertEquals(original, original.toJson().toSchedule())
    }

    @Test
    fun `Once schedule round-trips`() {
        val original = Schedule.Once(LocalDateTime.of(2026, 9, 4, 10, 0))
        assertEquals(original, original.toJson().toSchedule())
    }

    @Test
    fun `Anchor schedule round-trips with a negative offset`() {
        // Negative means "before" — the sign is exactly the thing most likely to get
        // lost in a careless minutes-as-unsigned-Long mapping.
        val original = Schedule.Anchor(AnchorPoint.SLEEP, Duration.ofMinutes(-45))
        assertEquals(original, original.toJson().toSchedule())
    }

    @Test
    fun `Interval schedule round-trips`() {
        val original = Schedule.Interval(Duration.ofMinutes(90), LocalTime.of(9, 0), LocalTime.of(18, 0))
        assertEquals(original, original.toJson().toSchedule())
    }

    @Test
    fun `Range schedule round-trips`() {
        val original = Schedule.Range(LocalTime.of(22, 0), LocalTime.of(6, 0))
        assertEquals(original, original.toJson().toSchedule())
    }

    @Test
    fun `a schedule with an unknown type name comes back null, not a crash`() {
        val json = JSONObject().put("type", "SOME_FUTURE_TYPE")
        assertNull(json.toSchedule())
    }

    @Test
    fun `a schedule missing its own required field comes back null`() {
        val json = JSONObject().put("type", "FIXED") // no "time"
        assertNull(json.toSchedule())
    }

    // ── Activity ──────────────────────────────────────────────────────────────────

    @Test
    fun `an Activity with every optional field set round-trips exactly`() {
        val original = Activity(
            id = 42,
            title = "Hydrate & morning light",
            description = "A glass of water",
            emoji = "💧",
            kind = ActivityKind.ROUTINE,
            schedule = Schedule.Anchor(AnchorPoint.WAKE, Duration.ofMinutes(10)),
            category = ActivityCategory.HEALTH,
            priority = Priority.GENTLE,
            repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            enabled = false,
            soundEnabled = false,
            vibrateEnabled = true,
            quietPolicy = QuietPolicy.IGNORE_QUIET_HOURS,
            createdAtEpochMillis = 1_700_000_000_000,
        )

        assertEquals(original, original.toJson().toActivity())
    }

    @Test
    fun `an undated Activity with no optional fields round-trips`() {
        val original = Activity(id = 1, title = "Someday", schedule = null)
        assertEquals(original, original.toJson().toActivity())
    }

    @Test
    fun `an Activity JSON missing a title comes back null rather than an Activity that would fail its own require`() {
        val json = JSONObject().put("id", 1)
        assertNull(json.toActivity())
    }

    @Test
    fun `an Activity JSON missing an id comes back null`() {
        val json = JSONObject().put("title", "Untitled")
        assertNull(json.toActivity())
    }

    @Test
    fun `an unrecognised category falls back to GENERAL instead of dropping the whole routine`() {
        val json = Activity(id = 1, title = "X", schedule = null).toJson()
        json.put("category", "SOME_FUTURE_CATEGORY")

        assertEquals(ActivityCategory.GENERAL, json.toActivity()?.category)
    }

    @Test
    fun `an empty repeatDays array survives as an empty set, not the ALL_DAYS default`() {
        // Distinguishing "explicitly no days" from "field absent" matters: the former is
        // a real (if useless) user configuration, the latter is a missing-field fallback.
        val json = Activity(id = 1, title = "X", schedule = null, repeatDays = emptySet()).toJson()

        assertEquals(emptySet<DayOfWeek>(), json.toActivity()?.repeatDays)
    }

    // ── Occurrence ────────────────────────────────────────────────────────────────

    @Test
    fun `a completed Occurrence round-trips exactly`() {
        val original = Occurrence(
            key = "1|2026-08-19T07:10",
            activityId = 1,
            title = "Hydrate & morning light",
            description = null,
            emoji = "💧",
            kind = ActivityKind.ROUTINE,
            type = com.knapsec.rhythm.core.model.ScheduleType.ANCHOR,
            category = ActivityCategory.HEALTH,
            priority = Priority.NORMAL,
            dueAt = Instant.ofEpochMilli(1_755_580_200_000),
            localDateTime = LocalDateTime.of(2026, 8, 19, 7, 10),
            status = OccurrenceStatus.DONE,
            quietPolicyApplied = QuietPolicy.DEFER,
            deliveredLate = true,
            snoozeCount = 2,
        )

        assertEquals(original, original.toJson().toOccurrence())
    }

    @Test
    fun `an Occurrence with interval index and total round-trips`() {
        val original = Occurrence(
            key = "2|2026-08-19T09:00",
            activityId = 2,
            title = "Hydration nudge",
            type = com.knapsec.rhythm.core.model.ScheduleType.INTERVAL,
            category = ActivityCategory.NUTRITION,
            priority = Priority.GENTLE,
            dueAt = Instant.EPOCH,
            localDateTime = LocalDateTime.of(2026, 8, 19, 9, 0),
            status = OccurrenceStatus.DONE,
            intervalIndex = 3,
            intervalTotal = 7,
        )

        val restored = original.toJson().toOccurrence()
        assertEquals(3, restored?.intervalIndex)
        assertEquals(7, restored?.intervalTotal)
    }

    @Test
    fun `an Occurrence JSON missing its key comes back null`() {
        val json = JSONObject().put("activityId", 1)
        assertNull(json.toOccurrence())
    }

    // ── AppSettings ───────────────────────────────────────────────────────────────

    @Test
    fun `AppSettings with non-default values round-trips exactly`() {
        val original = AppSettings(
            wakeTime = LocalTime.of(6, 15),
            sleepTime = LocalTime.of(22, 45),
            quietHours = QuietHours(enabled = false, start = LocalTime.of(23, 0), end = LocalTime.of(5, 0)),
            soundEnabled = false,
            soundTone = SoundTone.ZEN,
            vibrationEnabled = false,
            autoSnoozeMinutes = 15,
            maxReliabilityMode = false,
        )

        assertEquals(original, original.toJson().toAppSettings())
    }

    @Test
    fun `an empty settings object falls back to AppSettings defaults, not a crash`() {
        assertEquals(AppSettings(), JSONObject().toAppSettings())
    }

    @Test
    fun `a settings object missing only quietHours keeps every other field it does have`() {
        val json = AppSettings(wakeTime = LocalTime.of(5, 30)).toJson()
        json.remove("quietHours")

        val restored = json.toAppSettings()

        assertEquals(LocalTime.of(5, 30), restored.wakeTime)
        assertEquals(AppSettings().quietHours, restored.quietHours)
    }

    @Test
    fun `an out-of-range snooze minutes value is clamped rather than left invalid`() {
        val json = AppSettings().toJson().apply { put("autoSnoozeMinutes", 999) }
        assertTrue(json.toAppSettings().autoSnoozeMinutes <= 120)
    }

    @Test
    fun `an unparsable wakeTime falls back to the default instead of throwing past the whole import`() {
        val json = AppSettings(sleepTime = LocalTime.of(22, 45)).toJson().apply {
            put("wakeTime", "not-a-time")
        }

        val restored = json.toAppSettings()

        assertEquals(AppSettings().wakeTime, restored.wakeTime)
        assertEquals(LocalTime.of(22, 45), restored.sleepTime)
    }

    @Test
    fun `an unparsable quietHours start falls back to the default while keeping the rest of quietHours`() {
        val json = AppSettings().toJson()
        json.getJSONObject("quietHours").put("start", "garbage")

        val restored = json.toAppSettings()

        assertEquals(AppSettings().quietHours.start, restored.quietHours.start)
        assertEquals(AppSettings().quietHours.end, restored.quietHours.end)
    }
}
