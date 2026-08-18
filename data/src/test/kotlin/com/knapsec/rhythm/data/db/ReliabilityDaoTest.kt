package com.knapsec.rhythm.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `lastEventMillis` is what keeps force-stop detection from writing a duplicate log
 * entry every time `ScheduleSyncer.sync()` runs (which is constantly) for the same
 * historical event. Get the MAX(...) or the event-name filter wrong and either nothing
 * is ever deduped (log spam) or a genuinely new event never gets recorded — a real
 * in-memory DB is what actually exercises the SQL, not a description of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReliabilityDaoTest {

    private lateinit var db: RhythmDatabase
    private lateinit var dao: ReliabilityDao

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            RhythmDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.reliabilityDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun `no prior entries for the event returns null`() = runTest {
        assertNull(dao.lastEventMillis("FORCE_STOP_DETECTED"))
    }

    @Test
    fun `returns the MAX scheduledFor across multiple entries for the same event`() = runTest {
        dao.record(entry(event = "FORCE_STOP_DETECTED", scheduledFor = 1_000, recordedAt = 1_100))
        dao.record(entry(event = "FORCE_STOP_DETECTED", scheduledFor = 5_000, recordedAt = 5_100))
        dao.record(entry(event = "FORCE_STOP_DETECTED", scheduledFor = 3_000, recordedAt = 3_100))

        assertEquals(5_000L, dao.lastEventMillis("FORCE_STOP_DETECTED"))
    }

    @Test
    fun `an entry for a different event is never mistaken for this one`() = runTest {
        dao.record(entry(event = "MISSED", scheduledFor = 9_999, recordedAt = 9_999))

        assertNull(dao.lastEventMillis("FORCE_STOP_DETECTED"))
    }

    private fun entry(event: String, scheduledFor: Long, recordedAt: Long) = ReliabilityLogEntity(
        occurrenceKey = null,
        event = event,
        method = null,
        scheduledForEpochMillis = scheduledFor,
        firedAtEpochMillis = null,
        driftMillis = null,
        detail = null,
        recordedAtEpochMillis = recordedAt,
    )
}
