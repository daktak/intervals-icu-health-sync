package icu.intervals.healthsync.map

import icu.intervals.healthsync.model.WellnessEntry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WellnessGapFilterTest {

    private val entry = WellnessEntry(
        id = "2026-10-07",
        weight = 70.0,
        restingHR = 58L,
        steps = 4_000L,
        hydrationVolume = 0.0,
        kcalConsumed = 0,
    )

    @Test
    fun fillsEverythingWhenNoExistingRecord() {
        val result = WellnessGapFilter.filter(entry, null)

        assertTrue(result != null)
        assertEquals(70.0, result!!.weight!!, 0.0)
        assertEquals(58L, result.restingHR!!)
        assertEquals(4_000L, result.steps!!)
    }

    @Test
    fun skipsPresentNonZeroServerFields() {
        val existing = JSONObject().apply {
            put("weight", 70.0)
            put("restingHR", 49)
            put("steps", 4_000)
            put("hydrationVolume", 1.0)
            put("kcalConsumed", 2_000)
        }

        val result = WellnessGapFilter.filter(entry, existing)

        // Every field already present on the server, so nothing to upload.
        assertNull(result)
    }

    @Test
    fun missingOrNullServerFieldsAreFilled() {
        val existing = JSONObject().apply {
            put("weight", JSONObject.NULL)
        }

        val result = WellnessGapFilter.filter(entry, existing)

        assertTrue(result != null)
        // weight missing on the server → filled from the backfill.
        assertEquals(70.0, result!!.weight!!, 0.0)
        assertEquals(58L, result.restingHR!!)
        assertEquals(4_000L, result.steps!!)
    }

    @Test
    fun minusOneIsTreatedAsEmpty() {
        val existing = JSONObject().apply {
            put("restingHR", -1)
        }

        val result = WellnessGapFilter.filter(entry, existing)

        assertTrue(result != null)
        assertEquals(58L, result!!.restingHR!!)
    }

    @Test
    fun legitimateZerosOnServerArePreserved() {
        // 0 is a real reading for these fields, so the backfill must not
        // overwrite it.
        val existing = JSONObject().apply {
            put("steps", 0)
            put("hydrationVolume", 0.0)
            put("kcalConsumed", 0)
        }

        val result = WellnessGapFilter.filter(entry, existing)

        assertTrue(result != null)
        assertNull(result!!.steps)
        assertNull(result.hydrationVolume)
        assertNull(result.kcalConsumed)
        assertEquals(70.0, result.weight!!, 0.0)
        assertEquals(58L, result.restingHR!!)
    }

    @Test
    fun zeroRestingHrIsTreatedAsEmpty() {
        val existing = JSONObject().apply {
            put("restingHR", 0)
        }

        val result = WellnessGapFilter.filter(entry, existing)

        assertTrue(result != null)
        assertEquals(58L, result!!.restingHR!!)
    }

    @Test
    fun nothingRemainingReturnsNull() {
        val existing = JSONObject().apply {
            put("weight", 70.0)
            put("restingHR", 58)
            put("steps", 4_000)
            put("hydrationVolume", 0.0)
            put("kcalConsumed", 0)
        }

        assertNull(WellnessGapFilter.filter(entry, existing))
    }
}
