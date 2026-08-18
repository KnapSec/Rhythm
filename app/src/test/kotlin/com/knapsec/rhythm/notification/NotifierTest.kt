package com.knapsec.rhythm.notification

import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.knapsec.rhythm.alarm.AlarmScheduler
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNotificationManager
import java.time.Instant
import java.time.LocalDateTime

/**
 * Regression tests for the snooze cap (Notifier stops offering the Snooze action once
 * `AlarmScheduler.MAX_SNOOZES` is reached) and for quiet-hours coalescing
 * (`notifyDeferredGroup` posts one notification, not one per occurrence).
 *
 * Real `NotificationManager`, via Robolectric's shadow — inspecting the actual posted
 * `Notification` object (its actions, its subtext) is what a superficial test that only
 * checks "notify() didn't throw" would miss entirely.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35]) // No API 36 Robolectric shadow exists yet — see libs.versions.toml.
class NotifierTest {

    private lateinit var notifier: Notifier
    private lateinit var shadowManager: ShadowNotificationManager
    private val settings = AppSettings()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        notifier = Notifier(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowManager = shadowOf(manager)
    }

    // ── snooze cap ──────────────────────────────────────────────────────────────

    @Test
    fun `snooze action is offered below the cap`() {
        notifier.notify(occurrence(snoozeCount = 0), settings)

        assertTrue("expected a Snooze action", snoozeActionPresent(onlyNotification()))
    }

    @Test
    fun `snooze action disappears once the cap is reached`() {
        notifier.notify(occurrence(snoozeCount = AlarmScheduler.MAX_SNOOZES), settings)

        assertTrue(
            "Snooze action must not be offered at the cap — this is the whole fix",
            !snoozeActionPresent(onlyNotification()),
        )
    }

    @Test
    fun `the last available snooze gets escalated copy`() {
        notifier.notify(occurrence(snoozeCount = AlarmScheduler.MAX_SNOOZES - 1), settings)

        val posted = onlyNotification()
        assertTrue("Snooze should still be offered one before the cap", snoozeActionPresent(posted))
        assertEquals("Last snooze", subText(posted))
    }

    @Test
    fun `late overrides the last-snooze subtext when both are true`() {
        notifier.notify(
            occurrence(snoozeCount = AlarmScheduler.MAX_SNOOZES - 1),
            settings,
            isLate = true,
        )

        assertEquals("Late", subText(onlyNotification()))
    }

    // ── quiet-hours coalescing ──────────────────────────────────────────────────

    @Test
    fun `an empty group posts nothing`() {
        notifier.notifyDeferredGroup(emptyList(), settings)

        assertEquals(0, shadowManager.size())
    }

    @Test
    fun `a deferred group posts exactly one notification regardless of its size`() {
        notifier.notifyDeferredGroup(
            listOf(occurrence(key = "a"), occurrence(key = "b"), occurrence(key = "c")),
            settings,
        )

        assertEquals(1, shadowManager.size())
    }

    @Test
    fun `re-notifying the same resume date replaces rather than duplicates`() {
        notifier.notifyDeferredGroup(listOf(occurrence(key = "a")), settings)
        // Simulates a second alarm in the same group firing moments later and seeing an
        // updated pending set — the exact scenario that makes this idempotent in
        // production, where several alarms for one group can fire near-simultaneously.
        notifier.notifyDeferredGroup(listOf(occurrence(key = "a"), occurrence(key = "b")), settings)

        assertEquals(
            "the second call must update the first notification, not add a second one",
            1,
            shadowManager.size(),
        )
    }

    // ── helpers ─────────────────────────────────────────────────────────────────

    private fun onlyNotification(): Notification {
        val all = shadowManager.allNotifications
        assertEquals("expected exactly one notification to have been posted", 1, all.size)
        return all.single()
    }

    private fun snoozeActionPresent(notification: Notification): Boolean =
        notification.actions.orEmpty().any { it.title == "Snooze" }

    private fun subText(notification: Notification): String? =
        notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

    private fun occurrence(
        key: String = "1|2026-08-19T08:00",
        snoozeCount: Int = 0,
        quietPolicyApplied: QuietPolicy? = null,
    ) = Occurrence(
        key = key,
        activityId = 1,
        title = "Test reminder",
        type = ScheduleType.FIXED,
        category = ActivityCategory.GENERAL,
        priority = Priority.NORMAL,
        dueAt = Instant.parse("2026-08-19T08:00:00Z"),
        localDateTime = LocalDateTime.parse("2026-08-19T08:00:00"),
        kind = ActivityKind.ROUTINE,
        quietPolicyApplied = quietPolicyApplied,
        snoozeCount = snoozeCount,
    )
}
