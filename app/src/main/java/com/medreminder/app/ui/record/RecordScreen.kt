package com.medreminder.app.ui.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import com.medreminder.app.ui.theme.AppTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.IosShare
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.DoseStatus
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.domain.Adherence
import com.medreminder.app.domain.DoseFact
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.CalendarDay
import com.medreminder.app.ui.components.ChipStatus
import com.medreminder.app.ui.components.DayLevel
import com.medreminder.app.ui.components.EmptyState
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.LogRow
import com.medreminder.app.ui.components.MonthCalendar
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.theme.Space
import com.medreminder.app.ui.components.softShadow
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.flowOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** S12 Record: month calendar coloured by adherence, then the selected day's doses. */
@Composable
fun RecordScreen() {
    val app = LocalContext.current.applicationContext as App
    val repo = app.container.repo
    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val today = remember { repo.today() }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val ym = YearMonth.parse(month)
    var selected by rememberSaveable(month) { mutableStateOf(if (ym == YearMonth.from(today)) today.dayOfMonth else 1) }

    val doses by remember(profile?.id, month) {
        profile?.let { repo.observeRange(it.id, ym.atDay(1), ym.atEndOfMonth()) } ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)

    // Rows are stored only a couple of days ahead; later days of a course are computed, like Today does.
    val storedUntil = today.plusDays(com.medreminder.app.data.DoseRepository.WINDOW_DAYS)
    val meds by remember(profile?.id) { profile?.let { repo.observeMeds(it.id) } ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var plan by remember(profile?.id, month) { mutableStateOf(emptyList<Pair<com.medreminder.app.data.MedicationEntity, com.medreminder.app.domain.Occurrence>>()) }
    androidx.compose.runtime.LaunchedEffect(profile?.id, month, meds) {
        val p = profile ?: return@LaunchedEffect
        val first = maxOf(ym.atDay(1), storedUntil.plusDays(1)); val last = ym.atEndOfMonth()
        plan = if (first.isAfter(last)) emptyList() else repo.previewRange(p.id, first, last)
    }

    val now = System.currentTimeMillis()
    val list = doses.orEmpty()
    val doseDays = remember(list, plan) { list.map { it.dose.localDate }.toSet() + plan.map { it.second.localDate.toString() } }
    val stats = remember(list) {
        Adherence.byDay(list.map { DoseFact(LocalDate.parse(it.dose.localDate), it.dose.status, it.dose.kind == "scheduled", it.dose.scheduledAt) }, now)
    }
    val overall = Adherence.overall(stats.values)
    val locale = Locale.getDefault()
    var sharing by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<DoseWithMed?>(null) }
    editFor?.let { d -> com.medreminder.app.ui.today.EditDoseDialog(d, onOpenMed = null, onDismiss = { editFor = null }) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (sharing) {
        val from = today.minusDays(29)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { sharing = false },
            title = { androidx.compose.material3.Text(stringResource(R.string.share_report)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                androidx.compose.material3.Text(stringResource(R.string.share_report_sub), style = com.medreminder.app.ui.theme.AppTheme.type.bodySm)
                listOf("pdf" to R.string.share_pdf, "csv" to R.string.share_csv).forEach { (kind, label) ->
                    com.medreminder.app.ui.components.OptionRow(stringResource(label), false, {
                        sharing = false
                        val p = profile ?: return@OptionRow
                        scope.launch {
                            val all = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                val ds = repo.observeRange(p.id, from, today).first()
                                if (kind == "pdf") Report.pdf(context, p.name, from, today, ds) else Report.csv(context, p.name, from, today, ds)
                            }
                            Report.share(context, all, if (kind == "pdf") "application/pdf" else "text/csv")
                        }
                    })
                }
            } },
            confirmButton = {},
            dismissButton = { androidx.compose.material3.TextButton({ sharing = false }) { androidx.compose.material3.Text(stringResource(R.string.cancel)) } },
        )
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[4]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        ScreenHeader(stringResource(R.string.tab_record), actionIcon = Icons.Outlined.IosShare, actionLabel = stringResource(R.string.share_report), onAction = { sharing = true })
        StreakCard(profile?.id, today)
        run {
            val past = list.filter { it.dose.kind == "scheduled" && !LocalDate.parse(it.dose.localDate).isAfter(today) }
            com.medreminder.app.ui.components.StatTiles(listOf(
                com.medreminder.app.ui.components.Stat(past.count { it.dose.status == DoseStatus.TAKEN }.toString(), stringResource(R.string.status_taken), AppTheme.colors.success),
                com.medreminder.app.ui.components.Stat(past.count { it.dose.status == DoseStatus.SKIPPED || it.dose.status == DoseStatus.MISSED }.toString(),
                    stringResource(R.string.stat_missed), AppTheme.colors.danger),
                com.medreminder.app.ui.components.Stat(stats.count { (d, s) -> !d.isAfter(today) && s.due > 0 && s.taken == s.due }.toString(),
                    stringResource(R.string.stat_perfect), AppTheme.colors.accent),
            ))
        }
        MonthCalendar(
            month = ym.month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + if (ym.year != today.year) " ${ym.year}" else "",
            summary = overall?.let { stringResource(R.string.month_adherence, (it * 100).toInt()) } ?: stringResource(R.string.month_no_doses),
            weekdays = (0..6).map { DayOfWeek.SUNDAY.plus(it.toLong()).getDisplayName(TextStyle.SHORT, locale).uppercase(locale) },
            leadingBlanks = ym.atDay(1).dayOfWeek.value % 7,
            days = (1..ym.lengthOfMonth()).map { day ->
                val date = ym.atDay(day)
                val st = stats[date]
                val level = when {
                    date.isAfter(today) -> if (date.toString() in doseDays) DayLevel.Planned else DayLevel.Future
                    st?.ratio == null -> DayLevel.Empty
                    st.ratio == 1f -> DayLevel.Full
                    st.ratio!! >= 0.75f -> DayLevel.High
                    st.ratio!! > 0f -> DayLevel.Partial
                    else -> DayLevel.None
                }
                val label = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
                CalendarDay(day, level, st?.let { stringResource(R.string.day_a11y, label, it.taken, it.due) } ?: label)
            },
            today = if (ym == YearMonth.from(today)) today.dayOfMonth else -1,
            selected = selected,
            onPrev = { month = ym.minusMonths(1).toString() },
            onNext = { if (ym.isBefore(YearMonth.from(today).plusMonths(12))) month = ym.plusMonths(1).toString() },
            onDay = { selected = it },
            onDetails = null,
        )

        val day = ym.atDay(selected.coerceIn(1, ym.lengthOfMonth()))
        val dayDoses = list.filter { it.dose.localDate == day.toString() }
        val st = stats[day]
        SectionHeader(
            day.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale)),
            trailingText = st?.takeIf { !day.isAfter(today) }?.let { stringResource(R.string.today_progress, it.taken, it.due) },
        )
        val dayPlan = if (day.isAfter(storedUntil)) plan.filter { it.second.localDate == day } else emptyList()
        if (dayPlan.isNotEmpty()) {
            Text(stringResource(R.string.preview_note), style = AppTheme.type.bodySm, color = AppTheme.colors.textMuted)
            dayPlan.groupBy { com.medreminder.app.ui.today.daySection(hourOf(o = it.second.at.toEpochMilli())) }.forEach { (section, items) ->
                com.medreminder.app.ui.today.DaySectionHeader(stringResource(section), items.size)
                items.forEach { (m, o) ->
                    com.medreminder.app.ui.today.DoseCard(Format.time(o.at.toEpochMilli()), Format.medTitle(m.name, m.strength, m.strengthUnit),
                        Format.amount(o.amount, m.doseUnit), Format.meal(m.mealInstruction), null, false,
                        com.medreminder.app.ui.today.DoseLook.Planned, m.doseUnit, onClick = null, onPrimary = null, onSnooze = null, onMore = null)
                }
            }
        } else if (dayDoses.isEmpty()) {
            EmptyState(Icons.Outlined.EventBusy, stringResource(R.string.no_doses_day_title), stringResource(R.string.no_doses_day_body))
        } else {
            val ordered = dayDoses.sortedBy { it.dose.scheduledAt ?: it.dose.actionAt ?: 0L }
            ordered.groupBy { com.medreminder.app.ui.today.daySection(hourOf(it.dose.scheduledAt ?: it.dose.actionAt ?: now)) }.forEach { (section, items) ->
                com.medreminder.app.ui.today.DaySectionHeader(stringResource(section), items.size)
                items.forEach { d -> HistoryDoseCard(d, now, onEdit = if (com.medreminder.app.ui.today.isEditable(d)) ({ editFor = d }) else null) }
            }
        }
    }
    }
}

