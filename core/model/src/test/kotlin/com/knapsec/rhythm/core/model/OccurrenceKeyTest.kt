package com.knapsec.rhythm.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class OccurrenceKeyTest {

    @Test
    fun ofAndActivityIdOfRoundTripTheActivityId() {
        val key = OccurrenceKey.of(42, LocalDateTime.of(2026, 8, 19, 7, 10))
        assertEquals(42L, OccurrenceKey.activityIdOf(key))
    }

    @Test
    fun ofAndLocalDateTimeOfRoundTripTheLocalDueMoment() {
        val dueAt = LocalDateTime.of(2026, 8, 19, 7, 10)
        val key = OccurrenceKey.of(42, dueAt)
        assertEquals(dueAt, OccurrenceKey.localDateTimeOf(key))
    }

    @Test
    fun activityIdOfReturnsNullForAMalformedKey() {
        assertNull(OccurrenceKey.activityIdOf("not-a-key"))
    }

    @Test
    fun localDateTimeOfReturnsNullForAMalformedKey() {
        assertNull(OccurrenceKey.localDateTimeOf("42|not-a-timestamp"))
    }

    @Test
    fun localDateTimeOfReturnsNullWhenThereIsNoSeparatorAtAll() {
        assertNull(OccurrenceKey.localDateTimeOf("42"))
    }
}
