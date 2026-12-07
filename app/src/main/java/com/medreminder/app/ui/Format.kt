package com.medreminder.app.ui

import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.data.MedicationFull
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object Format {
    private val timeFmt get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault())

    fun time(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime().format(timeFmt)

    /** 45 -> "45 min", 130 -> "2 h 10 min" */
    fun duration(minutes: Long): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h" + if (minutes % 60 != 0L) " ${minutes % 60} min" else ""

    fun num(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    /** "Metformin 500 mg" */
    fun medTitle(name: String, strength: Double?, unit: String?): String =
        listOfNotNull(name, strength?.let { "${num(it)} ${unit.orEmpty()}".trim() }).joinToString(" ")

    /** "1 tablet", "2 tablets", "0.5 tablet" */
    fun amount(amount: Double, unit: String): String =
        "${num(amount)} $unit" + if (amount > 1.0 && !unit.endsWith("s") && unit != "ml") "s" else ""

    fun meal(m: String): String? = when (m) {
        "before_meal" -> "Before food"
        "with_meal" -> "With food"
        "after_meal" -> "After food"
        "empty_stomach" -> "Empty stomach"
        else -> null
    }

    /** "Metformin 500 mg · 1 tablet · With food" */
    fun medLine(d: DoseWithMed): String =
        listOfNotNull(medTitle(d.medName, d.strength, d.strengthUnit), amount(d.dose.amount, d.doseUnit), meal(d.mealInstruction)).joinToString(" · ")

    fun localTime(t: LocalTime): String = t.format(timeFmt)

    /** "Every day · 8:00 AM, 8:00 PM", "Mon, Wed, Fri · 9:00 AM", "Every 3 days · 9:00 AM", "21 days on, 7 off · …", "As needed" */
    fun scheduleSummary(m: MedicationFull): String {
        val s = m.schedule?.schedule ?: return "As needed"
        val times = m.schedule.times.sortedBy { it.localTime }.joinToString(", ") { localTime(LocalTime.parse(it.localTime)) }
        val freq = when (s.kind) {
            "prn" -> return "As needed"
            "daily" -> "Every day"
            "weekdays" -> (0..6).filter { (s.weekdaysMask ?: 0) and (1 shl it) != 0 }
                .joinToString(", ") { DayOfWeek.of(it + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            "every_n_hours" -> return "Every ${s.intervalN} hours from $times"
            "every_n_days" -> "Every ${s.intervalN} days"
            "every_n_weeks" -> "Every ${s.intervalN} weeks"
            "every_n_months" -> "Every ${s.intervalN} months"
            "cycle" -> "${s.cycleOnDays} days on, ${s.cycleOffDays} off"
            else -> s.kind
        }
        val until = s.endDate?.let { " · until " + java.time.LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) }.orEmpty()
        return "$freq · $times" + (if (m.schedule.steps.isNotEmpty()) " · changing dose" else "") + until
    }

    /** "Today", "Yesterday", or "Sat, 5 Dec" for a local_date string. */
    fun dayLabel(localDate: String): String {
        val d = java.time.LocalDate.parse(localDate)
        val today = java.time.LocalDate.now()
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        }
    }
}
