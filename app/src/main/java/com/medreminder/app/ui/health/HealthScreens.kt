package com.medreminder.app.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.HealthKind
import com.medreminder.app.data.HealthReadingEntity
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.BarChart
import com.medreminder.app.ui.components.ButtonSize
import com.medreminder.app.ui.components.ButtonVariant
import com.medreminder.app.ui.components.ChartCard
import com.medreminder.app.ui.components.ChoiceChips
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.IconButtonStyle
import com.medreminder.app.ui.components.LineChart
import com.medreminder.app.ui.components.PersonRow
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.VitalTile
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

const val WATER_GOAL_ML = 2000

@Composable
fun HealthKind.label(): String = stringResource(when (this) {
    HealthKind.Water -> R.string.h_water; HealthKind.Mood -> R.string.h_mood; HealthKind.Sleep -> R.string.h_sleep
    HealthKind.BloodPressure -> R.string.h_bp; HealthKind.Glucose -> R.string.h_glucose; HealthKind.HbA1c -> R.string.h_hba1c
    HealthKind.Weight -> R.string.h_weight; HealthKind.Temperature -> R.string.h_temp; HealthKind.SpO2 -> R.string.h_spo2
})

@Composable
private fun moodWord(v: Int) = stringResource(listOf(R.string.mood_1, R.string.mood_2, R.string.mood_3, R.string.mood_4, R.string.mood_5)[(v - 1).coerceIn(0, 4)])

/** "118/76 mmHg", "7.5 h", "94 mg/dL" */
fun valueText(r: HealthReadingEntity): String = when (r.kind) {
    "bp" -> "${Format.num(r.value)}/${Format.num(r.value2 ?: 0.0)} ${r.unit}"
    "sleep" -> { val m = Math.round(r.value * 60); "${m / 60}h ${"%02d".format(m % 60)}m" }
    "mood" -> Format.num(r.value)
    else -> "${Format.num(r.value)} ${r.unit}"
}

