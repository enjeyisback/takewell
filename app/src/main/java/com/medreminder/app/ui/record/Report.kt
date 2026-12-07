package com.medreminder.app.ui.record

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.domain.Adherence
import com.medreminder.app.domain.DoseFact
import com.medreminder.app.ui.Format
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** "Share with your doctor": last N days of doses as CSV (spreadsheets) or PDF (to print or send). */
object Report {
    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy")

    private fun status(d: DoseWithMed) = when (d.dose.status) { "taken" -> "Taken"; "skipped" -> "Skipped"; "missed" -> "Missed"; else -> "Not yet" }
    private fun late(d: DoseWithMed): String {
        val at = d.dose.actionAt ?: return ""
        val planned = d.dose.scheduledAt ?: return ""
        val m = (at - planned) / 60_000
        return if (d.dose.status == "taken" && m >= 30) Format.duration(m) else ""
    }
    private fun summary(doses: List<DoseWithMed>): String {
        val byDay = Adherence.byDay(doses.map { DoseFact(LocalDate.parse(it.dose.localDate), it.dose.status, it.dose.kind == "scheduled", it.dose.scheduledAt) }, System.currentTimeMillis())
        val pct = Adherence.overall(byDay.values)
        val due = byDay.values.sumOf { it.due }; val taken = byDay.values.sumOf { it.taken }
        return if (pct == null) "No scheduled doses in this period." else "Taken $taken of $due scheduled doses (${(pct * 100).toInt()}%)."
    }

    private fun file(context: Context, name: String) = File(context.cacheDir, "reports").apply { mkdirs() }.let { File(it, name) }

    fun csv(context: Context, profile: String, from: LocalDate, to: LocalDate, doses: List<DoseWithMed>): File {
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val rows = buildString {
            appendLine("Date,Planned time,Medicine,Amount,Status,Taken at,Late by,Type")
            doses.forEach { d ->
                appendLine(listOf(d.dose.localDate, d.dose.scheduledAt?.let(Format::time).orEmpty(), Format.medTitle(d.medName, d.strength, d.strengthUnit),
                    Format.amount(d.dose.amount, d.doseUnit), status(d), d.dose.actionAt?.takeIf { d.dose.status == "taken" }?.let(Format::time).orEmpty(),
                    late(d), if (d.dose.kind == "scheduled") "Scheduled" else "As needed").joinToString(",") { q(it) })
            }
        }
        return file(context, "doses-${profile.lowercase().replace(Regex("[^a-z0-9]+"), "-")}-$from-to-$to.csv").apply { writeText(rows) }
    }

    /** A4 pages: title, period, adherence summary, then one line per dose. Paginates as needed. */
    fun pdf(context: Context, profile: String, from: LocalDate, to: LocalDate, doses: List<DoseWithMed>): File {
        val doc = PdfDocument()
        val w = 595; val h = 842; val margin = 40f
        val title = Paint().apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val body = Paint().apply { textSize = 10f; isAntiAlias = true }
        val bold = Paint(body).apply { typeface = Typeface.DEFAULT_BOLD }
        val cols = floatArrayOf(margin, margin + 80, margin + 140, margin + 330, margin + 400, margin + 460)
        val heads = listOf("Date", "Planned", "Medicine", "Status", "Taken at", "Late by")
        var pageNo = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++pageNo).create())
        var y = margin + 10
        fun header() {
            heads.forEachIndexed { i, s -> page.canvas.drawText(s, cols[i], y, bold) }
            y += 16
        }
        page.canvas.drawText("Medication report — $profile", margin, y + 10, title); y += 36
        page.canvas.drawText("${from.format(dateFmt)} to ${to.format(dateFmt)}", margin, y, body); y += 16
        page.canvas.drawText(summary(doses), margin, y, body); y += 28
        header()
        doses.forEach { d ->
            if (y > h - margin) {
                doc.finishPage(page)
                page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++pageNo).create()); y = margin + 10; header()
            }
            val cells = listOf(LocalDate.parse(d.dose.localDate).format(DateTimeFormatter.ofPattern("d MMM")), d.dose.scheduledAt?.let(Format::time) ?: "as needed",
                Format.medTitle(d.medName, d.strength, d.strengthUnit).take(34), status(d),
                d.dose.actionAt?.takeIf { d.dose.status == "taken" }?.let(Format::time).orEmpty(), late(d))
            cells.forEachIndexed { i, s -> page.canvas.drawText(s, cols[i], y, body) }
            y += 14
        }
        page.canvas.drawText("Recorded by the person taking the medicine. Not medical advice.", margin, h - 20f, body)
        doc.finishPage(page)
        val f = file(context, "report-${profile.lowercase().replace(Regex("[^a-z0-9]+"), "-")}-$from-to-$to.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    fun share(context: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        context.startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
