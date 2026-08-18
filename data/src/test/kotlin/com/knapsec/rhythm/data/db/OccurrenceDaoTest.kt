package com.knapsec.rhythm.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real Room, real SQL, real in-memory SQLite — this is what actually caught (would have
 * caught) the quiet-hours coalescing regression: `pendingDeferredOnDate` is the entire
 * database contract `Notifier.notifyDeferredGroup` relies on to know which occurrences
 * belong in one catch-up notification. A test that mocks the DAO would not exercise the
 * SQL at all and would have missed exactly the kind of WHERE-clause typo this guards
 * against.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35]) // No API 36 Robolectric shadow exists yet — see libs.versions.toml.
class OccurrenceDaoTest {

    private lateinit var db: RhythmDatabase
    private lateinit var dao: OccurrenceDao

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            RhythmDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.occurrenceDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun `only PENDING DEFER occurrences on the target date come back`() = runTest {
        dao.upsertAll(
            listOf(
                // The one that should actually match.
                occurrence(key = "match", date = "2026-08-19", status = "PENDING", quiet = "DEFER"),
                // Wrong status: already handled, must not resurrect into the group.
                occurrence(key = "done", date = "2026-08-19", status = "DONE", quiet = "DEFER"),
                // Wrong policy: not a deferral at all.
                occurrence(key = "not-deferred", date = "2026-08-19", status = "PENDING", quiet = null),
                occurrence(key = "suppressed", date = "2026-08-19", status = "PENDING", quiet = "SUPPRESS"),
                // Right policy and status, wrong date: belongs to a different morning's group.
                occurrence(key = "other-day", date = "2026-08-20", status = "PENDING", quiet = "DEFER"),
            ),
        )

        val result = dao.pendingDeferredOnDate("2026-08-19")

        assertEquals(listOf("match"), result.map { it.occurrenceKey })
    }

    @Test
    fun `results are ordered by due time then activity id`() = runTest {
        dao.upsertAll(
            listOf(
                occurrence(key = "2|later", activityId = 2, date = "2026-08-19", dueEpochMillis = 2_000, status = "PENDING", quiet = "DEFER"),
                occurrence(key = "1|earlier-a", activityId = 1, date = "2026-08-19", dueEpochMillis = 1_000, status = "PENDING", quiet = "DEFER"),
                occurrence(key = "5|earlier-b", activityId = 5, date = "2026-08-19", dueEpochMillis = 1_000, status = "PENDING", quiet = "DEFER"),
            ),
        )

        val result = dao.pendingDeferredOnDate("2026-08-19")

        assertEquals(listOf("1|earlier-a", "5|earlier-b", "2|later"), result.map { it.occurrenceKey })
    }

    @Test
    fun `no matches returns an empty list, not null or a crash`() = runTest {
        assertEquals(emptyList<OccurrenceEntity>(), dao.pendingDeferredOnDate("2026-08-19"))
    }

    private fun occurrence(
        key: String,
        activityId: Long = 1,
        date: String,
        dueEpochMillis: Long = 0,
        status: String,
        quiet: String?,
    ) = OccurrenceEntity(
        occurrenceKey = key,
        activityId = activityId,
        title = "Test",
        description = null,
        type = "FIXED",
        category = "GENERAL",
        priority = "NORMAL",
        dueAtEpochMillis = dueEpochMillis,
        localDateTime = "${date}T08:00:00",
        localDate = date,
        endsAtEpochMillis = null,
        status = status,
        intervalIndex = null,
        intervalTotal = null,
        quietPolicyApplied = quiet,
    )
}
