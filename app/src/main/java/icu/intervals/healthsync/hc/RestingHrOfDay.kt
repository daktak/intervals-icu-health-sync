package icu.intervals.healthsync.hc

/**
 * Returns the lowest positive BPM among [values], or null when none are present.
 *
 * Resting Heart Rate is special among instantaneous Health Connect metrics:
 * providers can write several `RestingHeartRateRecord`s for one day (e.g. a
 * morning rolling minimum plus a later daytime/average value). Taking the day's
 * minimum keeps the morning value for completed past days instead of letting a
 * later daytime entry overwrite it.
 */
object RestingHrOfDay {
    fun lowest(values: Iterable<Long>): Long? =
        values.filter { it > 0 }.minOrNull()
}
