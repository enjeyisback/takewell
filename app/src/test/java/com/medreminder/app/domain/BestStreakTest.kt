package com.medreminder.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BestStreakTest {
    private fun day(n: Long) = LocalDate.parse("2026-12-01").plusDays(n)

    @Test fun longestRunOfFullDays() {
        val m = mapOf(
            day(0) to DayStat(2, 2), day(1) to DayStat(2, 2), day(2) to DayStat(2, 2),
            day(3) to DayStat(1, 2),                       // breaks
            day(4) to DayStat(1, 1), day(5) to DayStat(0, 0), day(6) to DayStat(1, 1), // empty day neither counts nor breaks
        )
        assertEquals(3, Adherence.best(m))
    }

    @Test fun noDataIsZero() = assertEquals(0, Adherence.best(emptyMap()))
}

class WaterWindowTest {
    private fun t(s: String) = java.time.LocalTime.parse(s)
    @Test fun daytimeAndOvernightWindows() {
        val inW = com.medreminder.app.alarm.WaterReminder::inWindow
        assertEquals(true, inW(t("12:00"), t("08:00"), t("21:00")))
        assertEquals(false, inW(t("22:00"), t("08:00"), t("21:00")))
        assertEquals(true, inW(t("23:30"), t("22:00"), t("02:00")))
        assertEquals(false, inW(t("12:00"), t("22:00"), t("02:00")))
    }
}
