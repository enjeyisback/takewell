package com.medreminder.app.ui.today

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medreminder.app.data.DoseRepository
import com.medreminder.app.data.MedicationEntity
import com.medreminder.app.domain.Occurrence
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.HeaderButton
import com.medreminder.app.ui.theme.Radius
import java.time.LocalDate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.alarm.AlarmService
import com.medreminder.app.alarm.PermissionChecks
import com.medreminder.app.ui.onboarding.NeedCard
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.medreminder.app.data.DoseStatus
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.data.ProfileEntity
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.care.ProfileSwitcher
import com.medreminder.app.ui.care.avatarColors
import com.medreminder.app.ui.care.avatarLabel
import com.medreminder.app.ui.care.selfLabel
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.ChipStatus
import com.medreminder.app.ui.components.DoseRow
import com.medreminder.app.ui.components.DoseRowModel
import com.medreminder.app.ui.components.DoseTrailing
import com.medreminder.app.ui.components.EmptyState
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.MascotPlaceholder
import com.medreminder.app.ui.components.PermissionCard
import com.medreminder.app.ui.components.PermissionState
import com.medreminder.app.ui.components.ProfilePill
import com.medreminder.app.ui.components.ReminderHeroCard
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * S02 Today: a week strip, then one card per reminder time with its medicines, then "As needed".
 * Past days show what was logged; days beyond the stored window show a read-only plan.
 */
