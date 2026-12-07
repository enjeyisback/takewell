package com.medreminder.app.ui.addmed

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.MedicationFull
import com.medreminder.app.data.NewMedication
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.ButtonSize
import com.medreminder.app.ui.components.ButtonVariant
import com.medreminder.app.ui.components.ChoiceChips
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.PillTabs
import com.medreminder.app.ui.components.SettingsRow
import com.medreminder.app.ui.components.SettingsRowKind
import com.medreminder.app.ui.components.StepHeader
import com.medreminder.app.ui.components.Stepper
import com.medreminder.app.ui.components.TimeChip
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch
import java.time.LocalTime

private val STRENGTH_UNITS = listOf("mg", "mcg", "g", "ml", "IU")
private val DOSE_UNITS = listOf("tablet", "capsule", "ml", "drop", "puff", "unit")
private val MEALS = listOf("none", "before_meal", "with_meal", "after_meal", "empty_stomach")
private val INTERVAL_KINDS = listOf("every_n_hours", "every_n_days", "every_n_weeks", "every_n_months")
private val DEFAULT_TIMES = listOf(listOf("08:00"), listOf("08:00", "20:00"), listOf("08:00", "14:00", "20:00"), listOf("08:00", "12:00", "16:00", "20:00"))

/** Everything the form edits, so "edit" is just "prefill from the stored medicine". */
private data class Form(
    val name: String = "",
    val strength: String = "",
    val strengthUnit: Int = 0,
    val doseUnit: Int = 0,
    val tab: Int = 0,                 // 0 daily, 1 periodic, 2 as needed
    val perDay: Int = 0,              // 0..3 => 1, 2, 3, more than 3
    val periodic: Int = 0,            // 0 every N <unit>, 1 specific days, 2 cycle
    val intervalN: Double = 2.0,
    val intervalUnit: Int = 1,        // 0 hours, 1 days, 2 weeks, 3 months
    val weekdays: List<Boolean> = listOf(true, true, true, true, true, false, false),
    val cycleOn: Double = 21.0,
    val cycleOff: Double = 7.0,
    val times: List<LocalTime> = DEFAULT_TIMES[0].map(LocalTime::parse),
    val amount: Double = 1.0,
    val perTime: Map<LocalTime, Double> = emptyMap(),   // amount overrides for specific times
    val taper: Boolean = false,
    val steps: List<Pair<Double, Double>> = listOf(3.0 to 2.0, 3.0 to 1.0), // (days, amount)
    val meal: Int = 0,
    val notes: String = "",
    val stock: Boolean = false,
    val stockQty: String = "",
    val stockLow: Double = 7.0,
    val keepSpacing: Boolean = false,
) {
    val kind get() = when (tab) { 2 -> "prn"; 0 -> "daily"; else -> listOf(INTERVAL_KINDS[intervalUnit], "weekdays", "cycle")[periodic] }
    val hourly get() = kind == "every_n_hours"
    fun amountAt(t: LocalTime) = perTime[t] ?: amount
    fun mask() = weekdays.foldIndexed(0) { i, acc, on -> if (on) acc or (1 shl i) else acc }

    fun toNew() = NewMedication(
        name = name, strength = strength.replace(',', '.').toDoubleOrNull(),
        strengthUnit = strength.replace(',', '.').toDoubleOrNull()?.let { STRENGTH_UNITS[strengthUnit] },
        doseUnit = DOSE_UNITS[doseUnit], mealInstruction = MEALS[meal], kind = kind,
        times = when { tab == 2 -> emptyList(); hourly -> listOf(times.min().let { it to amountAt(it) }); else -> times.distinct().sorted().map { it to amountAt(it) } },
        steps = if (taper && tab != 2) steps.map { (d, a) -> d.toInt() to a } else emptyList(),
        weekdaysMask = if (kind == "weekdays") mask() else null,
        intervalN = if (kind in INTERVAL_KINDS) intervalN.toInt() else null,
        cycleOn = if (kind == "cycle") cycleOn.toInt() else null,
        cycleOff = if (kind == "cycle") cycleOff.toInt() else null,
        keepDoseSpacing = keepSpacing && tab == 0 && times.size > 1,
        notes = notes, stockEnabled = stock, stockQty = stockQty.replace(',', '.').toDoubleOrNull(), stockLowAt = stockLow,
    )

    companion object {
        fun from(m: MedicationFull): Form {
            val s = m.schedule?.schedule
            val times = m.schedule?.times.orEmpty().sortedBy { it.localTime }
            val kind = s?.kind ?: "daily"
            return Form(
                name = m.med.name,
                strength = m.med.strength?.let(Format::num).orEmpty(),
                strengthUnit = STRENGTH_UNITS.indexOf(m.med.strengthUnit).coerceAtLeast(0),
                doseUnit = DOSE_UNITS.indexOf(m.med.doseUnit).coerceAtLeast(0),
                tab = when (kind) { "prn" -> 2; "daily" -> 0; else -> 1 },
                perDay = (times.size - 1).coerceIn(0, 3),
                periodic = when (kind) { "weekdays" -> 1; "cycle" -> 2; else -> 0 },
                intervalUnit = INTERVAL_KINDS.indexOf(kind).let { if (it < 0) 1 else it },
                intervalN = (s?.intervalN ?: 2).toDouble(),
                weekdays = s?.weekdaysMask?.let { mask -> List(7) { mask and (1 shl it) != 0 } } ?: Form().weekdays,
                cycleOn = (s?.cycleOnDays ?: 21).toDouble(), cycleOff = (s?.cycleOffDays ?: 7).toDouble(),
                times = times.map { LocalTime.parse(it.localTime) }.ifEmpty { Form().times },
                amount = times.firstOrNull()?.amount ?: 1.0,
                perTime = times.associate { LocalTime.parse(it.localTime) to it.amount }.filterValues { it != (times.firstOrNull()?.amount ?: 1.0) },
                taper = m.schedule?.steps.orEmpty().isNotEmpty(),
                steps = m.schedule?.steps.orEmpty().sortedBy { it.stepOrder }.map { it.durationDays.toDouble() to it.amount }.ifEmpty { Form().steps },
                meal = MEALS.indexOf(m.med.mealInstruction).coerceAtLeast(0),
                notes = m.med.notes.orEmpty(),
                keepSpacing = s?.keepDoseSpacing ?: false,
                stock = m.med.stockEnabled, stockQty = m.med.stockQty?.let(Format::num).orEmpty(), stockLow = m.med.stockLowAt ?: 7.0,
            )
        }
    }
}

