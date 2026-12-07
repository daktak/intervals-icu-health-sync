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
 *
 * With [correction] set (recent days that are still being written by Health
 * Connect), monotonically growing daily totals are allowed to replace a
 * smaller stored value: late-arriving nutrition/steps/sleep records can only
 * increase a completed day's total, so a larger Health Connect value means the
 * server value is stale. A smaller value is kept, since it may be a partial
 * morning read or a manual entry.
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

    private val CORRECTABLE_TOTALS = setOf(
        "sleepSecs",
        "steps",
        "hydrationVolume",
        "kcalConsumed",
        "carbohydrates",
        "protein",
        "fatTotal",
    )

    fun filter(
        entry: WellnessEntry,
        existing: JSONObject?,
        correction: Boolean = false,
    ): WellnessEntry? {
        if (existing == null) return entry

        return WellnessEntry(
            id = entry.id,
            // Weight is a live measurement (latest weigh-in): a fresh Health
            // Connect reading supersedes the stored value, so it is carried
            // through even when intervals.icu already has a weight for the day.
            // Carried-forward weights (no weigh-in that day) only fill a
            // missing value. Truly-missing fields are still backfilled.
            weight = if (entry.weightMeasured) {
                entry.weight
            } else {
                keep(entry.weight, "weight", existing)
            },
            restingHR = keep(entry.restingHR, "restingHR", existing),
            hrv = keep(entry.hrv, "hrv", existing),
            sleepSecs = keepOrCorrect(entry.sleepSecs, "sleepSecs", existing, correction),
            avgSleepingHR = keep(entry.avgSleepingHR, "avgSleepingHR", existing),
            steps = keepOrCorrect(entry.steps, "steps", existing, correction),
            spO2 = keep(entry.spO2, "spO2", existing),
            bodyFat = keep(entry.bodyFat, "bodyFat", existing),
            vo2max = keep(entry.vo2max, "vo2max", existing),
            systolic = keep(entry.systolic, "systolic", existing),
            diastolic = keep(entry.diastolic, "diastolic", existing),
            bloodGlucose = keep(entry.bloodGlucose, "bloodGlucose", existing),
            respiration = keep(entry.respiration, "respiration", existing),
            hydrationVolume = keepOrCorrect(entry.hydrationVolume, "hydrationVolume", existing, correction),
            kcalConsumed = keepOrCorrect(entry.kcalConsumed, "kcalConsumed", existing, correction),
            carbohydrates = keepOrCorrect(entry.carbohydrates, "carbohydrates", existing, correction),
            protein = keepOrCorrect(entry.protein, "protein", existing, correction),
            fatTotal = keepOrCorrect(entry.fatTotal, "fatTotal", existing, correction),
        ).takeIf { it.hasData() }
    }

    private fun <T : Any> keep(
        value: T?,
        key: String,
        existing: JSONObject,
    ): T? =
        if (value == null || serverValueIsEmpty(existing.opt(key), key)) value else null

    private fun <T : Any> keepOrCorrect(
        value: T?,
        key: String,
        existing: JSONObject,
        correction: Boolean,
    ): T? {
        if (value == null) return null
        if (!correction || key !in CORRECTABLE_TOTALS) return keep(value, key, existing)

        val server = existing.opt(key)
        if (serverValueIsEmpty(server, key)) return value

        val serverNumber = (server as? Number)?.toDouble() ?: return null
        val incomingNumber = (value as? Number)?.toDouble() ?: return null
        return if (incomingNumber > serverNumber) value else null
    }

    private fun serverValueIsEmpty(value: Any?, key: String): Boolean =
        value == null ||
            value == JSONObject.NULL ||
            (value is Number && value.toDouble() == -1.0) ||
            (value is Number && value.toDouble() == 0.0 && key !in FIELDS_ALLOWING_ZERO)
}
