package icu.intervals.healthsync.hc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeightCarryForwardTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val dates = listOf(
        LocalDate.of(2026, 10, 6),
        LocalDate.of(2026, 10, 7),
        LocalDate.of(2026, 10, 8),
    )

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(date.atTime(hour, minute), zone).toInstant()

    @Test
    fun weighInBeforeWindowIsCarriedForward() {
        val result = WeightCarryForward.resolve(
            listOf(at(LocalDate.of(2026, 10, 4), 8) to 70.0),
            dates,
            zone,
        )

        assertEquals(3, result.size)
        for (date in dates) {
            assertEquals(70.0, result.getValue(date).kg, 0.0)
            assertFalse(result.getValue(date).measured)
        }
    }

    @Test
    fun newerWeighInSwitchesOverOnFollowingDay() {
        val result = WeightCarryForward.resolve(
            listOf(
                at(LocalDate.of(2026, 10, 4), 8) to 70.0,
                at(LocalDate.of(2026, 10, 7), 8) to 69.0,
            ),
            dates,
            zone,
        )

        assertEquals(70.0, result.getValue(LocalDate.of(2026, 10, 6)).kg, 0.0)
        assertFalse(result.getValue(LocalDate.of(2026, 10, 6)).measured)

        assertEquals(69.0, result.getValue(LocalDate.of(2026, 10, 7)).kg, 0.0)
        assertTrue(result.getValue(LocalDate.of(2026, 10, 7)).measured)

        assertEquals(69.0, result.getValue(LocalDate.of(2026, 10, 8)).kg, 0.0)
        assertFalse(result.getValue(LocalDate.of(2026, 10, 8)).measured)
    }

    @Test
    fun noWeighInsReturnsNothing() {
        assertTrue(WeightCarryForward.resolve(emptyList(), dates, zone).isEmpty())
    }

    @Test
    fun emptyDatesReturnsNothing() {
        val result = WeightCarryForward.resolve(
            listOf(at(LocalDate.of(2026, 10, 4), 8) to 70.0),
            emptyList(),
            zone,
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun lateEveningWeighInBelongsToItsLocalDay() {
        val result = WeightCarryForward.resolve(
            listOf(at(LocalDate.of(2026, 10, 6), 23, 30) to 71.0),
            dates,
            zone,
        )

        assertEquals(71.0, result.getValue(LocalDate.of(2026, 10, 6)).kg, 0.0)
        assertTrue(result.getValue(LocalDate.of(2026, 10, 6)).measured)
        assertFalse(result.getValue(LocalDate.of(2026, 10, 7)).measured)
        assertEquals(71.0, result.getValue(LocalDate.of(2026, 10, 7)).kg, 0.0)
    }

    @Test
    fun weighInOnFirstRequestedDayIsMeasured() {
        val result = WeightCarryForward.resolve(
            listOf(at(dates.first(), 7) to 68.5),
            dates,
            zone,
        )

        assertTrue(result.getValue(dates.first()).measured)
        assertFalse(result.getValue(dates[1]).measured)
    }

    @Test
    fun noEntryForDateBeforeFirstWeighIn() {
        val result = WeightCarryForward.resolve(
            listOf(at(LocalDate.of(2026, 10, 7), 8) to 70.0),
            dates,
            zone,
        )

        assertNull(result[LocalDate.of(2026, 10, 6)])
        assertEquals(70.0, result.getValue(LocalDate.of(2026, 10, 7)).kg, 0.0)
    }
}
