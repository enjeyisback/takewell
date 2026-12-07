package com.medreminder.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleEngineTest {
    private val kolkata = ZoneId.of("Asia/Kolkata")
    private val ny = ZoneId.of("America/New_York")

    private fun at(d: String, t: String, z: ZoneId): Instant = ZonedDateTime.of(LocalDate.parse(d), LocalTime.parse(t), z).toInstant()
    private fun times(vararg t: String) = t.map { TimeSpec(LocalTime.parse(it), 1.0) }

    @Test fun dailyTwiceAcrossTwoDays() {
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-12-01"))
        val occ = ScheduleEngine.occurrences(spec, times("20:00", "08:00"), at("2026-12-07", "00:00", kolkata), at("2026-12-09", "00:00", kolkata), kolkata)
        assertEquals(listOf(at("2026-12-07", "08:00", kolkata), at("2026-12-07", "20:00", kolkata), at("2026-12-08", "08:00", kolkata), at("2026-12-08", "20:00", kolkata)), occ.map { it.at })
        assertEquals(LocalDate.parse("2026-12-08"), occ.last().localDate)
    }

    @Test fun windowStartExcludesEarlierSlotsToday() {
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-12-01"))
        val occ = ScheduleEngine.occurrences(spec, times("08:00", "20:00"), at("2026-12-07", "09:30", kolkata), at("2026-12-08", "00:00", kolkata), kolkata)
        assertEquals(listOf(at("2026-12-07", "20:00", kolkata)), occ.map { it.at })
    }

    @Test fun springForwardGapMovesLater() {
        // 2026-03-08 02:30 does not exist in New York; it becomes 03:30 EDT.
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-03-01"))
        val occ = ScheduleEngine.occurrences(spec, times("02:30"), at("2026-03-08", "00:00", ny), at("2026-03-09", "00:00", ny), ny)
        assertEquals(1, occ.size)
        assertEquals(LocalTime.of(3, 30), occ[0].at.atZone(ny).toLocalTime())
    }

    @Test fun fallBackOverlapFiresOnce() {
        // 2026-11-01 01:30 happens twice in New York; we ring once, at the first (EDT) one.
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-10-01"))
        val occ = ScheduleEngine.occurrences(spec, times("01:30"), at("2026-11-01", "00:00", ny), at("2026-11-02", "00:00", ny), ny)
        assertEquals(1, occ.size)
        assertEquals(-4 * 3600, occ[0].at.atZone(ny).offset.totalSeconds)
    }

    @Test fun weekdaysMask() {
        // Mon, Wed, Fri = bits 0, 2, 4
        val spec = ScheduleSpec("weekdays", LocalDate.parse("2026-12-01"), weekdaysMask = 0b10101)
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-07", "00:00", kolkata), at("2026-12-14", "00:00", kolkata), kolkata)
        assertEquals(listOf("MONDAY", "WEDNESDAY", "FRIDAY"), occ.map { it.localDate.dayOfWeek.name })
    }

    @Test fun everyNDaysAnchoredOnStart() {
        val spec = ScheduleSpec("every_n_days", LocalDate.parse("2026-12-01"), intervalN = 3)
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-01", "00:00", kolkata), at("2026-12-11", "00:00", kolkata), kolkata)
        assertEquals(listOf(1, 4, 7, 10), occ.map { it.localDate.dayOfMonth })
    }

    @Test fun cycle21On7Off() {
        val spec = ScheduleSpec("cycle", LocalDate.parse("2026-01-01"), cycleOnDays = 21, cycleOffDays = 7)
        assertTrue(ScheduleEngine.matches(spec, LocalDate.parse("2026-01-21")))
        assertTrue(!ScheduleEngine.matches(spec, LocalDate.parse("2026-01-22")))
        assertTrue(ScheduleEngine.matches(spec, LocalDate.parse("2026-01-29")))
    }

    @Test fun endDateInclusiveAndPrnEmpty() {
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-12-01"), endDate = LocalDate.parse("2026-12-07"))
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-06", "00:00", kolkata), at("2026-12-10", "00:00", kolkata), kolkata)
        assertEquals(listOf(6, 7), occ.map { it.localDate.dayOfMonth })
        assertTrue(ScheduleEngine.occurrences(ScheduleSpec("prn", LocalDate.parse("2026-12-01")), times("09:00"), at("2026-12-06", "00:00", kolkata), at("2026-12-10", "00:00", kolkata), kolkata).isEmpty())
    }

    @Test fun everyEightHoursAcrossMidnight() {
        val spec = ScheduleSpec("every_n_hours", LocalDate.parse("2026-12-07"), intervalN = 8)
        val occ = ScheduleEngine.occurrences(spec, times("06:00"), at("2026-12-07", "10:00", kolkata), at("2026-12-08", "16:00", kolkata), kolkata)
        assertEquals(listOf(at("2026-12-07", "14:00", kolkata), at("2026-12-07", "22:00", kolkata), at("2026-12-08", "06:00", kolkata), at("2026-12-08", "14:00", kolkata)), occ.map { it.at })
        assertEquals(LocalDate.parse("2026-12-08"), occ[2].localDate)
    }

    @Test fun everyNHoursKeepsSpacingOverDst() {
        // Every 12 h from 2026-03-07 08:00 New York: across the spring-forward night the gap stays 12 h,
        // so the clock reads 21:00 instead of 20:00 after the change.
        val spec = ScheduleSpec("every_n_hours", LocalDate.parse("2026-03-07"), intervalN = 12)
        val occ = ScheduleEngine.occurrences(spec, times("08:00"), at("2026-03-07", "00:00", ny), at("2026-03-09", "00:00", ny), ny)
        occ.zipWithNext().forEach { (a, b) -> assertEquals(12L * 3600, b.at.epochSecond - a.at.epochSecond) }
        assertEquals(LocalTime.of(21, 0), occ.last().at.atZone(ny).toLocalTime())
    }

    @Test fun everyTwoWeeksOnStartWeekday() {
        val spec = ScheduleSpec("every_n_weeks", LocalDate.parse("2026-12-02"), intervalN = 2) // a Wednesday
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-01", "00:00", kolkata), at("2027-01-01", "00:00", kolkata), kolkata)
        assertEquals(listOf(2, 16, 30), occ.map { it.localDate.dayOfMonth })
    }

    @Test fun everyMonthOn31stUsesLastDay() {
        val spec = ScheduleSpec("every_n_months", LocalDate.parse("2027-01-31"), intervalN = 1)
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2027-01-01", "00:00", kolkata), at("2027-05-01", "00:00", kolkata), kolkata)
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), occ.map { it.localDate.toString() })
    }

    @Test fun everyThreeMonths() {
        val spec = ScheduleSpec("every_n_months", LocalDate.parse("2026-12-15"), intervalN = 3)
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-01", "00:00", kolkata), at("2027-12-31", "00:00", kolkata), kolkata)
        assertEquals(listOf("2026-12-15", "2027-03-15", "2027-06-15", "2027-09-15", "2027-12-15"), occ.map { it.localDate.toString() })
    }

    @Test fun taperStepsSetAmountsThenEnd() {
        // 2 tablets for 3 days, 1 for 2 days, then stop.
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-12-07"), steps = listOf(3 to 2.0, 2 to 1.0))
        val occ = ScheduleEngine.occurrences(spec, times("09:00"), at("2026-12-07", "00:00", kolkata), at("2026-12-14", "00:00", kolkata), kolkata)
        assertEquals(listOf(2.0, 2.0, 2.0, 1.0, 1.0), occ.map { it.amount })
        assertEquals(LocalDate.parse("2026-12-11"), occ.last().localDate)
    }

    @Test fun perTimeAmounts() {
        val spec = ScheduleSpec("daily", LocalDate.parse("2026-12-07"))
        val t = listOf(TimeSpec(LocalTime.of(8, 0), 1.0), TimeSpec(LocalTime.of(20, 0), 2.0))
        val occ = ScheduleEngine.occurrences(spec, t, at("2026-12-07", "00:00", kolkata), at("2026-12-08", "00:00", kolkata), kolkata)
        assertEquals(listOf(1.0, 2.0), occ.map { it.amount })
    }
}