/** S13 Health: water, mood, sleep and vitals for the active profile. */
@Composable
fun HealthScreen(onViewAll: (HealthKind) -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val health = app.container.health
    val scope = rememberCoroutineScope()
    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val today = remember { app.container.repo.today() }
    val week by remember(profile?.id) { profile?.let { health.observeRange(it.id, today.minusDays(6), today) } ?: flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val month by remember(profile?.id) { profile?.let { health.observeRange(it.id, today.minusDays(89), today) } ?: flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var logging by remember { mutableStateOf<HealthKind?>(null) }
    val p = profile ?: return
    val locale = Locale.getDefault()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[4]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        ScreenHeader(stringResource(R.string.tab_health))

        // Water: sum per day, goal line via bar colour.
        val water = days.map { d -> week.filter { it.kind == "water" && it.localDate == d.toString() }.sumOf { it.value }.toFloat() }
        ChartCard(stringResource(R.string.h_water_title), stringResource(R.string.h_water_today, water.last().toInt(), WATER_GOAL_ML), { onViewAll(HealthKind.Water) }) {
            BarChart(water, days.map { it.dayOfWeek.getDisplayName(TextStyle.NARROW, locale) }, listOf(0, WATER_GOAL_ML * 3 / 4, WATER_GOAL_ML * 3 / 2),
                a11y = stringResource(R.string.h_water_a11y, water.joinToString(", ") { it.toInt().toString() }), goal = WATER_GOAL_ML / 2f)
            Spacer(Modifier.height(Space[3]))
            Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
                listOf(250, 500).forEach { ml ->
                    AppButton("+$ml ml", { scope.launch { health.log(p.id, HealthKind.Water, ml.toDouble()) } }, variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
                }
            }
        }

        // Mood: latest per day for the week, 1..5.
        val moodByDay = days.mapNotNull { d -> week.filter { it.kind == "mood" && it.localDate == d.toString() }.maxByOrNull { it.measuredAt }?.let { d to it.value.toFloat() } }
        val moodToday = moodByDay.lastOrNull()?.takeIf { it.first == today }?.second?.toInt()
        ChartCard(stringResource(R.string.h_mood), moodToday?.let { stringResource(R.string.h_mood_today, moodWord(it)) } ?: stringResource(R.string.h_mood_ask), { onViewAll(HealthKind.Mood) }) {
            LineChart(moodByDay.map { it.second }, moodByDay.map { "${it.first.monthValue}/${it.first.dayOfMonth}" }, listOf(1, 3, 5),
                a11y = if (moodByDay.size < 2) stringResource(R.string.h_mood_need_two) else stringResource(R.string.h_mood_a11y))
            Spacer(Modifier.height(Space[3]))
            ChoiceChips((1..5).map { moodWord(it) }, { it + 1 == moodToday }, { i -> scope.launch { health.log(p.id, HealthKind.Mood, (i + 1).toDouble()) } })
        }

        // Sleep & vitals: latest reading of each; tap to log.
        val vitals = listOf(HealthKind.Sleep, HealthKind.BloodPressure, HealthKind.Glucose, HealthKind.HbA1c, HealthKind.Weight, HealthKind.Temperature, HealthKind.SpO2)
        ChartCard(stringResource(R.string.h_vitals), stringResource(R.string.h_vitals_sub), null) {
            vitals.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space[2]), modifier = Modifier.padding(bottom = Space[2])) {
                    row.forEach { k ->
                        val last = month.filter { it.kind == k.key }.maxByOrNull { it.measuredAt }
                        VitalTile(k.label(), last?.let(::valueText) ?: "—", Modifier.weight(1f), onClick = { logging = k })
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    logging?.let { k -> LogReadingDialog(k, onDismiss = { logging = null }, onHistory = { logging = null; onViewAll(k) },
        onSave = { v, v2 -> scope.launch { health.log(p.id, k, v, v2) }; logging = null }) }
}

@Composable
private fun LogReadingDialog(kind: HealthKind, onDismiss: () -> Unit, onHistory: () -> Unit, onSave: (Double, Double?) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val va = a.replace(',', '.').toDoubleOrNull()
    val vb = b.replace(',', '.').toDoubleOrNull()
    val filled = va != null && (!kind.twoValues || vb != null)
    val ok = filled && kind.isPlausible(va!!, vb)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.h_log_title, kind.label())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                if (kind.twoValues) {
                    AppTextField(a, { a = it }, stringResource(R.string.h_systolic), Modifier.fillMaxWidth(), suffix = kind.unit, keyboardOptions = kb)
                    AppTextField(b, { b = it }, stringResource(R.string.h_diastolic), Modifier.fillMaxWidth(), suffix = kind.unit, keyboardOptions = kb)
                } else {
                    AppTextField(a, { a = it }, kind.label(), Modifier.fillMaxWidth(), suffix = if (kind == HealthKind.Sleep) "h" else kind.unit, keyboardOptions = kb,
                        placeholder = if (kind == HealthKind.Sleep) "7.5" else null)
                }
                if (filled && !ok) Text(
                    if (kind.twoValues) stringResource(R.string.h_err_bp, Format.num(kind.range.start), Format.num(kind.range.endInclusive), Format.num(kind.range2!!.start), Format.num(kind.range2.endInclusive))
                    else stringResource(R.string.h_err_range, Format.num(kind.range.start), Format.num(kind.range.endInclusive), kind.unit),
                    style = AppTheme.type.bodySm, color = AppTheme.colors.danger)
            }
        },
        confirmButton = { TextButton({ onSave(va!!, vb) }, enabled = ok) { Text(stringResource(R.string.save)) } },
        dismissButton = { Row { TextButton(onHistory) { Text(stringResource(R.string.h_history_short)) }; TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } } },
    )
}

/** S14 history for one kind: newest first, delete a wrong entry. */
@Composable
fun HealthHistoryScreen(kindKey: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val health = app.container.health
    val scope = rememberCoroutineScope()
    val kind = HealthKind.of(kindKey)
    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val list by remember(profile?.id) { profile?.let { health.observeKind(it.id, kind) } ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = Space[5]), verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
            Spacer(Modifier.padding(start = Space[2]))
            Text(kind.label(), style = AppTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
        }
        if (list.isEmpty()) Text(stringResource(R.string.h_none), style = AppTheme.type.bodySm, color = c.textMuted)
        else GroupedList(rows = list.map { r -> {
            PersonRow(
                if (kind == HealthKind.Mood) moodWord(r.value.toInt()) else valueText(r),
                Format.dayLabel(r.localDate) + " · " + Format.time(r.measuredAt),
                avatar = {}, onClick = {},
                trailing = { AppIconButton(Icons.Rounded.Delete, stringResource(R.string.delete), { scope.launch { health.delete(r.id) } }, style = IconButtonStyle.Tonal) },
            )
        } })
        Spacer(Modifier.height(8.dp))
    }
}

