package com.medreminder.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AdherenceTest {
    private val d1 = LocalDate.parse("2026-12-06")
    private val d2 = LocalDate.parse("2026-12-07")
    private val now = 1_000L

    @Test fun countsClosedAndOverdueButNotLaterToday() {
        val stats = Adherence.byDay(listOf(
            DoseFact(d2, "taken", true, 100),
            DoseFact(d2, "upcoming", true, 500),   // overdue, still open -> counts as due, not taken
            DoseFact(d2, "upcoming", true, 5_000), // later today -> not due yet
        ), now)
        assertEquals(DayStat(taken = 1, due = 2), stats[d2])
    }

    @Test fun prnDosesNeverCount() {
        val stats = Adherence.byDay(listOf(DoseFact(d1, "taken", false, null), DoseFact(d1, "missed", true, 10)), now)
        assertEquals(DayStat(0, 1), stats[d1])
    }

    @Test fun overallAcrossDaysAndEmpty() {
        val stats = Adherence.byDay(listOf(
            DoseFact(d1, "taken", true, 10), DoseFact(d1, "taken", true, 20),
            DoseFact(d2, "skipped", true, 30), DoseFact(d2, "taken", true, 40),
        ), now)
        assertEquals(0.75f, Adherence.overall(stats.values)!!, 0.0001f)
        assertNull(Adherence.overall(emptyList()))
        assertNull(DayStat(0, 0).ratio)
    }

    @Test fun streakSkipsEmptyDaysAndIncompleteToday() {
        val t = LocalDate.parse("2026-12-10")
        val m = mapOf(
            t to DayStat(1, 2),                   // today not complete yet: skipped
            t.minusDays(1) to DayStat(2, 2),
            t.minusDays(2) to DayStat(0, 0),      // nothing due: ignored
            t.minusDays(3) to DayStat(3, 3),
            t.minusDays(4) to DayStat(1, 2),      // broken here
            t.minusDays(5) to DayStat(2, 2),
        )
        assertEquals(2, Adherence.streak(m, t))
        assertEquals(3, Adherence.streak(m + (t to DayStat(2, 2)), t))
        assertEquals(0, Adherence.streak(emptyMap(), t))
    }
}
