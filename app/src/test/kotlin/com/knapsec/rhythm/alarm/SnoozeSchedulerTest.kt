package com.knapsec.rhythm.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.data.db.RhythmDatabase
import com.knapsec.rhythm.data.repository.AlarmRepository
import com.knapsec.rhythm.data.repository.OccurrenceRepository
import com.knapsec.rhythm.data.settings.SettingsRepository
import com.knapsec.rhythm.notification.Notifier
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Exercises `SnoozeScheduler.arm()` through real repositories against a real in-memory
 * Room DB and a real (Robolectric-shadowed) `AlarmManager` — this is the actual call
 * path a stale Snooze action intent takes, not a description of it. A test that mocked
 * `AlarmScheduler` would not prove the cap actually stops an alarm from being armed.
 */
@RunWith(RobolectricTestRunner::class)
// sdk: no API 36 Robolectric shadow exists yet — see libs.versions.toml.
// application: a plain Application, not RhythmApp — this test builds every collaborator
// by hand and never touches AppContainer, but Robolectric still instantiates whatever
// android:name the manifest declares and runs its onCreate(), which would otherwise
// kick off RhythmApp's own WorkManager scheduling (Watchdog.ensureScheduled()) and fail
// with "WorkManager is not initialized" — unrelated to anything this test exercises.
@Config(sdk = [35], application = android.app.Application::class)
class SnoozeSchedulerTest {
    private lateinit var db: RhythmDatabase
    private lateinit var alarms: AlarmRepository
    private lateinit var occurrences: OccurrenceRepository
    private lateinit var settings: SettingsRepository
    private lateinit var alarmScheduler: AlarmScheduler
    private lateinit var snoozeScheduler: SnoozeScheduler
    private lateinit var shadowAlarmManager: org.robolectric.shadows.ShadowAlarmManager

    private val clock = Clock.fixed(Instant.parse("2026-08-19T08:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room
            .inMemoryDatabaseBuilder(context, RhythmDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        alarms = AlarmRepository(db.alarmDao())
        occurrences = OccurrenceRepository(db.occurrenceDao())
        settings = SettingsRepository(context)
        alarmScheduler = AlarmScheduler(context)
        val notifier = Notifier(context)
        snoozeScheduler = SnoozeScheduler(clock, alarms, occurrences, settings, alarmScheduler, notifier)

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        shadowAlarmManager = shadowOf(alarmManager)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `below the cap, a snooze arms a real alarm`() = runTest {
        seedOccurrence(key = "1|k", snoozeCount = 1)

        snoozeScheduler.arm("1|k", clock.instant().plusSeconds(600))

        assertEquals(
            "expected exactly one alarm scheduled with the OS",
            1,
            shadowAlarmManager.scheduledAlarms.size,
        )
        assertNotNull("expected a recorded armed-alarm row", alarms.byOccurrence("1|k"))
    }

    @Test
    fun `at the cap, SnoozeScheduler refuses to arm and re-notifies instead`() = runTest {
        seedOccurrence(key = "1|k", snoozeCount = AlarmScheduler.MAX_SNOOZES)

        snoozeScheduler.arm("1|k", clock.instant().plusSeconds(600))

        assertEquals(
            "the cap must stop a new alarm from being armed at all — this is the whole fix",
            0,
            shadowAlarmManager.scheduledAlarms.size,
        )

        val notificationManager = shadowOf(
            ApplicationProvider
                .getApplicationContext<android.content.Context>()
                .getSystemService(NotificationManager::class.java),
        )
        assertEquals(
            "a stale snooze past the cap should re-notify instead of silently doing nothing",
            1,
            notificationManager.size(),
        )
    }

    private suspend fun seedOccurrence(key: String, snoozeCount: Int) {
        occurrences.upsertAll(
            listOf(
                Occurrence(
                    key = key,
                    activityId = 1,
                    title = "Test reminder",
                    type = ScheduleType.FIXED,
                    category = ActivityCategory.GENERAL,
                    priority = Priority.NORMAL,
                    dueAt = clock.instant(),
                    localDateTime = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC),
                    kind = ActivityKind.ROUTINE,
                    snoozeCount = snoozeCount,
                ),
            ),
            clock.instant(),
        )
    }
}