/** S04–S06: add or edit a medicine. Edit replaces the schedule from now on; past doses keep their history. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicationScreen(medId: String? = null, onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val repo = app.container.repo
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors

    var f by remember { mutableStateOf(if (medId == null) Form() else null) }
    LaunchedEffect(medId) { if (medId != null) f = repo.getMed(medId)?.let(Form::from) ?: Form() }
    val form = f ?: return

    var editing by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }

    val strengthBad = form.strength.isNotBlank() && form.strength.replace(',', '.').toDoubleOrNull() == null
    val stockBad = form.stock && form.stockQty.replace(',', '.').toDoubleOrNull() == null
    val daysBad = form.kind == "weekdays" && form.weekdays.none { it }
    val valid = form.name.isNotBlank() && !strengthBad && !stockBad && !daysBad

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        StepHeader(1, 1, onBack = onDone)
        Text(stringResource(if (medId == null) R.string.add_title else R.string.edit_title), style = AppTheme.type.headlineLg, color = c.text, modifier = Modifier.semantics { heading() })

        AppTextField(form.name, { f = form.copy(name = it) }, stringResource(R.string.field_name), Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.field_name_hint), error = if (showErrors && form.name.isBlank()) stringResource(R.string.err_name) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        AppTextField(form.strength, { f = form.copy(strength = it) }, stringResource(R.string.field_strength), Modifier.fillMaxWidth(),
            suffix = STRENGTH_UNITS[form.strengthUnit], error = if (strengthBad) stringResource(R.string.err_number) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        ChoiceChips(STRENGTH_UNITS, { it == form.strengthUnit }, { f = form.copy(strengthUnit = it) })

        Label(stringResource(R.string.label_form))
        ChoiceChips(DOSE_UNITS.map { it.replaceFirstChar(Char::uppercase) }, { it == form.doseUnit }, { f = form.copy(doseUnit = it) })

        Label(stringResource(R.string.label_how_often))
        PillTabs(listOf(stringResource(R.string.freq_daily), stringResource(R.string.freq_periodic), stringResource(R.string.freq_prn)), form.tab, { f = form.copy(tab = it) })

        when (form.tab) {
            0 -> Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                listOf(R.string.times_1, R.string.times_2, R.string.times_3, R.string.times_more).forEachIndexed { i, res ->
                    OptionRow(stringResource(res), form.perDay == i, { f = form.copy(perDay = i, times = DEFAULT_TIMES[i].map(LocalTime::parse)) })
                }
            }
            1 -> Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                listOf(R.string.periodic_every_n, R.string.periodic_days, R.string.periodic_cycle).forEachIndexed { i, res ->
                    OptionRow(stringResource(res), form.periodic == i, { f = form.copy(periodic = i) })
                }
                when (form.periodic) {
                    0 -> {
                        val units = listOf(R.string.unit_hours, R.string.unit_days, R.string.unit_weeks, R.string.unit_months).map { stringResource(it) }
                        ChoiceChips(units, { it == form.intervalUnit }, { f = form.copy(intervalUnit = it, intervalN = if (it == 0) 8.0 else 2.0) })
                        Stepper(form.intervalN, { f = form.copy(intervalN = it) }, min = if (form.intervalUnit == 0) 1.0 else 2.0,
                            max = if (form.intervalUnit == 0) 24.0 else 90.0, unit = units[form.intervalUnit], label = stringResource(R.string.label_every))
                    }
                    1 -> {
                        ChoiceChips(listOf("M", "T", "W", "T", "F", "S", "S"), { form.weekdays[it] },
                            { i -> f = form.copy(weekdays = form.weekdays.toMutableList().also { it[i] = !it[i] }) },
                            a11yLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
                        if (daysBad) Text(stringResource(R.string.err_days), style = AppTheme.type.bodySm, color = c.danger)
                    }
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(Space[3]), verticalAlignment = Alignment.CenterVertically) {
                        Stepper(form.cycleOn, { f = form.copy(cycleOn = it) }, min = 1.0, max = 90.0, unit = stringResource(R.string.unit_on), label = stringResource(R.string.label_days_on))
                        Stepper(form.cycleOff, { f = form.copy(cycleOff = it) }, min = 1.0, max = 90.0, unit = stringResource(R.string.unit_off), label = stringResource(R.string.label_days_off))
                    }
                }
            }
            else -> Text(stringResource(R.string.prn_note), style = AppTheme.type.bodySm, color = c.textMuted)
        }

        if (form.tab != 2) {
            Label(stringResource(if (form.hourly) R.string.label_first_dose else R.string.label_times))
            (if (form.hourly) form.times.take(1) else form.times).forEachIndexed { i, t ->
                TimeChip(Format.localTime(t), Format.amount(form.amountAt(t), DOSE_UNITS[form.doseUnit]), { editing = i },
                    Modifier.fillMaxWidth(), isError = form.times.count { it == t } > 1)
            }
            if (!form.hourly && (form.tab == 1 || form.perDay == 3)) {
                AppButton(stringResource(R.string.add_time), { f = form.copy(times = form.times + (form.times.max().plusHours(1))) },
                    variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
            }
        }
        Stepper(form.amount, { f = form.copy(amount = it, perTime = emptyMap()) }, min = 0.5, max = 20.0, step = 0.5, unit = DOSE_UNITS[form.doseUnit], label = stringResource(R.string.label_amount))
        if (form.perTime.isNotEmpty()) Text(stringResource(R.string.per_time_note), style = AppTheme.type.bodySm, color = c.textMuted)
        if (form.tab != 2) {
            SettingsRow(stringResource(R.string.taper), SettingsRowKind.Toggle, subtitle = stringResource(R.string.taper_sub),
                checked = form.taper, onCheckedChange = { f = form.copy(taper = it) })
            if (form.taper) {
                form.steps.forEachIndexed { i, (days, amt) ->
                    Text(stringResource(R.string.taper_phase, i + 1), style = AppTheme.type.label, color = c.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space[3]), verticalAlignment = Alignment.CenterVertically) {
                        Stepper(days, { v -> f = form.copy(steps = form.steps.toMutableList().also { it[i] = v to amt }) }, min = 1.0, max = 90.0,
                            unit = stringResource(R.string.unit_days), label = stringResource(R.string.taper_days))
                        Stepper(amt, { v -> f = form.copy(steps = form.steps.toMutableList().also { it[i] = days to v }) }, min = 0.5, max = 20.0, step = 0.5,
                            unit = DOSE_UNITS[form.doseUnit], label = stringResource(R.string.label_amount))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
                    AppButton(stringResource(R.string.taper_add), { f = form.copy(steps = form.steps + (3.0 to (form.steps.lastOrNull()?.second ?: 1.0))) },
                        variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
                    if (form.steps.size > 1) AppButton(stringResource(R.string.taper_remove), { f = form.copy(steps = form.steps.dropLast(1)) },
                        variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
                }
                Text(stringResource(R.string.taper_total, form.steps.sumOf { it.first }.toInt()), style = AppTheme.type.bodySm, color = c.textMuted)
            }
        }
        if (form.tab == 0 && form.times.size > 1) {
            SettingsRow(stringResource(R.string.keep_spacing), SettingsRowKind.Toggle, subtitle = stringResource(R.string.keep_spacing_sub),
                checked = form.keepSpacing, onCheckedChange = { f = form.copy(keepSpacing = it) })
        }

        Label(stringResource(R.string.label_meal))
        ChoiceChips(listOf(R.string.meal_none, R.string.meal_before, R.string.meal_with, R.string.meal_after, R.string.meal_empty).map { stringResource(it) },
            { it == form.meal }, { f = form.copy(meal = it) })

        AppTextField(form.notes, { f = form.copy(notes = it) }, stringResource(R.string.field_notes), Modifier.fillMaxWidth(), singleLine = false,
            placeholder = stringResource(R.string.field_notes_hint))

        SettingsRow(stringResource(R.string.track_stock), SettingsRowKind.Toggle, subtitle = stringResource(R.string.track_stock_sub),
            checked = form.stock, onCheckedChange = { f = form.copy(stock = it) })
        if (form.stock) {
            AppTextField(form.stockQty, { f = form.copy(stockQty = it) }, stringResource(R.string.field_stock), Modifier.fillMaxWidth(),
                suffix = DOSE_UNITS[form.doseUnit] + "s", error = if (stockBad && showErrors) stringResource(R.string.err_number) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Stepper(form.stockLow, { f = form.copy(stockLow = it) }, min = 0.0, max = 200.0, unit = stringResource(R.string.unit_left), label = stringResource(R.string.label_remind_at))
        }

        AppButton(stringResource(R.string.save_medicine), onClick = {
            showErrors = true
            if (!valid || saving) return@AppButton
            saving = true
            scope.launch {
                if (medId == null) {
                    val profile = app.container.activeProfile.value ?: repo.ensureSelf()
                    repo.createMedication(profile.id, form.toNew())
                } else repo.updateMedication(medId, form.toNew())
                onDone()
            }
        }, fullWidth = true, loading = saving)
    }

    editing?.let { idx ->
        val state = rememberTimePickerState(form.times[idx].hour, form.times[idx].minute, DateFormat.is24HourFormat(context))
        var dlgAmount by remember(idx) { mutableStateOf(form.amountAt(form.times[idx])) }
        AlertDialog(
            onDismissRequest = { editing = null },
            confirmButton = { TextButton({
                val old = form.times[idx]; val new = LocalTime.of(state.hour, state.minute)
                val over = (form.perTime - old).let { if (dlgAmount != form.amount) it + (new to dlgAmount) else it }
                f = form.copy(times = form.times.toMutableList().also { it[idx] = new }, perTime = over); editing = null
            }) { Text(stringResource(R.string.ok)) } },
            dismissButton = {
                Row {
                    if (form.times.size > 1) TextButton({ f = form.copy(times = form.times.filterIndexed { i, _ -> i != idx }); editing = null }) { Text(stringResource(R.string.remove)) }
                    TextButton({ editing = null }) { Text(stringResource(R.string.cancel)) }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                    TimePicker(state)
                    if (!form.taper) Stepper(dlgAmount, { dlgAmount = it }, min = 0.5, max = 20.0, step = 0.5, unit = DOSE_UNITS[form.doseUnit], label = stringResource(R.string.label_amount))
                }
            },
        )
    }
}

@Composable
private fun Label(text: String) = Text(text, style = AppTheme.type.label, color = AppTheme.colors.text, modifier = Modifier.semantics { heading() })
