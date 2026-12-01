package icu.intervals.healthsync.hc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestingHrOfDayTest {

    @Test
    fun picksMinimumOfDaysRecords() {
        assertEquals(49L, RestingHrOfDay.lowest(listOf(49L, 58L, 52L)))
    }

    @Test
    fun singleRecordIsSelected() {
        assertEquals(50L, RestingHrOfDay.lowest(listOf(50L)))
    }

    @Test
    fun emptyReturnsNull() {
        assertNull(RestingHrOfDay.lowest(emptyList()))
    }

    @Test
    fun nonPositiveValuesIgnored() {
        assertEquals(49L, RestingHrOfDay.lowest(listOf(49L, 0L, -1L)))
        assertNull(RestingHrOfDay.lowest(listOf(0L, -5L)))
    }
}
