package com.medreminder.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Plain inputs, so the engine has no Android or Room dependency and runs in JVM tests. */
data class ScheduleSpec(
    val kind: String,                 // daily | weekdays | every_n_days | cycle | prn
    val startDate: LocalDate,
    val endDate: LocalDate? = null,   // inclusive
    val intervalN: Int? = null,       // every_n_days
    val weekdaysMask: Int? = null,    // bit0 = Monday ... bit6 = Sunday
    val cycleOnDays: Int? = null,
    val cycleOffDays: Int? = null,
)

data class TimeSpec(val time: LocalTime, val amount: Double)

data class Occurrence(val at: Instant, val localDate: LocalDate, val amount: Double)

object ScheduleEngine {

    /**
     * Every dose slot in [from, to). Wall-clock times float with [zone]:
     * a time inside a spring-forward gap moves forward by the gap (02:30 -> 03:30);
     * a time inside a fall-back overlap uses the earlier offset, so it fires once.
     * (Both are java.time's ZonedDateTime.of rules.)
     */
    fun occurrences(spec: ScheduleSpec, times: List<TimeSpec>, from: Instant, to: Instant, zone: ZoneId): List<Occurrence> {
        if (spec.kind == "prn" || times.isEmpty() || !to.isAfter(from)) return emptyList()
        val out = mutableListOf<Occurrence>()
        // One day of slack on each side so slots near midnight in odd offsets are not lost.
        var date = maxOf(from.atZone(zone).toLocalDate().minusDays(1), spec.startDate)
        val lastDate = to.atZone(zone).toLocalDate().plusDays(1).let { d -> spec.endDate?.let { minOf(it, d) } ?: d }
        while (!date.isAfter(lastDate)) {
            if (matches(spec, date)) {
                for (t in times.sortedBy { it.time }) {
                    val at = ZonedDateTime.of(date, t.time, zone).toInstant()
                    if (!at.isBefore(from) && at.isBefore(to)) out += Occurrence(at, date, t.amount)
                }
            }
            date = date.plusDays(1)
        }
        return out.sortedBy { it.at }
    }

    fun matches(spec: ScheduleSpec, date: LocalDate): Boolean {
        if (date.isBefore(spec.startDate)) return false
        if (spec.endDate != null && date.isAfter(spec.endDate)) return false
        val days = ChronoUnit.DAYS.between(spec.startDate, date)
        return when (spec.kind) {
            "daily" -> true
            "weekdays" -> spec.weekdaysMask?.let { mask -> mask and (1 shl (date.dayOfWeek.value - 1)) != 0 } ?: false
            "every_n_days" -> spec.intervalN?.let { n -> days % n == 0L } ?: false
            "cycle" -> {
                val on = spec.cycleOnDays ?: return false
                val off = spec.cycleOffDays ?: return false
                days % (on + off) < on
            }
            else -> false // every_n_hours / weeks / months: later milestone
        }
    }
}
