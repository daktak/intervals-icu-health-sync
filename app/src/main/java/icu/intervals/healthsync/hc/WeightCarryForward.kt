package icu.intervals.healthsync.hc

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Carries the most recent weigh-in forward onto later days.
 *
 * Health Connect stores a `WeightRecord` only on the day of an actual
 * weigh-in, unlike the Google Fit UI which keeps showing the last known weight.
 * Seeding each day with the latest weigh-in keeps intervals.icu's weight line
 * populated, while [CarriedWeight.measured] lets the upload layer distinguish a
 * real measurement (authoritative) from a carried-forward value (fill gaps
 * only, never overwrite a stored weight).
 */
object WeightCarryForward {

    data class CarriedWeight(val kg: Double, val measured: Boolean)

    fun resolve(
        weighIns: Collection<Pair<Instant, Double>>,
        dates: Collection<LocalDate>,
        zone: ZoneId,
    ): Map<LocalDate, CarriedWeight> {
        if (dates.isEmpty() || weighIns.isEmpty()) return emptyMap()

        val sorted = weighIns.sortedBy { it.first }
        val result = HashMap<LocalDate, CarriedWeight>()
        var index = 0
        var latest: Pair<Instant, Double>? = null

        for (date in dates.sorted()) {
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
            while (index < sorted.size && sorted[index].first.isBefore(dayEnd)) {
                latest = sorted[index]
                index++
            }
            val current = latest ?: continue
            result[date] = CarriedWeight(
                kg = current.second,
                measured = current.first.atZone(zone).toLocalDate() == date,
            )
        }
        return result
    }
}
