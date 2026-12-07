package com.medreminder.app.domain

import java.time.LocalDate

/** One dose as adherence sees it. Only scheduled doses count; as-needed doses never lower a score. */
data class DoseFact(val date: LocalDate, val status: String, val scheduled: Boolean, val scheduledAt: Long?)

data class DayStat(val taken: Int, val due: Int) {
    val ratio: Float? get() = if (due == 0) null else taken.toFloat() / due
}

object Adherence {
    private val CLOSED = setOf("taken", "skipped", "missed")

    /**
     * A scheduled dose is "due" once it is closed (taken / skipped / missed) or its time has passed.
     * Upcoming doses later today do not count against the day yet.
     */
    fun byDay(doses: List<DoseFact>, now: Long): Map<LocalDate, DayStat> =
        doses.filter { it.scheduled }.groupBy { it.date }.mapValues { (_, ds) ->
            val due = ds.filter { it.status in CLOSED || (it.scheduledAt ?: Long.MAX_VALUE) <= now }
            DayStat(due.count { it.status == "taken" }, due.size)
        }

    fun overall(days: Collection<DayStat>): Float? {
        val due = days.sumOf { it.due }
        return if (due == 0) null else days.sumOf { it.taken }.toFloat() / due
    }
}