@Composable
fun TodayScreen(onAddMedicine: () -> Unit, onOpenMed: (String) -> Unit, onOpenSettings: () -> Unit, onOpenUpdates: () -> Unit = onOpenSettings) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val repo = app.container.repo
    val scope = rememberCoroutineScope()

    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val p = profile
    val today = remember { repo.today() }
    var day by rememberSaveable { mutableStateOf(today.toString()) }
    val date = LocalDate.parse(day)
    val stored = !date.isAfter(today.plusDays(DoseRepository.WINDOW_DAYS))
    val doses by remember(p?.id, day) { p?.let { repo.observeDay(it.id, date) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val medCount by remember(p?.id) { p?.let { repo.observeMedCount(it.id) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val meds by remember(p?.id) { p?.let { repo.observeMeds(it.id) } ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var preview by remember(p?.id, day) { mutableStateOf<List<Pair<MedicationEntity, Occurrence>>?>(null) }
    LaunchedEffect(p?.id, day, meds) { if (!stored && p != null) preview = repo.previewDay(p.id, date) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }

    var menuFor by remember { mutableStateOf<DoseWithMed?>(null) }
    var logFor by remember { mutableStateOf<DoseWithMed?>(null) }
    var editFor by remember { mutableStateOf<DoseWithMed?>(null) }
    editFor?.let { d -> EditDoseDialog(d, onOpenMed = { onOpenMed(d.dose.medicationId) }, onDismiss = { editFor = null }) }
    var pickExtra by remember { mutableStateOf(false) }
    menuFor?.let { d -> DoseMenu(d, onOpenMed = { onOpenMed(d.dose.medicationId) }, onDismiss = { menuFor = null }) }
    logFor?.let { d ->
        LogDoseDialog(Format.medTitle(d.medName, d.strength, d.strengthUnit), doseDetail(d),
            onTaken = { scope.launch { repo.take(listOf(d.dose.id), "today") }; logFor = null },
            onSkipped = { scope.launch { repo.skip(listOf(d.dose.id), "today") }; logFor = null },
            onDismiss = { logFor = null })
    }
    // Catch-up: earlier doses today that nobody answered (alarm missed, muted, phone off). One at a time, like the alarm.
    var resumedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(Unit) { resumedAt = System.currentTimeMillis(); onPauseOrDispose { } }
    val unanswered by remember(p?.id, resumedAt) { p?.let { repo.observeUnanswered(it.id, resumedAt - CatchUp.afterMs) } ?: flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var laterTick by remember { mutableIntStateOf(0) }
    val pending = remember(unanswered, laterTick) { unanswered.filter { it.dose.id !in app.container.catchUpLater } }
    if (logFor == null && menuFor == null && !pickExtra) pending.firstOrNull()?.let { d ->
        LogDoseDialog(Format.medTitle(d.medName, d.strength, d.strengthUnit),
            listOfNotNull(stringResource(R.string.catch_up_due, Format.time(d.dose.scheduledAt!!)), Format.amount(d.dose.amount, d.doseUnit),
                if (d.dose.status == DoseStatus.MISSED) stringResource(R.string.catch_up_missed) else null).joinToString(" · "),
            onTaken = { scope.launch { repo.answerPast(d.dose.id, taken = true) } },
            onSkipped = { scope.launch { repo.answerPast(d.dose.id, taken = false) } },
            onDismiss = { app.container.catchUpLater += pending.map { it.dose.id }; laterTick++ },
            counter = if (pending.size > 1) stringResource(R.string.catch_up_count, 1, pending.size) else null)
    }
    if (pickExtra) ExtraDosePicker(meds.filter { it.med.status == "active" }, onPick = { m ->
        scope.launch { repo.logDose(m.med.id, m.schedule?.times?.firstOrNull()?.amount ?: 1.0, if (m.schedule?.schedule?.kind == "prn") "prn" else "extra") }
        pickExtra = false
    }, onDismiss = { pickExtra = false })

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        var switching by remember { mutableStateOf(false) }
        // `now` ticks every second, so the greeting moves on by itself (morning → afternoon → evening → night).
        val hour = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).hour
        Header(p, stringResource(greetingFor(hour)),
            (when (date) { today.minusDays(1) -> stringResource(R.string.yesterday_cap) + " · "; today.plusDays(1) -> stringResource(R.string.tomorrow_cap) + " · "; else -> "" }) + date.format(java.time.format.DateTimeFormatter.ofPattern(if (kotlin.math.abs(date.toEpochDay() - today.toEpochDay()) == 1L) "EEE, MMM d" else "EEEE, MMM d", java.util.Locale.getDefault())),
            onSwitch = { switching = true }, onOpenSettings = onOpenSettings, onAdd = if (medCount != 0) onAddMedicine else null)
        if (switching) ProfileSwitcher(onDismiss = { switching = false })
        val update by app.container.availableUpdate.collectAsStateWithLifecycle()
        var hiddenUpdate by remember { mutableStateOf(app.container.dismissedUpdate) }
        update?.takeIf { it != hiddenUpdate }?.let { v ->
            UpdateBanner(v, onUpdate = onOpenUpdates, onDismiss = { app.container.dismissedUpdate = v; hiddenUpdate = v })
        }
        WeekStrip(date, today, onSelect = { day = it.toString() })
        if (date != today) Text(stringResource(R.string.back_to_today), style = AppTheme.type.label, color = AppTheme.colors.accent,
            modifier = Modifier.clickable { day = today.toString() }.padding(vertical = Space[1]))
        // Re-checked every time Today comes back to the front (e.g. returning from the settings screen).
        var resumeTick by remember { mutableLongStateOf(0L) }
        LifecycleResumeEffect(Unit) { resumeTick = System.currentTimeMillis(); onPauseOrDispose { } }
        val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick = System.currentTimeMillis() }
        val needs = remember(resumeTick) { PermissionChecks.evaluate(context) }
        if (date == today) needs.filter { (n, ok) -> n.required && !ok }.forEach { (n, _) -> NeedCard(n, false) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) } }
        val list = doses
        val byId = meds.associateBy { it.med.id }
        when {
            list == null || medCount == null -> Unit // first frame: data is local and arrives within a frame, no spinner
            medCount == 0 -> EmptyState(
                com.medreminder.app.ui.components.MedIcons.Capsule, stringResource(R.string.empty_today_title), stringResource(R.string.empty_today_body),
                actionLabel = stringResource(R.string.action_add_medicine), onAction = onAddMedicine,
            )
            !stored -> {
                val plan = preview.orEmpty()
                if (plan.isEmpty()) EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.nothing_day_title), stringResource(R.string.nothing_day_body))
                else {
                    Text(stringResource(R.string.preview_note), style = AppTheme.type.bodySm, color = AppTheme.colors.textMuted)
                    plan.groupBy { daySection(hourOf(o = it.second.at.toEpochMilli())) }.forEach { (section, items) ->
                        DaySectionHeader(stringResource(section), items.size)
                        items.forEach { (m, o) ->
                            DoseCard(Format.time(o.at.toEpochMilli()), Format.medTitle(m.name, m.strength, m.strengthUnit), Format.amount(o.amount, m.doseUnit),
                                Format.meal(m.mealInstruction), byId[m.id]?.let(::frequency), false, DoseLook.Planned, m.doseUnit,
                                onClick = { onOpenMed(m.id) }, onPrimary = null, onSnooze = null, onMore = null)
                        }
                    }
                }
            }
            else -> {
                if (date == today) Hero(list, now, onTake = { scope.launch { repo.take(it, "today") } }, onSkip = { scope.launch { repo.skip(it, "today") } },
                    onSnooze = { ids -> scope.launch { repo.snooze(ids, 5) } }, onExtend = { ids, until -> scope.launch { repo.snoozeUntil(ids, until) } })
                val scheduled = list.filter { it.dose.scheduledAt != null }
                if (scheduled.isEmpty() && date != today) {
                    EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.nothing_day_title), stringResource(R.string.nothing_day_body))
                } else if (scheduled.isEmpty()) {
                    // BUG-001: a new medicine whose first dose is tomorrow must not look like it was never set up.
                    val next by remember(p?.id) { p?.let { repo.observeNextUpcoming(it.id, System.currentTimeMillis()) } ?: flowOf(null) }
                        .collectAsStateWithLifecycle(initialValue = null)
                    val n = next
                    if (n != null) EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.nothing_today_title),
                        stringResource(R.string.next_dose_on, Format.medTitle(n.medName, n.strength, n.strengthUnit), if (n.dose.localDate == today.plusDays(1).toString()) stringResource(R.string.tomorrow) else Format.dayLabel(n.dose.localDate), Format.time(n.dose.scheduledAt!!)),
                        actionLabel = stringResource(R.string.see_that_day), onAction = { day = n.dose.localDate })
                    else EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.nothing_today_title), stringResource(R.string.nothing_today_body))
                }
                val editable = !date.isAfter(today)
                if (scheduled.isNotEmpty()) {
                    val taken = scheduled.count { it.dose.status == DoseStatus.TAKEN }
                    val skipped = scheduled.count { it.dose.status == DoseStatus.SKIPPED || it.dose.status == DoseStatus.MISSED }
                    ProgressSummaryCard(stringResource(if (date == today) R.string.progress_today_title else R.string.progress_day_title),
                        taken, skipped, scheduled.size - taken - skipped, scheduled.size)
                }
                val ordered = scheduled.sortedBy { it.dose.scheduledAt }
                ordered.groupBy { daySection(hourOf(it.dose.scheduledAt!!)) }.forEach { (section, items) ->
                    DaySectionHeader(stringResource(section), items.size)
                    items.forEach { d ->
                        val isOpen = d.dose.status in DoseStatus.OPEN
                        val lk = look(d, now)
                        val m = byId[d.dose.medicationId]
                        val stock = m?.med?.takeIf { it.stockEnabled && it.stockQty != null }
                        val open = when {
                            isOpen && editable -> ({ logFor = d })
                            isEditable(d) -> ({ editFor = d })
                            else -> ({ onOpenMed(d.dose.medicationId) })
                        }
                        DoseCard(Format.time(d.dose.scheduledAt!!), Format.medTitle(d.medName, d.strength, d.strengthUnit),
                            Format.amount(d.dose.amount, d.doseUnit),
                            tag = Format.meal(d.mealInstruction) ?: statusTag(d, now),
                            extra = stock?.let { stringResource(R.string.stock_left, Format.num(it.stockQty!!)) } ?: m?.let(::frequency),
                            extraWarn = stock != null && stock.stockLowAt != null && stock.stockQty!! <= stock.stockLowAt,
                            look = lk, doseUnit = d.doseUnit,
                            onClick = open,
                            // the button takes the dose when it is due; otherwise it opens the same choice as tapping the card
                            onPrimary = if ((lk == DoseLook.Due || lk == DoseLook.Snoozed) && editable) ({ scope.launch { repo.take(listOf(d.dose.id), "today") }; Unit }) else open,
                            onSnooze = if ((lk == DoseLook.Due || lk == DoseLook.Snoozed) && date == today) ({ scope.launch { repo.snooze(listOf(d.dose.id), 5) }; Unit }) else null,
                            onMore = if (isOpen && editable) ({ menuFor = d }) else if (isEditable(d)) ({ editFor = d }) else null)
                    }
                }
                // As needed: PRN medicines, extra doses logged this day, and a way to log one more.
                val extras = list.filter { it.dose.scheduledAt == null }
                val prn = meds.filter { it.med.status == "active" && it.schedule?.schedule?.kind == "prn" }
                if (date == today || extras.isNotEmpty()) {
                    TodaySectionTitle(stringResource(R.string.as_needed_section))
                    val logLabel = stringResource(R.string.action_taken)
                    extras.forEach { d ->
                        AsNeededCard(Format.medTitle(d.medName, d.strength, d.strengthUnit),
                            stringResource(R.string.taken_at, Format.time(d.dose.actionAt ?: now)) + " · " + Format.amount(d.dose.amount, d.doseUnit),
                            d.doseUnit, Format.time(d.dose.actionAt ?: now), onClick = { editFor = d }, onLog = null, logLabel = logLabel)
                    }
                    if (date == today) prn.forEach { m ->
                        AsNeededCard(Format.medTitle(m.med.name, m.med.strength, m.med.strengthUnit), stringResource(R.string.as_needed_sub, Format.amount(1.0, m.med.doseUnit)),
                            m.med.doseUnit, null, onClick = { onOpenMed(m.med.id) }, onLog = { scope.launch { repo.logDose(m.med.id, 1.0) } }, logLabel = logLabel)
                    }
                    if (date == today) LogExtraButton(stringResource(R.string.log_extra)) { pickExtra = true }
                }
            }
        }
    }
    }
}

