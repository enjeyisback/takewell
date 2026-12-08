package com.medreminder.app.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.alarm.OemPermissions
import com.medreminder.app.data.AppSettings
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AppCard
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.SettingsRow
import com.medreminder.app.ui.components.SettingsRowKind
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch

/** S19 Settings. Values live in DataStore; the ringing service reads them each time it starts. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, checkUpdatesOnOpen: Boolean = false) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val store = app.container.settings
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors
    val s by store.flow.collectAsStateWithLifecycle(initialValue = AppSettings())
    var ringDialog by remember { mutableStateOf(false) }
    var styleDialog by remember { mutableStateOf(false) }
    var roundsDialog by remember { mutableStateOf(false) }
    var mealEdit by remember { mutableStateOf<Int?>(null) }
    var waterEdit by remember { mutableStateOf<Int?>(null) }
    var waterEveryDialog by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var licences by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val doneBackup = stringResource(R.string.backup_done); val doneRestore = stringResource(R.string.restore_done)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = app.container.repo.exportBackup()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } }
            }.onSuccess { message = doneBackup }.onFailure { message = it.message }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreUri = uri }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            scope.launch { store.setRingtone(uri?.toString()) }
        }
    }
    val toneTitle = remember(s.ringtoneUri) {
        s.ringtoneUri?.let { runCatching { RingtoneManager.getRingtone(context, Uri.parse(it))?.getTitle(context) }.getOrNull() }
    } ?: stringResource(R.string.tone_default)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = Space[5]), verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
            Spacer(Modifier.padding(start = Space[2]))
            Text(stringResource(R.string.settings_title), style = AppTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
        }

        Group(stringResource(R.string.appearance)) {
            val modes = listOf("system" to R.string.theme_system, "light" to R.string.theme_light, "dark" to R.string.theme_dark)
            SettingsRow(stringResource(R.string.theme), SettingsRowKind.Value,
                value = stringResource(modes.firstOrNull { it.first == s.themeMode }?.second ?: R.string.theme_system), onClick = { themeDialog = true })
            if (themeDialog) AlertDialog(
                onDismissRequest = { themeDialog = false },
                title = { Text(stringResource(R.string.theme)) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                    modes.forEach { (key, label) ->
                        OptionRow(stringResource(label), s.themeMode == key, { scope.launch { store.setThemeMode(key) }; themeDialog = false },
                            subtitle = if (key == "system") stringResource(R.string.theme_system_sub) else null)
                    }
                } },
                confirmButton = {}, dismissButton = { TextButton({ themeDialog = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }

        Group(stringResource(R.string.settings_alarm)) {
            SettingsRow(stringResource(R.string.reminder_style), SettingsRowKind.Value,
                value = stringResource(if (s.reminderStyle == "small") R.string.style_small else R.string.style_full), onClick = { styleDialog = true })
            SettingsRow(stringResource(R.string.alarm_sound), SettingsRowKind.Value, value = toneTitle, onClick = {
                picker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, s.ringtoneUri?.let(Uri::parse)))
            })
            VolumeRow()
            SettingsRow(stringResource(R.string.vibrate), SettingsRowKind.Toggle, checked = s.vibrate, onCheckedChange = { scope.launch { store.setVibrate(it) } })
            SettingsRow(stringResource(R.string.ring_for), SettingsRowKind.Value, subtitle = stringResource(R.string.ring_for_sub),
                value = Format.duration(s.ringMinutes.toLong()), onClick = { ringDialog = true })
            SettingsRow(stringResource(R.string.max_rounds), SettingsRowKind.Value, subtitle = stringResource(R.string.max_rounds_sub),
                value = s.maxRounds.toString(), onClick = { roundsDialog = true })
        }

        Group(stringResource(R.string.meal_times)) {
            listOf(R.string.meal_breakfast, R.string.meal_lunch, R.string.meal_dinner).forEachIndexed { i, res ->
                SettingsRow(stringResource(res), SettingsRowKind.Value,
                    value = runCatching { Format.localTime(java.time.LocalTime.parse(s.meals[i])) }.getOrDefault(s.meals.getOrNull(i).orEmpty()),
                    onClick = { mealEdit = i })
            }
        }

        Group(stringResource(R.string.water_reminders)) {
            fun water(on: Boolean? = null, every: Int? = null, from: String? = null, to: String? = null) = scope.launch {
                store.setWater(on, every, from, to); com.medreminder.app.alarm.WaterReminder.apply(context, store.current())
            }
            val fromT = runCatching { java.time.LocalTime.parse(s.waterFrom) }.getOrDefault(java.time.LocalTime.of(8, 0))
            val toT = runCatching { java.time.LocalTime.parse(s.waterTo) }.getOrDefault(java.time.LocalTime.of(21, 0))
            SettingsRow(stringResource(R.string.water_remind), SettingsRowKind.Toggle,
                subtitle = stringResource(R.string.water_remind_sub, com.medreminder.app.ui.health.WATER_GOAL_ML),
                checked = s.waterOn, onCheckedChange = { water(on = it) })
            if (s.waterOn) {
                SettingsRow(stringResource(R.string.water_every), SettingsRowKind.Value,
                    value = pluralStringResource(R.plurals.every_hours, s.waterEveryHours, s.waterEveryHours), onClick = { waterEveryDialog = true })
                SettingsRow(stringResource(R.string.water_from), SettingsRowKind.Value, value = Format.localTime(fromT), onClick = { waterEdit = 0 })
                SettingsRow(stringResource(R.string.water_to), SettingsRowKind.Value, value = Format.localTime(toT), onClick = { waterEdit = 1 })
            }
            if (waterEveryDialog) AlertDialog(
                onDismissRequest = { waterEveryDialog = false },
                title = { Text(stringResource(R.string.water_every)) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                    listOf(1, 2, 3, 4).forEach { h -> OptionRow(pluralStringResource(R.plurals.every_hours, h, h), s.waterEveryHours == h, { water(every = h); waterEveryDialog = false }) }
                } },
                confirmButton = {}, dismissButton = { TextButton({ waterEveryDialog = false }) { Text(stringResource(R.string.cancel)) } },
            )
            waterEdit?.let { which ->
                val t = if (which == 0) fromT else toT
                val state = androidx.compose.material3.rememberTimePickerState(t.hour, t.minute, android.text.format.DateFormat.is24HourFormat(context))
                AlertDialog(
                    onDismissRequest = { waterEdit = null },
                    confirmButton = { TextButton({
                        val v = "%02d:%02d".format(state.hour, state.minute)
                        if (which == 0) water(from = v) else water(to = v); waterEdit = null
                    }) { Text(stringResource(R.string.ok)) } },
                    dismissButton = { TextButton({ waterEdit = null }) { Text(stringResource(R.string.cancel)) } },
                    text = { androidx.compose.material3.TimePicker(state) },
                )
            }
        }

        Group(stringResource(R.string.settings_privacy)) {
            SettingsRow(stringResource(R.string.hide_names), SettingsRowKind.Toggle, subtitle = stringResource(R.string.hide_names_sub),
                checked = s.hideNames, onCheckedChange = { scope.launch { store.setHideNames(it) } })
        }

        Group(stringResource(R.string.settings_reliability)) {
            if (Build.VERSION.SDK_INT >= 31) SettingsRow(stringResource(R.string.perm_exact_title_short), SettingsRowKind.Navigation, onClick = {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
            })
            SettingsRow(stringResource(R.string.battery_opt), SettingsRowKind.Navigation, subtitle = stringResource(R.string.battery_opt_sub), onClick = {
                OemPermissions.open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            })
            if (OemPermissions.isXiaomi) {
                SettingsRow(stringResource(R.string.perm_miui_lock_title), SettingsRowKind.Navigation, onClick = { OemPermissions.open(context, OemPermissions.permissionEditor(context)) })
                SettingsRow(stringResource(R.string.perm_miui_autostart_title), SettingsRowKind.Navigation, onClick = { OemPermissions.open(context, OemPermissions.autostart()) })
            }
        }

        Group(stringResource(R.string.settings_updates)) { com.medreminder.app.update.UpdateRows(s, checkUpdatesOnOpen) }

        Group(stringResource(R.string.settings_about)) {
            SettingsRow(stringResource(R.string.backup), SettingsRowKind.Navigation, subtitle = stringResource(R.string.backup_sub),
                onClick = { exportLauncher.launch("medreminder-backup-${java.time.LocalDate.now()}.json") })
            SettingsRow(stringResource(R.string.restore), SettingsRowKind.Navigation, subtitle = stringResource(R.string.restore_sub),
                onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) })
            SettingsRow(stringResource(R.string.licences), SettingsRowKind.Navigation, onClick = { licences = true })
            SettingsRow(stringResource(R.string.delete_all), SettingsRowKind.Destructive, subtitle = stringResource(R.string.delete_all_sub), onClick = { confirmWipe = true })
        }
    }

    if (ringDialog) AlertDialog(
        onDismissRequest = { ringDialog = false },
        title = { Text(stringResource(R.string.ring_for)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
            listOf(1, 2, 5, 10).forEach { m -> OptionRow(Format.duration(m.toLong()), s.ringMinutes == m, { scope.launch { store.setRingMinutes(m) }; ringDialog = false }) }
        } },
        confirmButton = {}, dismissButton = { TextButton({ ringDialog = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (styleDialog) AlertDialog(
        onDismissRequest = { styleDialog = false },
        title = { Text(stringResource(R.string.reminder_style)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
            OptionRow(stringResource(R.string.style_full), s.reminderStyle != "small", { scope.launch { store.setReminderStyle("full") }; styleDialog = false }, subtitle = stringResource(R.string.style_full_sub))
            OptionRow(stringResource(R.string.style_small), s.reminderStyle == "small", { scope.launch { store.setReminderStyle("small") }; styleDialog = false }, subtitle = stringResource(R.string.style_small_sub))
        } },
        confirmButton = {}, dismissButton = { TextButton({ styleDialog = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (roundsDialog) AlertDialog(
        onDismissRequest = { roundsDialog = false },
        title = { Text(stringResource(R.string.max_rounds)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
            (1..5).forEach { n -> OptionRow(n.toString(), s.maxRounds == n, { scope.launch { store.setMaxRounds(n) }; roundsDialog = false }) }
        } },
        confirmButton = {}, dismissButton = { TextButton({ roundsDialog = false }) { Text(stringResource(R.string.cancel)) } },
    )
    mealEdit?.let { i ->
        val t = runCatching { java.time.LocalTime.parse(s.meals[i]) }.getOrDefault(java.time.LocalTime.NOON)
        val state = androidx.compose.material3.rememberTimePickerState(t.hour, t.minute, android.text.format.DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { mealEdit = null },
            confirmButton = { TextButton({
                val m = s.meals.toMutableList().also { it[i] = "%02d:%02d".format(state.hour, state.minute) }
                scope.launch { store.setMeals(m) }; mealEdit = null
            }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton({ mealEdit = null }) { Text(stringResource(R.string.cancel)) } },
            text = { androidx.compose.material3.TimePicker(state) },
        )
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_body)) },
            confirmButton = { TextButton({
                restoreUri = null
                scope.launch {
                    runCatching {
                        val json = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.bufferedReader().readText() }
                        app.container.repo.restoreBackup(json)
                    }.onSuccess { message = doneRestore }.onFailure { message = it.message }
                }
            }) { Text(stringResource(R.string.restore), color = c.danger) } },
            dismissButton = { TextButton({ restoreUri = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    message?.let { m -> AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton({ message = null }) { Text(stringResource(R.string.ok)) } }) }
    if (licences) AlertDialog(
        onDismissRequest = { licences = false },
        title = { Text(stringResource(R.string.licences)) },
        text = {
            val text = remember {
                context.assets.list("licenses").orEmpty().sorted().joinToString("\n\n————\n\n") { f ->
                    f.removeSuffix("-OFL.txt") + "\n\n" + context.assets.open("licenses/$f").bufferedReader().readText()
                }
            }
            Text(text, style = AppTheme.type.bodySm, modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()))
        },
        confirmButton = { TextButton({ licences = false }) { Text(stringResource(R.string.ok)) } },
    )
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text(stringResource(R.string.delete_all_confirm_title)) },
        text = { Text(stringResource(R.string.delete_all_confirm_body)) },
        confirmButton = { TextButton({
            scope.launch { app.container.repo.deleteAll(); store.clear(); com.medreminder.app.ui.components.AvatarPhotos.clearAll(context); app.container.repo.ensureSelf(); confirmWipe = false; onBack() }
        }) { Text(stringResource(R.string.delete_all), color = c.danger) } },
        dismissButton = { TextButton({ confirmWipe = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = AppTheme.type.label, color = AppTheme.colors.textMuted, modifier = Modifier.padding(start = Space[1]).semantics { heading() })
    AppCard(padding = 0.dp) { content() }
}

/** The phone's alarm-stream volume: the stream every alarm app rings on. */
@Composable
private fun VolumeRow() {
    val context = LocalContext.current
    val am = remember { context.getSystemService(AudioManager::class.java) }
    val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
    var v by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_ALARM).toFloat()) }
    val c = AppTheme.colors
    val label = stringResource(R.string.alarm_volume)
    Column(Modifier.padding(horizontal = Space[4], vertical = Space[2])) {
        Text(label, style = AppTheme.type.body, color = c.text)
        Slider(
            value = v, valueRange = 1f..max.toFloat(),
            onValueChange = { v = it; am.setStreamVolume(AudioManager.STREAM_ALARM, Math.round(it), 0) },
            onValueChangeFinished = { am.setStreamVolume(AudioManager.STREAM_ALARM, Math.round(v), AudioManager.FLAG_PLAY_SOUND) },
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surfaceSunken2),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
