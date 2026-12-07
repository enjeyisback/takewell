package com.medreminder.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Plain inputs, so the engine has no Android or Room dependency and runs in JVM tests. */
data class ScheduleSpec(
    val kind: String,                 // daily | weekdays | every_n_days | every_n_weeks | every_n_months | every_n_hours | cycle | prn
    val startDate: LocalDate,
    val endDate: LocalDate? = null,   // inclusive
    val intervalN: Int? = null,       // every_n_days
    val weekdaysMask: Int? = null,    // bit0 = Monday ... bit6 = Sunday
    val cycleOnDays: Int? = null,
    val cycleOffDays: Int? = null,
    /** Tapering phases (days, amount). When present they set the amount, and the schedule ends after the last one. */
    val steps: List<Pair<Int, Double>> = emptyList(),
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
        if (spec.kind == "every_n_hours") return everyNHours(spec, times.minBy { it.time }, from, to, zone)
        val out = mutableListOf<Occurrence>()
        // One day of slack on each side so slots near midnight in odd offsets are not lost.
        var date = maxOf(from.atZone(zone).toLocalDate().minusDays(1), spec.startDate)
        val lastDate = to.atZone(zone).toLocalDate().plusDays(1).let { d -> spec.endDate?.let { minOf(it, d) } ?: d }
        while (!date.isAfter(lastDate)) {
            if (matches(spec, date)) {
                val stepAmount = if (spec.steps.isEmpty()) null else stepAmount(spec, date)
                for (t in times.sortedBy { it.time }) {
                    if (spec.steps.isNotEmpty() && stepAmount == null) break // taper finished
                    val at = ZonedDateTime.of(date, t.time, zone).toInstant()
                    if (!at.isBefore(from) && at.isBefore(to)) out += Occurrence(at, date, stepAmount ?: t.amount)
                }
            }
            date = date.plusDays(1)
        }
        return out.sortedBy { it.at }
    }

    /** Amount for [date] from the taper phases, or null once every phase is over. */
    fun stepAmount(spec: ScheduleSpec, date: LocalDate): Double? {
        var day = ChronoUnit.DAYS.between(spec.startDate, date)
        for ((days, amount) in spec.steps) {
            if (day < days) return amount
            day -= days
        }
        return null
    }

    fun matches(spec: ScheduleSpec, date: LocalDate): Boolean {
        if (date.isBefore(spec.startDate)) return false
        if (spec.endDate != null && date.isAfter(spec.endDate)) return false
        val days = ChronoUnit.DAYS.between(spec.startDate, date)
        return when (spec.kind) {
            "daily" -> true
            "weekdays" -> spec.weekdaysMask?.let { mask -> mask and (1 shl (date.dayOfWeek.value - 1)) != 0 } ?: false
            "every_n_days" -> spec.intervalN?.let { n -> days % n == 0L } ?: false
            // Same weekday as the start date (or the chosen weekdays), every Nth week counted from the start week.
            "every_n_weeks" -> spec.intervalN?.let { n ->
                val weekOk = ChronoUnit.WEEKS.between(spec.startDate.with(java.time.DayOfWeek.MONDAY), date.with(java.time.DayOfWeek.MONDAY)) % n == 0L
                val dayOk = spec.weekdaysMask?.let { it and (1 shl (date.dayOfWeek.value - 1)) != 0 } ?: (date.dayOfWeek == spec.startDate.dayOfWeek)
                weekOk && dayOk
            } ?: false
            // Same day of month as the start; in shorter months the 31st falls on the last day.
            "every_n_months" -> spec.intervalN?.let { n ->
                val months = ChronoUnit.MONTHS.between(spec.startDate.withDayOfMonth(1), date.withDayOfMonth(1))
                val target = minOf(spec.startDate.dayOfMonth, date.lengthOfMonth())
                months % n == 0L && date.dayOfMonth == target
            } ?: false
            "cycle" -> {
                val on = spec.cycleOnDays ?: return false
                val off = spec.cycleOffDays ?: return false
                days % (on + off) < on
            }
            else -> false
        }
    }

    /**
     * Every N hours is a fixed duration, not wall-clock: anchored at the start date's first time,
     * so a DST change shifts the clock reading but never the spacing between doses.
     */
    private fun everyNHours(spec: ScheduleSpec, first: TimeSpec, from: Instant, to: Instant, zone: ZoneId): List<Occurrence> {
        val n = (spec.intervalN ?: return emptyList()).toLong()
        val step = java.time.Duration.ofHours(n)
        val anchor = ZonedDateTime.of(spec.startDate, first.time, zone).toInstant()
        val end = spec.endDate?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.let { minOf(it, to) } ?: to
        val behind = java.time.Duration.between(anchor, from)
        var k = if (behind.isNegative) 0L else (behind.toMillis() + step.toMillis() - 1) / step.toMillis()
        val out = mutableListOf<Occurrence>()
        while (true) {
            val at = anchor.plus(step.multipliedBy(k++))
            if (!at.isBefore(end)) break
            if (!at.isBefore(from)) out += Occurrence(at, at.atZone(zone).toLocalDate(), first.amount)
        }
        return out
    }
}