/** Doses older than this, still unanswered, are asked about when Today opens. Newer ones are the alarm's job. */
object CatchUp {
    /** Debug builds only: `--ei catch_up_after_min 1` on the launch intent shortens it for testing. */
    @Volatile var afterMs = 30 * 60_000L
}

private fun hourOf(o: Long) = java.time.Instant.ofEpochMilli(o).atZone(java.time.ZoneId.systemDefault()).hour

/** Tag above the name when there is no meal note: "Snoozed until 4:30 pm", "Alarm off", else nothing (the time chip says when). */
@Composable
private fun statusTag(d: DoseWithMed, now: Long): String? = when {
    d.dose.status == DoseStatus.TAKEN -> stringResource(R.string.taken_at, Format.time(d.dose.actionAt ?: now))
    d.dose.status == DoseStatus.SNOOZED -> stringResource(R.string.snoozed_until_time, Format.time(d.dose.fireAt ?: now))
    isMuted(d) -> stringResource(R.string.alarm_muted)
    else -> null
}

private fun frequency(m: com.medreminder.app.data.MedicationFull) = Format.scheduleSummary(m).substringBefore(" · ")

private fun doseDetail(d: DoseWithMed) = listOfNotNull(d.dose.scheduledAt?.let(Format::time), Format.amount(d.dose.amount, d.doseUnit), Format.meal(d.mealInstruction)).joinToString(" · ")