/** One history row: taken (with late), skipped, missed or still open. Shared with the medicine detail screen. */
@Composable
fun DoseLogRow(d: DoseWithMed, now: Long, showMed: Boolean = true) {
    val title = if (showMed) Format.medTitle(d.medName, d.strength, d.strengthUnit) else Format.dayLabel(d.dose.localDate)
    val planned = d.dose.scheduledAt?.let(Format::time)
    val (status, subtitle) = when (d.dose.status) {
        DoseStatus.TAKEN -> {
            val at = d.dose.actionAt ?: now
            val late = d.dose.scheduledAt?.let { (at - it) / 60_000 }?.takeIf { it >= LATE_MINUTES }
            ChipStatus.Taken to listOfNotNull(
                if (d.dose.kind == "scheduled") stringResource(R.string.taken_at, Format.time(at)) else stringResource(R.string.taken_prn_at, Format.time(at)),
                late?.let { stringResource(R.string.late_by, Format.duration(it)) },
            ).joinToString(" · ")
        }
        DoseStatus.SKIPPED -> ChipStatus.Skipped to stringResource(R.string.planned_at, planned.orEmpty())
        DoseStatus.MISSED -> ChipStatus.Missed to stringResource(R.string.planned_at, planned.orEmpty())
        DoseStatus.SNOOZED -> ChipStatus.Snoozed to stringResource(R.string.planned_at, planned.orEmpty())
        else -> (if ((d.dose.scheduledAt ?: Long.MAX_VALUE) <= now) ChipStatus.Due else ChipStatus.Upcoming) to stringResource(R.string.planned_at, planned.orEmpty())
    }
    LogRow(title, subtitle, status)
}

