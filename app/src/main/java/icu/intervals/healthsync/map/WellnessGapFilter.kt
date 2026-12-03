package icu.intervals.healthsync.map

import icu.intervals.healthsync.model.WellnessEntry
import org.json.JSONObject

/**
 * Filters an incoming [WellnessEntry] so fields already present on
 * intervals.icu are not overwritten by backfilled past-day data.
 *
 * `existing` is the server record for the same `id` as returned by
 * `GET /api/v1/athlete/0/wellness`. Fields whose server value is present,
 * not `-1`, and not "empty" per the field policy are dropped from the
 * returned entry. Returns null when nothing remains to upload.
 *
 * Values equal to 0 are treated as empty only where 0 is not a real reading
 * (resting HR, weight, …). `steps`, `hydrationVolume`, `kcalConsumed`,
 * `carbohydrates`, `protein`, and `fatTotal` can legitimately be zero.
 */
object WellnessGapFilter {

    private val FIELDS_ALLOWING_ZERO = setOf(
        "steps",
        "hydrationVolume",
        "kcalConsumed",
        "carbohydrates",
        "protein",
        "fatTotal",
    )

    fun filter(entry: WellnessEntry, existing: JSONObject?): WellnessEntry? {
        if (existing == null) return entry

        return WellnessEntry(
            id = entry.id,
            // Weight is a live measurement (latest weigh-in): a fresh Health
            // Connect reading supersedes the stored value, so it is carried
            // through even when intervals.icu already has a weight for the day.
            // Truly-missing fields are still backfilled through [keep].
            weight = entry.weight,
            restingHR = keep(entry.restingHR, "restingHR", existing),
            hrv = keep(entry.hrv, "hrv", existing),
            sleepSecs = keep(entry.sleepSecs, "sleepSecs", existing),
            avgSleepingHR = keep(entry.avgSleepingHR, "avgSleepingHR", existing),
            steps = keep(entry.steps, "steps", existing),
            spO2 = keep(entry.spO2, "spO2", existing),
            bodyFat = keep(entry.bodyFat, "bodyFat", existing),
            vo2max = keep(entry.vo2max, "vo2max", existing),
            systolic = keep(entry.systolic, "systolic", existing),
            diastolic = keep(entry.diastolic, "diastolic", existing),
            bloodGlucose = keep(entry.bloodGlucose, "bloodGlucose", existing),
            respiration = keep(entry.respiration, "respiration", existing),
            hydrationVolume = keep(entry.hydrationVolume, "hydrationVolume", existing),
            kcalConsumed = keep(entry.kcalConsumed, "kcalConsumed", existing),
            carbohydrates = keep(entry.carbohydrates, "carbohydrates", existing),
            protein = keep(entry.protein, "protein", existing),
            fatTotal = keep(entry.fatTotal, "fatTotal", existing),
        ).takeIf { it.hasData() }
    }

    private fun <T : Any> keep(
        value: T?,
        key: String,
        existing: JSONObject,
    ): T? =
        if (value == null || serverValueIsEmpty(existing.opt(key), key)) value else null

    private fun serverValueIsEmpty(value: Any?, key: String): Boolean =
        value == null ||
            value == JSONObject.NULL ||
            (value is Number && value.toDouble() == -1.0) ||
            (value is Number && value.toDouble() == 0.0 && key !in FIELDS_ALLOWING_ZERO)
}