private fun look(d: DoseWithMed, now: Long) = when {
    d.dose.status == DoseStatus.TAKEN -> DoseLook.Taken
    d.dose.status == DoseStatus.SKIPPED -> DoseLook.Skipped
    d.dose.status == DoseStatus.MISSED -> DoseLook.Missed
    d.dose.status == DoseStatus.SNOOZED -> DoseLook.Snoozed
    isDue(d, now) -> DoseLook.Due
    else -> DoseLook.Open
}


/** "Log extra dose": pick any active medicine; it is recorded now and never counts against adherence. */
@Composable
private fun ExtraDosePicker(meds: List<com.medreminder.app.data.MedicationFull>, onPick: (com.medreminder.app.data.MedicationFull) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_extra_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space[2])) {
                meds.forEach { m -> OptionRow(Format.medTitle(m.med.name, m.med.strength, m.med.strengthUnit), false, { onPick(m) },
                    subtitle = Format.amount(m.schedule?.times?.firstOrNull()?.amount ?: 1.0, m.med.doseUnit)) }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Header(p: ProfileEntity?, title: String, dateLine: String, onSwitch: () -> Unit, onOpenSettings: () -> Unit, onAdd: (() -> Unit)?) {
    val app = LocalContext.current.applicationContext as App
    val profiles by app.container.repo.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    TodayHeader(title, dateLine, leading = p?.let { prof -> {
        // Whose day this is: their photo (or initial). Tap to switch when there are several people or pets.
        val (bg, fg) = avatarColors(AppTheme.colors, profiles.indexOfFirst { it.id == prof.id }.coerceAtLeast(0))
        val c = AppTheme.colors
        val switchDesc = stringResource(R.string.profile_switch, selfLabel(prof))
        com.medreminder.app.ui.components.Avatar(avatarLabel(prof), bg, size = 48.dp, fg = fg, photoId = prof.id,
            modifier = Modifier.border(2.dp, c.surface, androidx.compose.foundation.shape.CircleShape)
                .then(if (profiles.size > 1) Modifier.clickable(onClick = onSwitch).semantics { contentDescription = switchDesc } else Modifier))
    } }) {
        val scope = rememberCoroutineScope()
        val settings by app.container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
        val on = settings?.soundOn != false
        HeaderButton(if (on) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
            stringResource(if (on) R.string.sound_on else R.string.sound_off), onClick = { scope.launch { app.container.settings.setSoundOn(!on) } })
        HeaderButton(Icons.Outlined.Settings, stringResource(R.string.settings_title), onOpenSettings)
        onAdd?.let { HeaderButton(Icons.Rounded.Add, stringResource(R.string.action_add_medicine), it, accent = true) }
    }
}

private fun isMuted(d: DoseWithMed) = d.dose.kind == "scheduled" && d.dose.status == DoseStatus.UPCOMING && d.dose.fireAt == null

/** Long-press on an open dose: take now, skip, or mute / unmute just this alarm. */
@Composable
private fun DoseMenu(d: DoseWithMed, onOpenMed: () -> Unit, onDismiss: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as App).container.repo
    val scope = rememberCoroutineScope()
    fun go(block: suspend () -> Unit) { scope.launch { block() }; onDismiss() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text(Format.medTitle(d.medName, d.strength, d.strengthUnit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                com.medreminder.app.ui.components.OptionRow(stringResource(R.string.action_take_now), false, { go { repo.take(listOf(d.dose.id), "today") } })
                com.medreminder.app.ui.components.OptionRow(stringResource(R.string.action_skip), false, { go { repo.skip(listOf(d.dose.id), "today") } })
                com.medreminder.app.ui.components.OptionRow(stringResource(if (isMuted(d)) R.string.unmute_alarm else R.string.action_mute), false,
                    { go { repo.setMuted(d.dose.id, !isMuted(d)) } })
                com.medreminder.app.ui.components.OptionRow(stringResource(R.string.open_med), false, { onDismiss(); onOpenMed() })
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onDismiss) { androidx.compose.material3.Text(stringResource(R.string.cancel)) } },
    )
}