/** A logged dose on Progress: the same card as Today; tapping it (or its status button) opens the fix-a-mistake dialog. */
@Composable
private fun HistoryDoseCard(d: DoseWithMed, now: Long, onEdit: (() -> Unit)?) {
    val look = when (d.dose.status) {
        DoseStatus.TAKEN -> com.medreminder.app.ui.today.DoseLook.Taken
        DoseStatus.SKIPPED -> com.medreminder.app.ui.today.DoseLook.Skipped
        DoseStatus.MISSED -> com.medreminder.app.ui.today.DoseLook.Missed
        DoseStatus.SNOOZED -> com.medreminder.app.ui.today.DoseLook.Snoozed
        else -> if ((d.dose.scheduledAt ?: Long.MAX_VALUE) <= now) com.medreminder.app.ui.today.DoseLook.Due else com.medreminder.app.ui.today.DoseLook.Open
    }
    // tag: when it was taken (and how late), otherwise the meal note
    val tag = if (d.dose.status == DoseStatus.TAKEN) {
        val at = d.dose.actionAt ?: now
        val late = d.dose.scheduledAt?.let { (at - it) / 60_000 }?.takeIf { it >= LATE_MINUTES }
        listOfNotNull(stringResource(R.string.taken_at, Format.time(at)), late?.let { stringResource(R.string.late_by, Format.duration(it)) }).joinToString(" · ")
    } else Format.meal(d.mealInstruction)
    com.medreminder.app.ui.today.DoseCard(
        Format.time(d.dose.scheduledAt ?: d.dose.actionAt ?: now), Format.medTitle(d.medName, d.strength, d.strengthUnit),
        Format.amount(d.dose.amount, d.doseUnit), tag,
        extra = if (d.dose.kind != "scheduled") stringResource(R.string.extra_dose_chip) else null, extraWarn = false,
        look = look, doseUnit = d.doseUnit, onClick = onEdit, onPrimary = onEdit, onSnooze = null, onMore = null,
    )
}

