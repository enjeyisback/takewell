package com.medreminder.app.ui.today

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

/** S02 Today: hero for the due (or next) dose, then the day's doses. Live from Room. */
@Composable
fun TodayScreen(onAddMedicine: () -> Unit, onOpenMed: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val repo = app.container.repo
    val scope = rememberCoroutineScope()

    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val p = profile
    val today = remember { repo.today() }
    val doses by remember(p?.id) { p?.let { repo.observeDay(it.id, today) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val medCount by remember(p?.id) { p?.let { repo.observeMedCount(it.id) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val meds by remember(p?.id) { p?.let { repo.observeMeds(it.id) } ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[4]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        var switching by remember { mutableStateOf(false) }
        var menuFor by remember { mutableStateOf<DoseWithMed?>(null) }
        menuFor?.let { d -> DoseMenu(d, onDismiss = { menuFor = null }) }
        Header(p, onSwitch = { switching = true })
        if (switching) ProfileSwitcher(onDismiss = { switching = false })
        // Re-checked every time Today comes back to the front (e.g. returning from the settings screen).
        var resumeTick by remember { mutableLongStateOf(0L) }
        LifecycleResumeEffect(Unit) { resumeTick = System.currentTimeMillis(); onPauseOrDispose { } }
        val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick = System.currentTimeMillis() }
        val needs = remember(resumeTick) { PermissionChecks.evaluate(context) }
        needs.filter { (n, ok) -> n.required && !ok }.forEach { (n, _) -> NeedCard(n, false) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) } }
        val list = doses
        when {
            list == null || medCount == null -> Unit // first frame: data is local and arrives within a frame, no spinner
            medCount == 0 -> EmptyState(
                Icons.Rounded.Medication, stringResource(R.string.empty_today_title), stringResource(R.string.empty_today_body),
                actionLabel = stringResource(R.string.action_add_medicine), onAction = onAddMedicine,
            )
            else -> {
                Hero(list, now, onTake = { scope.launch { repo.take(it, "today") } }, onSkip = { scope.launch { repo.skip(it, "today") } },
                    onSnooze = { ids -> scope.launch { repo.snooze(ids, 5) } }, onExtend = { ids, until -> scope.launch { repo.snoozeUntil(ids, until) } })
                val taken = list.count { it.dose.status == DoseStatus.TAKEN }
                SectionHeader(stringResource(R.string.today_doses), trailingText = stringResource(R.string.today_progress, taken, list.size))
                if (list.isEmpty()) {
                    EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.nothing_today_title), stringResource(R.string.nothing_today_body))
                } else {
                    GroupedList(rows = list.map { d -> { DoseRow(rowModel(d, now), onClick = { onOpenMed(d.dose.medicationId) }, onTake = { scope.launch { repo.take(listOf(d.dose.id), "today") } },
                        onLongClick = if (d.dose.status in DoseStatus.OPEN) ({ menuFor = d }) else null, moreLabel = stringResource(R.string.dose_more)) } })
                }
                val prn = meds.filter { it.med.status == "active" && it.schedule?.schedule?.kind == "prn" }
                if (prn.isNotEmpty()) {
                    SectionHeader(stringResource(R.string.as_needed_section))
                    GroupedList(rows = prn.map { m -> {
                        val amount = 1.0
                        DoseRow(
                            DoseRowModel(Format.medTitle(m.med.name, m.med.strength, m.med.strengthUnit), stringResource(R.string.as_needed_sub, Format.amount(amount, m.med.doseUnit)),
                                ChipStatus.Upcoming, DoseTrailing.CheckButton),
                            onClick = { onOpenMed(m.med.id) }, onTake = { scope.launch { repo.logDose(m.med.id, amount) } },
                        )
                    } })
                }
            }
        }
    }
}

@Composable
private fun Header(p: ProfileEntity?, onSwitch: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val profiles by app.container.repo.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    Row(Modifier.fillMaxWidth().padding(top = Space[4]), verticalAlignment = Alignment.CenterVertically) {
        if (p != null) {
            val (bg, _) = avatarColors(AppTheme.colors, profiles.indexOfFirst { it.id == p.id }.coerceAtLeast(0))
            ProfilePill(selfLabel(p), avatarLabel(p), bg, onClick = onSwitch)
        }
        Spacer(Modifier.weight(1f))
        val scope = rememberCoroutineScope()
        val settings by app.container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
        val on = settings?.soundOn != false
        AppIconButton(if (on) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
            stringResource(if (on) R.string.sound_on else R.string.sound_off), onClick = { scope.launch { app.container.settings.setSoundOn(!on) } })
    }
}

private fun isMuted(d: DoseWithMed) = d.dose.kind == "scheduled" && d.dose.status == DoseStatus.UPCOMING && d.dose.fireAt == null

/** Long-press on an open dose: take now, skip, or mute / unmute just this alarm. */
@Composable
private fun DoseMenu(d: DoseWithMed, onDismiss: () -> Unit) {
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
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onDismiss) { androidx.compose.material3.Text(stringResource(R.string.cancel)) } },
    )
}

private fun isDue(d: DoseWithMed, now: Long) =
    d.dose.status == DoseStatus.RINGING || (d.dose.status == DoseStatus.UPCOMING && (d.dose.scheduledAt ?: Long.MAX_VALUE) <= now)

@Composable
private fun rowModel(d: DoseWithMed, now: Long): DoseRowModel {
    val title = Format.medTitle(d.medName, d.strength, d.strengthUnit)
    val time = d.dose.scheduledAt?.let(Format::time).orEmpty()
    val detail = listOfNotNull(time, Format.amount(d.dose.amount, d.doseUnit), Format.meal(d.mealInstruction)).joinToString(" · ")
    return when {
        d.dose.status == DoseStatus.TAKEN -> DoseRowModel(title, stringResource(R.string.taken_at, Format.time(d.dose.actionAt ?: now)), ChipStatus.Taken, DoseTrailing.Pill)
        d.dose.status == DoseStatus.SKIPPED -> DoseRowModel(title, detail, ChipStatus.Skipped, DoseTrailing.Pill)
        d.dose.status == DoseStatus.MISSED -> DoseRowModel(title, detail, ChipStatus.Missed, DoseTrailing.Pill)
        d.dose.status == DoseStatus.SNOOZED -> DoseRowModel(title, stringResource(R.string.snoozed_until_time, Format.time(d.dose.fireAt ?: now)), ChipStatus.Snoozed, DoseTrailing.CheckButton)
        isDue(d, now) -> DoseRowModel(title, detail, ChipStatus.Due, DoseTrailing.CheckButton)
        isMuted(d) -> DoseRowModel(title, stringResource(R.string.alarm_muted) + " · " + detail, ChipStatus.Upcoming, DoseTrailing.Time, time = time)
        else -> DoseRowModel(title, detail, ChipStatus.Upcoming, DoseTrailing.Time, time = time)
    }
}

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
    val a11y = stringResource(R.string.countdown_a11y, left / 60_000, left / 1000 % 60)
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