private fun isDue(d: DoseWithMed, now: Long) =
    d.dose.status == DoseStatus.RINGING || (d.dose.status == DoseStatus.UPCOMING && (d.dose.scheduledAt ?: Long.MAX_VALUE) <= now)

/**
 * Due mode: the doses ringing / due / snoozed now, counting down to the next ring.
 * Next mode: nothing due; counts down to the next upcoming dose today.
 */
@Composable
private fun Hero(
    list: List<DoseWithMed>, now: Long,
    onTake: (List<String>) -> Unit, onSkip: (List<String>) -> Unit, onSnooze: (List<String>) -> Unit,
    onExtend: (List<String>, Long) -> Unit,
) {
    // Due now wins; otherwise the earliest snoozed group; otherwise the next upcoming one.
    val dueNow = list.filter { isDue(it, now) }
    val snoozed = list.filter { it.dose.status == DoseStatus.SNOOZED }.let { s -> s.filter { it.dose.fireAt == s.minOfOrNull { x -> x.dose.fireAt ?: Long.MAX_VALUE } } }
    val active = dueNow.ifEmpty { snoozed }
    val isSnoozedGroup = dueNow.isEmpty() && snoozed.isNotEmpty()
    val next = list.filter { it.dose.status == DoseStatus.UPCOMING && (it.dose.scheduledAt ?: 0) > now }.minByOrNull { it.dose.scheduledAt!! }
    if (active.isEmpty()) return // nothing ringing: the time cards below say what is next
    val group = active.ifEmpty { next?.let { n -> list.filter { it.dose.status == DoseStatus.UPCOMING && it.dose.scheduledAt == n.dose.scheduledAt } } ?: emptyList() }
    if (group.isEmpty()) return
    val due = active.isNotEmpty()
    val ids = group.map { it.dose.id }
    val first = group.first()
    // When does the countdown end?
    val end = when {
        first.dose.status == DoseStatus.SNOOZED -> first.dose.fireAt ?: now
        first.dose.status == DoseStatus.RINGING -> first.dose.updatedAt + AlarmService.RING_MINUTES * 60_000L
        due -> now
        else -> first.dose.scheduledAt ?: now
    }
    val left = (end - now).coerceAtLeast(0)
    val window = if (due) AlarmService.RE_RING_MINUTES * 60_000L else 6 * 60 * 60_000L
    val remaining = if (left >= 3_600_000) "%d h %02d".format(left / 3_600_000, left / 60_000 % 60) else "%02d : %02d".format(left / 60_000, left / 1000 % 60)
    val mins = (left / 60_000).toInt(); val secs = (left / 1000 % 60).toInt()
    val a11y = pluralStringResource(R.plurals.minutes_left, mins, mins) + " " + pluralStringResource(R.plurals.seconds_left, secs, secs)
    ReminderHeroCard(
        prompt = when {
            isSnoozedGroup -> stringResource(R.string.hero_snoozed, Format.time(first.dose.fireAt ?: now))
            due -> stringResource(R.string.hero_due, Format.time(first.dose.scheduledAt ?: now))
            else -> stringResource(R.string.hero_next, Format.time(first.dose.scheduledAt ?: now))
        },
        remaining = remaining, remainingA11y = a11y,
        progress = (left.toFloat() / window).coerceIn(0f, 1f),
        medTitle = if (group.size == 1) Format.medTitle(first.medName, first.strength, first.strengthUnit) else stringResource(R.string.n_medicines, group.size),
        medDetail = if (group.size == 1) listOfNotNull(Format.amount(first.dose.amount, first.doseUnit), Format.meal(first.mealInstruction)).joinToString(" · ")
                    else group.joinToString(", ") { it.medName },
        medTime = Format.time(first.dose.scheduledAt ?: now),
        onAddMinute = { onExtend(ids, maxOf(end, now) + 60_000) },
        onSnooze = { if (due) onSnooze(ids) else onSkip(ids) },
        onTake = { onTake(ids) },
        snoozeLabel = stringResource(if (due) R.string.action_snooze_5 else R.string.action_skip),
        mascot = { MascotPlaceholder() },
    )
}

/** "Takewell 0.4.2 is available · Update · ✕" — shown on Today when the open-time check finds a newer release. */
@Composable
private fun UpdateBanner(version: String, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.heroStart, c.heroEnd)))
            .clickable(onClick = onUpdate).padding(start = Space[4], top = Space[3], bottom = Space[3], end = Space[1]),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = c.onHero, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Space[3]))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.update_available_title, version), style = AppTheme.type.title, color = c.onHero)
            Text(stringResource(R.string.update_banner_body), style = AppTheme.type.bodySm, color = c.onHero.copy(alpha = 0.85f))
        }
        Text(stringResource(R.string.update_banner_action), style = AppTheme.type.label, color = c.accent,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(c.surface).clickable(onClick = onUpdate).padding(horizontal = 14.dp, vertical = 8.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDismiss).semantics { contentDescription = "Close" }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, null, tint = c.onHero, modifier = Modifier.size(20.dp))
        }
    }
}