private fun hourOf(o: Long) = java.time.Instant.ofEpochMilli(o).atZone(java.time.ZoneId.systemDefault()).hour

/** A dose taken this many minutes after its slot shows as late. */
private const val LATE_MINUTES = 30

/** Top of Progress: current streak in big numbers, best streak, and the last 30 days as a ring. */
@Composable
private fun StreakCard(profileId: String?, today: LocalDate) {
    val repo = (LocalContext.current.applicationContext as App).container.repo
    val history by remember(profileId) { profileId?.let { repo.observeRange(it, today.minusDays(179), today) } ?: flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val byDay = remember(history) {
        Adherence.byDay(history.map { DoseFact(LocalDate.parse(it.dose.localDate), it.dose.status, it.dose.kind == "scheduled", it.dose.scheduledAt) }, System.currentTimeMillis())
    }
    val streak = Adherence.streak(byDay, today)
    val best = Adherence.best(byDay)
    val month = byDay.filterKeys { !it.isBefore(today.minusDays(29)) }.values
    val c = AppTheme.colors
    val shape = com.medreminder.app.ui.components.CardShape
    androidx.compose.material3.Surface(shape = shape, color = Color.Transparent, contentColor = c.onHero,
        modifier = Modifier.fillMaxWidth().softShadow(shape, 10.dp)) {
        androidx.compose.foundation.layout.Row(Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.heroStart, c.heroEnd))).padding(Space[5]), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space[1])) {
                Text(stringResource(R.string.streak_title), style = AppTheme.type.title)
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                    Text(streak.toString(), style = AppTheme.type.display.copy(fontSize = androidx.compose.ui.unit.TextUnit(56f, androidx.compose.ui.unit.TextUnitType.Sp)))
                    Text(" " + pluralStringResource(R.plurals.days_word, streak), style = AppTheme.type.titleLg, modifier = Modifier.padding(bottom = Space[2]))
                }
                Text(when {
                    streak == 0 && month.sumOf { it.due } == 0 -> stringResource(R.string.streak_none_yet)
                    streak == 0 -> stringResource(R.string.streak_start)
                    else -> stringResource(R.string.streak_keep)
                }, style = AppTheme.type.bodySm)
                if (best > streak) Text(stringResource(R.string.streak_best, best), style = AppTheme.type.labelSm)
            }
            val taken = month.sumOf { it.taken }; val due = month.sumOf { it.due }
            if (due > 0) Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                androidx.compose.foundation.layout.Box(Modifier.size(76.dp).background(c.surface, CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    CircularProgressIndicator(progress = { taken / due.toFloat() }, modifier = Modifier.size(68.dp), color = c.accent, trackColor = c.surfaceSunken, strokeWidth = 7.dp)
                    Text("${taken * 100 / due}%", style = AppTheme.type.label, color = c.text)
                }
                Text(stringResource(R.string.streak_30_days), style = AppTheme.type.labelSm, modifier = Modifier.padding(top = Space[1]))
            }
        }
    }
}
