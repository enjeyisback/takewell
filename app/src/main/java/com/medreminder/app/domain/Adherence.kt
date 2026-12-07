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

    /** Longest run of days with every due dose taken. Days with nothing due neither count nor break a run. */
    fun best(byDay: Map<LocalDate, DayStat>): Int {
        var best = 0; var run = 0
        for ((_, st) in byDay.toSortedMap()) {
            if (st.due == 0) continue
            if (st.taken == st.due) { run++; best = maxOf(best, run) } else run = 0
        }
        return best
    }

    fun overall(days: Collection<DayStat>): Float? {
        val due = days.sumOf { it.due }
        return if (due == 0) null else days.sumOf { it.taken }.toFloat() / due
    }

    /**
     * Consecutive days with every due dose taken, counting back from today. Today counts only once complete
     * (otherwise it is skipped, not a break). Days with nothing due neither count nor break the streak.
     */
    fun streak(byDay: Map<LocalDate, DayStat>, today: LocalDate, maxDays: Int = 366): Int {
        var n = 0
        for (i in 0 until maxDays) {
            val d = today.minusDays(i.toLong())
            val st = byDay[d] ?: continue
            if (st.due == 0) continue
            if (st.taken == st.due) n++ else if (i == 0) continue else break
        }
        return n
    }
}
