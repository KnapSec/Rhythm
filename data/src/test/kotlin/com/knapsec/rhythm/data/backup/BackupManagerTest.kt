package com.knapsec.rhythm.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.data.db.RhythmDatabase
import com.knapsec.rhythm.data.repository.ActivityRepository
import com.knapsec.rhythm.data.repository.GamificationRepository
import com.knapsec.rhythm.data.repository.OccurrenceRepository
import com.knapsec.rhythm.data.settings.SettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * The actual promise this feature makes: what you export is what comes back. Real Room
 * and a real DataStore-backed [SettingsRepository] — the same reasoning as
 * `OccurrenceDaoTest`'s own doc comment: a fake repository would not exercise the upsert
 * semantics an import actually depends on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupManagerTest {

    private lateinit var db: RhythmDatabase
    private lateinit var activities: ActivityRepository
    private lateinit var occurrences: OccurrenceRepository
    private lateinit var gamification: GamificationRepository
    private lateinit var settings: SettingsRepository
    private lateinit var manager: BackupManager
    private val clock: Clock = Clock.fixed(Instant.parse("2026-08-22T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            RhythmDatabase::class.java,
        ).allowMainThreadQueries().build()
        activities = ActivityRepository(db.activityDao())
        occurrences = OccurrenceRepository(db.occurrenceDao())
        gamification = GamificationRepository(db.badgeDao())
        settings = SettingsRepository(ApplicationProvider.getApplicationContext())
        manager = BackupManager(activities, occurrences, gamification, settings, clock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `everything exported comes back on import into a fresh database`() = runTest {
        val routine = Activity(
            id = 0,
            title = "Hydrate & morning light",
            schedule = Schedule.Fixed(LocalTime.of(7, 10)),
            category = ActivityCategory.HEALTH,
        )
        val id = activities.create(routine)
        val completed = Occurrence(
            key = "$id|2026-08-19T07:10",
            activityId = id,
            title = routine.title,
            type = ScheduleType.FIXED,
            category = ActivityCategory.HEALTH,
            priority = Priority.NORMAL,
            dueAt = Instant.parse("2026-08-19T07:10:00Z"),
            localDateTime = LocalDateTime.of(2026, 8, 19, 7, 10),
            status = OccurrenceStatus.DONE,
        )
        occurrences.upsertAll(listOf(completed), clock.instant())
        settings.update { it.copy(wakeTime = LocalTime.of(6, 30)) }

        val exported = ByteArrayOutputStream().also { manager.export(it) }

        // A second database stands in for "restoring onto a different/wiped phone."
        val freshDb = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            RhythmDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val freshActivities = ActivityRepository(freshDb.activityDao())
            val freshOccurrences = OccurrenceRepository(freshDb.occurrenceDao())
            val freshManager = BackupManager(
                freshActivities,
                freshOccurrences,
                GamificationRepository(freshDb.badgeDao()),
                settings,
                clock,
            )

            val summary = freshManager.import(ByteArrayInputStream(exported.toByteArray()))

            assertEquals(1, summary.activities)
            assertEquals(1, summary.completedOccurrences)
            assertEquals(routine.title, freshActivities.byId(id)?.title)
            assertEquals(OccurrenceStatus.DONE, freshOccurrences.byKey(completed.key)?.status)
            assertEquals(LocalTime.of(6, 30), settings.current().wakeTime)
        } finally {
            freshDb.close()
        }
    }

    @Test
    fun `import merges rather than replacing what is already on the phone`() = runTest {
        val keptId = activities.create(Activity(id = 0, title = "Already here", schedule = null))

        val backup = JsonBackupBuilder(clock).withActivity(id = 99, title = "From the backup").build()
        manager.import(ByteArrayInputStream(backup.toByteArray()))

        assertEquals("Already here", activities.byId(keptId)?.title)
        assertEquals("From the backup", activities.byId(99)?.title)
    }

    @Test
    fun `a file that is not JSON at all is rejected, not silently imported as empty`() = runTest {
        val result = runCatching { manager.import(ByteArrayInputStream("not json".toByteArray())) }
        assertTrue(result.exceptionOrNull() is BackupFormatException)
    }

    @Test
    fun `one corrupted activity row does not block the rest of the import`() = runTest {
        val backup = JsonBackupBuilder(clock)
            .withActivity(id = 1, title = "Good")
            .withRawActivityJson("""{"id":2}""") // no title — BackupJson.toActivity() rejects it
            .build()

        val summary = manager.import(ByteArrayInputStream(backup.toByteArray()))

        assertEquals(1, summary.activities)
        assertEquals("Good", activities.byId(1)?.title)
    }
}

/** A minimal hand-built backup JSON, for the malformed-input tests above. */
private class JsonBackupBuilder(private val clock: Clock) {
    private val activityObjects = mutableListOf<String>()

    fun withActivity(id: Long, title: String) = apply {
        val json = Activity(id = id, title = title, schedule = null).toJson()
        activityObjects += json.toString()
    }

    fun withRawActivityJson(json: String) = apply { activityObjects += json }

    fun build(): String =
        """{"schemaVersion":1,"exportedAtEpochMillis":${clock.millis()},""" +
            """"activities":[${activityObjects.joinToString(",")}]}"""
}
