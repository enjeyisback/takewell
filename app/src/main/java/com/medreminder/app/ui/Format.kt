package com.medreminder.app.ui

import com.medreminder.app.data.DoseWithMed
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
}
