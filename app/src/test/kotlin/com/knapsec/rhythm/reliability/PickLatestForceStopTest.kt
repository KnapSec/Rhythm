package com.knapsec.rhythm.reliability

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * Plain JUnit — no Robolectric, no Android runtime — because [pickLatestForceStop] is
 * pure on purpose: [ApplicationExitInfo] has no public constructor, so this is the only
 * part of force-stop detection that can be tested at all without a real device.
 */
class PickLatestForceStopTest {

    @Test
    fun `no records returns null`() {
        assertNull(pickLatestForceStop(emptyList()))
    }

    @Test
    fun `records with no matching reason return null`() {
        val records = listOf(
            ExitRecord(ApplicationExitInfo.REASON_CRASH, 1_000, "crash"),
            ExitRecord(ApplicationExitInfo.REASON_ANR, 2_000, "anr"),
        )

        assertNull(pickLatestForceStop(records))
    }

    @Test
    fun `a single matching record is returned`() {
        val result = pickLatestForceStop(
            listOf(ExitRecord(ApplicationExitInfo.REASON_USER_REQUESTED, 5_000, "force stop")),
        )

        assertEquals(Instant.ofEpochMilli(5_000), result?.at)
        assertEquals("force stop", result?.description)
    }

    @Test
    fun `the most recent matching record wins, ignoring non-matching ones in between`() {
        val records = listOf(
            ExitRecord(ApplicationExitInfo.REASON_USER_REQUESTED, 1_000, "oldest force stop"),
            ExitRecord(ApplicationExitInfo.REASON_CRASH, 9_000, "a much later crash — must be ignored"),
            ExitRecord(ApplicationExitInfo.REASON_USER_REQUESTED, 4_000, "latest force stop"),
        )

        val result = pickLatestForceStop(records)

        assertEquals(Instant.ofEpochMilli(4_000), result?.at)
        assertEquals("latest force stop", result?.description)
    }
}
