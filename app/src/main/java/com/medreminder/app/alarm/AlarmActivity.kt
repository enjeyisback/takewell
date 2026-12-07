package com.medreminder.app.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Text
import com.medreminder.app.ui.components.OptionRow
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AlarmActionButton
import com.medreminder.app.ui.components.AlarmActionKind
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** S09: full-screen alarm over the lock screen. Always dark. Closes itself when nothing is ringing. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        val repo = (application as App).container.repo
        fun act(block: suspend (List<String>) -> Unit) = lifecycleScope.launch {
            val ids = repo.observeRinging().first().map { it.dose.id }
            block(ids)
            finish()
        }
        setContent {
            AppTheme(darkTheme = true) {
                val ringing by repo.observeRinging().collectAsStateWithLifecycle(initialValue = null)
                val settings by (application as App).container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
                val locked = getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
                LaunchedEffect(ringing) { if (ringing?.isEmpty() == true) finish() }
                AlarmScreen(
                    ringing.orEmpty(),
                    hideNames = settings?.hideNames == true && locked,
                    meals = settings?.meals ?: com.medreminder.app.data.AppSettings().meals,
                    onTake = { act { repo.take(it, "alarm") } },
                    onSnooze = { minutes -> act { repo.snooze(it, minutes) } },
                    onSnoozeUntil = { until -> act { repo.snoozeUntil(it, until) } },
                    onSkip = { act { repo.skip(it, "alarm") } },
                )
            }
        }
    }
}

@Composable
private fun AlarmScreen(ringing: List<DoseWithMed>, hideNames: Boolean, meals: List<String>, onTake: () -> Unit, onSnooze: (Int) -> Unit, onSnoozeUntil: (Long) -> Unit, onSkip: () -> Unit) {
    var picker by remember { mutableStateOf(false) }
    val c = AppTheme.colors
    var busy by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    Column(
        Modifier.fillMaxSize().background(c.alarmBg).safeDrawingPadding().padding(Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[3]),
    ) {
        Spacer(Modifier.height(Space[6]))
        // Big digits, small am/pm: the mono face otherwise leaves a wide gap before the suffix.
        val clock = Format.time(ringing.firstOrNull()?.dose?.scheduledAt ?: now)
        val split = Regex("""^([0-9:.]+)\s*(.*)$""").find(clock)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(split?.groupValues?.get(1) ?: clock, style = AppTheme.type.alarmTime, color = c.onAlarm)
            split?.groupValues?.get(2)?.takeIf { it.isNotBlank() }?.let {
                Text(" $it", style = AppTheme.type.headline, color = c.onAlarm, modifier = Modifier.padding(bottom = Space[2]))
            }
        }
        Text(
            pluralStringResource(R.plurals.alarm_title, maxOf(ringing.size, 1), maxOf(ringing.size, 1)),
            style = AppTheme.type.headline, color = c.onAlarm,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
        if (hideNames) Text(stringResource(R.string.unlock_to_see), style = AppTheme.type.body, color = c.onAlarmMuted)
        else ringing.forEach { d ->
            Text((if (d.profileIsSelf) "" else "${d.profileName}: ") + Format.medLine(d), style = AppTheme.type.body, color = c.onAlarmMuted)
        }
        Spacer(Modifier.weight(1f))
        AlarmActionButton(stringResource(if (ringing.size > 1) R.string.action_took_them else R.string.action_took_it), AlarmActionKind.Take,
            { busy = true; onTake() }, icon = Icons.Rounded.Check, enabled = !busy)
        AlarmActionButton(stringResource(R.string.action_snooze), AlarmActionKind.Snooze, { picker = true }, icon = Icons.Rounded.Snooze, enabled = !busy)
        AlarmActionButton(stringResource(R.string.action_skip_this_time), AlarmActionKind.Skip, { busy = true; onSkip() }, enabled = !busy)
    }
    if (picker) SnoozePicker(meals = meals, onPick = { busy = true; picker = false; onSnooze(it) }, onUntil = { busy = true; picker = false; onSnoozeUntil(it) }, onDismiss = { picker = false })
}

/** S10: how long to snooze. Times are minutes; "until" opens a clock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnoozePicker(meals: List<String>, onPick: (Int) -> Unit, onUntil: (Long) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var clock by remember { mutableStateOf(false) }
    if (!clock) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.snooze_for)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                    listOf(5, 10, 15, 30, 60).forEach { m ->
                        OptionRow(Format.duration(m.toLong()), false, { onPick(m) })
                    }
                    // After a meal: 30 min after the start of the next meal time (Settings → Meal times).
                    val afterMeal = remember(meals) {
                        val zone = java.time.ZoneId.systemDefault()
                        val now = java.time.ZonedDateTime.now(zone)
                        meals.mapNotNull { runCatching { java.time.LocalTime.parse(it) }.getOrNull() }
                            .flatMap { listOf(now.with(it), now.with(it).plusDays(1)) }
                            .map { it.plusMinutes(30) }.filter { it.isAfter(now.plusMinutes(5)) }.minOrNull()
                    }
                    afterMeal?.let { at -> OptionRow(stringResource(R.string.snooze_after_meal, Format.time(at.toInstant().toEpochMilli())), false, { onUntil(at.toInstant().toEpochMilli()) }) }
                    OptionRow(stringResource(R.string.snooze_until), false, { clock = true })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
    } else {
        val start = java.time.LocalTime.now().plusMinutes(30)
        val state = rememberTimePickerState(start.hour, start.minute, android.text.format.DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton({
                    val zone = java.time.ZoneId.systemDefault()
                    var at = java.time.LocalDate.now().atTime(state.hour, state.minute).atZone(zone)
                    if (!at.toInstant().isAfter(java.time.Instant.now())) at = at.plusDays(1)
                    onUntil(at.toInstant().toEpochMilli())
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
}
