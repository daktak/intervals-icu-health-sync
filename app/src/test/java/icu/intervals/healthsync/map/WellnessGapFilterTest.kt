package icu.intervals.healthsync.map

import icu.intervals.healthsync.model.WellnessEntry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

        // Weight is a live measurement, so a fresh reading supersedes the stored
        // value; the other fields already present on the server are still skipped.
        assertNotNull(result)
        assertEquals(70.0, result!!.weight!!, 0.0)
        assertNull(result.restingHR)
        assertNull(result.steps)
        assertNull(result.hydrationVolume)
        assertNull(result.kcalConsumed)
    }

    @Test
    fun freshWeightSupersedesStoredValue() {
        val existing = JSONObject().apply {
            put("weight", 70.0)
        }

        val freshEntry = WellnessEntry(
            id = "2026-10-07",
            weight = 68.5,
        )

        val result = WellnessGapFilter.filter(freshEntry, existing)

        // A fresh weigh-in must not be blocked by a weight already stored.
        assertNotNull(result)
        assertEquals(68.5, result!!.weight!!, 0.0)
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
        val entry = WellnessEntry(
            id = "2026-10-07",
            restingHR = 58L,
            steps = 4_000L,
            hydrationVolume = 0.0,
            kcalConsumed = 0,
        )

        val existing = JSONObject().apply {
            put("restingHR", 58)
            put("steps", 4_000)
            put("hydrationVolume", 0.0)
            put("kcalConsumed", 0)
        }

        assertNull(WellnessGapFilter.filter(entry, existing))
    }

    @Test
    fun carriedWeightDoesNotOverwriteStoredValue() {
        val existing = JSONObject().apply {
            put("weight", 70.0)
        }
        val carried = WellnessEntry(id = "2026-10-07", weight = 69.0, weightMeasured = false)

        assertNull(WellnessGapFilter.filter(carried, existing))
    }

    @Test
    fun carriedWeightFillsMissingServerValue() {
        val existing = JSONObject().apply {
            put("weight", JSONObject.NULL)
        }
        val carried = WellnessEntry(id = "2026-10-07", weight = 69.0, weightMeasured = false)

        val result = WellnessGapFilter.filter(carried, existing)

        assertNotNull(result)
        assertEquals(69.0, result!!.weight!!, 0.0)
    }

    @Test
    fun correctionReplacesLowerStaleTotal() {
        val entry = WellnessEntry(id = "2026-10-07", kcalConsumed = 800)
        val existing = JSONObject().apply {
            put("kcalConsumed", 579)
        }

        val result = WellnessGapFilter.filter(entry, existing, correction = true)

        assertNotNull(result)
        assertEquals(800, result!!.kcalConsumed!!)
    }

    @Test
    fun correctionKeepsHigherServerTotal() {
        val entry = WellnessEntry(id = "2026-10-07", kcalConsumed = 800)
        val existing = JSONObject().apply {
            put("kcalConsumed", 900)
        }

        assertNull(WellnessGapFilter.filter(entry, existing, correction = true))
    }

    @Test
    fun correctionReplacesAllowedZero() {
        val entry = WellnessEntry(id = "2026-10-07", kcalConsumed = 800)
        val existing = JSONObject().apply {
            put("kcalConsumed", 0)
        }

        val result = WellnessGapFilter.filter(entry, existing, correction = true)

        assertNotNull(result)
        assertEquals(800, result!!.kcalConsumed!!)
    }

    @Test
    fun correctionDoesNotOverwriteNonTotalFields() {
        val entry = WellnessEntry(id = "2026-10-07", restingHR = 58L)
        val existing = JSONObject().apply {
            put("restingHR", 50)
        }

        assertNull(WellnessGapFilter.filter(entry, existing, correction = true))
    }

    @Test
    fun withoutCorrectionLowerStaleTotalIsKept() {
        val entry = WellnessEntry(id = "2026-10-07", kcalConsumed = 800)
        val existing = JSONObject().apply {
            put("kcalConsumed", 579)
        }

        assertNull(WellnessGapFilter.filter(entry, existing))
    }
}
