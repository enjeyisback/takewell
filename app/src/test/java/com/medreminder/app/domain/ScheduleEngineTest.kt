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
}
