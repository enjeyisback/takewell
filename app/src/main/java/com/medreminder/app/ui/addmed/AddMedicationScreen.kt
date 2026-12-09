package com.medreminder.app.ui.addmed

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.theme.Radius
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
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
    val course: Boolean = false,      // course length: stop after [courseDays] days from today
    val courseDays: Double = 7.0,
) : java.io.Serializable {
    fun courseEnd(): java.time.LocalDate = java.time.LocalDate.now().plusDays(courseDays.toLong() - 1)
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
        endDate = if (course && tab != 2) courseEnd() else null,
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
                course = s?.endDate != null,
                courseDays = s?.endDate?.let { (java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), java.time.LocalDate.parse(it)) + 1).coerceIn(1, 365).toDouble() } ?: 7.0,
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

    // Saveable, so rotating or switching dark mode mid-flow keeps what was typed and the step (BUG-002).
    var f by rememberSaveable { mutableStateOf(if (medId == null) Form() else null) }
    LaunchedEffect(medId) { if (medId != null && f == null) f = repo.getMed(medId)?.let(Form::from) ?: Form() }
    val form = f ?: return

    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var added by rememberSaveable { mutableStateOf<String?>(null) }

    val strengthBad = form.strength.isNotBlank() && form.strength.replace(',', '.').toDoubleOrNull() == null
    val stockBad = form.stock && form.stockQty.replace(',', '.').toDoubleOrNull() == null
    val daysBad = form.kind == "weekdays" && form.weekdays.none { it }
    val stepValid = when (step) { 0 -> form.name.isNotBlank() && !strengthBad; 1 -> !daysBad; else -> !stockBad }
    val back = { if (step > 0) { step--; showErrors = false } else onDone() }
    BackHandler(onBack = back)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        WizardHeader(step, STEPS, onBack = back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
            verticalArrangement = Arrangement.spacedBy(Space[4]),
        ) {
            when (step) {
                0 -> {
                    Title(stringResource(if (medId == null) R.string.wiz_name_q else R.string.edit_title))
                    AppTextField(form.name, { f = form.copy(name = it) }, stringResource(R.string.field_name), Modifier.fillMaxWidth(),
                        placeholder = stringResource(R.string.field_name_hint), error = if (showErrors && form.name.isBlank()) stringResource(R.string.err_name) else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                    AppTextField(form.strength, { f = form.copy(strength = it) }, stringResource(R.string.field_strength), Modifier.fillMaxWidth(),
                        suffix = STRENGTH_UNITS[form.strengthUnit], error = if (strengthBad) stringResource(R.string.err_number) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    ChoiceChips(STRENGTH_UNITS, { it == form.strengthUnit }, { f = form.copy(strengthUnit = it) })
                    Label(stringResource(R.string.wiz_form_label))
                    FORMS.forEachIndexed { i, (label, icon) ->
                        IconOptionRow(stringResource(label), icon, form.doseUnit == i, { f = form.copy(doseUnit = i) })
                    }
                }
                1 -> ScheduleStep(form, { f = it }, daysBad, onEditTime = { editing = it })
                else -> {
                    Title(stringResource(R.string.wiz_extra_q))
                    Text(stringResource(R.string.wiz_extra_sub), style = AppTheme.type.bodySm, color = c.textMuted)
                    DetailCard(stringResource(R.string.label_meal), Icons.Outlined.Restaurant, form.meal != 0) {
                        ChoiceChips(listOf(R.string.meal_none, R.string.meal_before, R.string.meal_with, R.string.meal_after, R.string.meal_empty).map { stringResource(it) },
                            { it == form.meal }, { f = form.copy(meal = it) })
                    }
                    DetailCard(stringResource(R.string.field_notes), Icons.Outlined.EditNote, form.notes.isNotBlank()) {
                        AppTextField(form.notes, { f = form.copy(notes = it) }, stringResource(R.string.field_notes), Modifier.fillMaxWidth(), singleLine = false,
                            placeholder = stringResource(R.string.field_notes_hint))
                    }
                    DetailCard(stringResource(R.string.track_stock), Icons.Outlined.Inventory2, form.stock, onOpen = { f = form.copy(stock = true) }) {
                        SettingsRow(stringResource(R.string.track_stock), SettingsRowKind.Toggle, subtitle = stringResource(R.string.track_stock_sub),
                            checked = form.stock, onCheckedChange = { f = form.copy(stock = it) })
                        if (form.stock) {
                            AppTextField(form.stockQty, { f = form.copy(stockQty = it) }, stringResource(R.string.field_stock), Modifier.fillMaxWidth(),
                                suffix = DOSE_UNITS[form.doseUnit] + "s", error = if (stockBad && showErrors) stringResource(R.string.err_number) else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            Stepper(form.stockLow, { f = form.copy(stockLow = it) }, min = 0.0, max = 200.0, unit = stringResource(R.string.unit_left), label = stringResource(R.string.label_remind_at))
                        }
                    }
                    if (form.tab != 2) DetailCard(stringResource(R.string.course_length), Icons.Outlined.DateRange, form.course, onOpen = { f = form.copy(course = true) }) {
                        SettingsRow(stringResource(R.string.course_length), SettingsRowKind.Toggle, subtitle = stringResource(R.string.course_length_sub),
                            checked = form.course, onCheckedChange = { f = form.copy(course = it) })
                        if (form.course) {
                            Stepper(form.courseDays, { f = form.copy(courseDays = it) }, min = 1.0, max = 365.0, unit = stringResource(R.string.unit_days), label = stringResource(R.string.course_for))
                            Text(stringResource(R.string.course_last_day, Format.dayLabel(form.courseEnd().toString())), style = AppTheme.type.bodySm, color = c.textMuted)
                        }
                    }
                    if (form.tab != 2) DetailCard(stringResource(R.string.taper), Icons.AutoMirrored.Outlined.TrendingDown, form.taper, onOpen = { f = form.copy(taper = true) }) {
                        TaperEditor(form) { f = it }
                    }
                }
            }
        }
        AppButton(stringResource(if (step < STEPS - 1) R.string.action_next else R.string.save_medicine), onClick = {
            showErrors = true
            if (!stepValid || saving) return@AppButton
            showErrors = false
            if (step < STEPS - 1) { step++; return@AppButton }
            saving = true
            scope.launch {
                if (medId == null) {
                    val profile = app.container.activeProfile.value ?: repo.ensureSelf()
                    repo.createMedication(profile.id, form.toNew())
                    saving = false
                    added = form.name.trim()
                } else { repo.updateMedication(medId, form.toNew()); onDone() }
            }
        }, fullWidth = true, loading = saving, modifier = Modifier.padding(Space[4]))
    }

    added?.let { name ->
        AlertDialog(
            onDismissRequest = onDone,
            icon = { Icon(Icons.Rounded.CheckCircle, null, tint = c.accent) },
            title = { Text(stringResource(R.string.added_title, name)) },
            text = { Text(stringResource(R.string.added_body)) },
            confirmButton = { TextButton({ added = null; f = Form(); step = 0 }) { Text(stringResource(R.string.add_another)) } },
            dismissButton = { TextButton(onDone) { Text(stringResource(R.string.im_done)) } },
        )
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

private const val STEPS = 3

/** Dose unit index -> how the form is shown to people. Order matches DOSE_UNITS. */
private val FORMS = listOf(
    R.string.form_tablet to com.medreminder.app.ui.components.MedIcons.Tablet,
    R.string.form_capsule to com.medreminder.app.ui.components.MedIcons.Capsule,
    R.string.form_liquid to com.medreminder.app.ui.components.MedIcons.Liquid,
    R.string.form_drops to Icons.Outlined.WaterDrop,
    R.string.form_inhaler to Icons.Outlined.Air,
    R.string.form_injection to Icons.Outlined.Vaccines,
)

/** Step 2: how often, the reminder times and the amount. */
@Composable
private fun ScheduleStep(form: Form, set: (Form) -> Unit, daysBad: Boolean, onEditTime: (Int) -> Unit) {
    val c = AppTheme.colors
    Title(stringResource(R.string.wiz_schedule_q))
    PillTabs(listOf(stringResource(R.string.freq_daily), stringResource(R.string.freq_periodic), stringResource(R.string.freq_prn)), form.tab, { set(form.copy(tab = it)) })
    when (form.tab) {
        0 -> Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
            listOf(R.string.times_1, R.string.times_2, R.string.times_3, R.string.times_more).forEachIndexed { i, res ->
                OptionRow(stringResource(res), form.perDay == i, { set(form.copy(perDay = i, times = DEFAULT_TIMES[i].map(LocalTime::parse))) })
            }
        }
        1 -> Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
            listOf(R.string.periodic_every_n, R.string.periodic_days, R.string.periodic_cycle).forEachIndexed { i, res ->
                OptionRow(stringResource(res), form.periodic == i, { set(form.copy(periodic = i)) })
            }
            when (form.periodic) {
                0 -> {
                    val units = listOf(R.string.unit_hours, R.string.unit_days, R.string.unit_weeks, R.string.unit_months).map { stringResource(it) }
                    ChoiceChips(units, { it == form.intervalUnit }, { set(form.copy(intervalUnit = it, intervalN = if (it == 0) 8.0 else 2.0)) })
                    Stepper(form.intervalN, { set(form.copy(intervalN = it)) }, min = if (form.intervalUnit == 0) 1.0 else 2.0,
                        max = if (form.intervalUnit == 0) 24.0 else 90.0, unit = units[form.intervalUnit], label = stringResource(R.string.label_every))
                }
                1 -> {
                    ChoiceChips(listOf("M", "T", "W", "T", "F", "S", "S"), { form.weekdays[it] },
                        { i -> set(form.copy(weekdays = form.weekdays.toMutableList().also { it[i] = !it[i] })) },
                        a11yLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
                    if (daysBad) Text(stringResource(R.string.err_days), style = AppTheme.type.bodySm, color = c.danger)
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(Space[3]), verticalAlignment = Alignment.CenterVertically) {
                    Stepper(form.cycleOn, { set(form.copy(cycleOn = it)) }, min = 1.0, max = 90.0, unit = stringResource(R.string.unit_on), label = stringResource(R.string.label_days_on))
                    Stepper(form.cycleOff, { set(form.copy(cycleOff = it)) }, min = 1.0, max = 90.0, unit = stringResource(R.string.unit_off), label = stringResource(R.string.label_days_off))
                }
            }
        }
        else -> Text(stringResource(R.string.prn_note), style = AppTheme.type.bodySm, color = c.textMuted)
    }
    if (form.tab != 2) {
        Label(stringResource(if (form.hourly) R.string.label_first_dose else R.string.label_times))
        Surface(shape = RoundedCornerShape(Radius.xl), color = c.surface, border = BorderStroke(1.dp, c.border)) {
            Column(Modifier.padding(horizontal = Space[4], vertical = Space[1])) {
                (if (form.hourly) form.times.take(1) else form.times).forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider(color = c.border)
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.dose_nth, i + 1), style = AppTheme.type.body, color = c.text)
                            Text(Format.amount(form.amountAt(t), DOSE_UNITS[form.doseUnit]), style = AppTheme.type.bodySm, color = c.textMuted)
                        }
                        Surface(onClick = { onEditTime(i) }, shape = RoundedCornerShape(Radius.md),
                            color = if (form.times.count { it == t } > 1) c.dangerSoft else c.surfaceSunken2) {
                            Text(Format.localTime(t), style = AppTheme.type.title, color = c.text, modifier = Modifier.padding(horizontal = Space[4], vertical = Space[2]))
                        }
                    }
                }
            }
        }
        if (!form.hourly && (form.tab == 1 || form.perDay == 3)) {
            AppButton(stringResource(R.string.add_time), { set(form.copy(times = form.times + (form.times.max().plusHours(1)))) },
                variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
        }
    }
    Stepper(form.amount, { set(form.copy(amount = it, perTime = emptyMap())) }, min = 0.5, max = 20.0, step = 0.5, unit = DOSE_UNITS[form.doseUnit], label = stringResource(R.string.label_amount))
    if (form.perTime.isNotEmpty()) Text(stringResource(R.string.per_time_note), style = AppTheme.type.bodySm, color = c.textMuted)
    if (form.tab == 0 && form.times.size > 1) {
        SettingsRow(stringResource(R.string.keep_spacing), SettingsRowKind.Toggle, subtitle = stringResource(R.string.keep_spacing_sub),
            checked = form.keepSpacing, onCheckedChange = { set(form.copy(keepSpacing = it)) })
    }
}

@Composable
private fun TaperEditor(form: Form, set: (Form) -> Unit) {
    val c = AppTheme.colors
    SettingsRow(stringResource(R.string.taper), SettingsRowKind.Toggle, subtitle = stringResource(R.string.taper_sub),
        checked = form.taper, onCheckedChange = { set(form.copy(taper = it)) })
    if (!form.taper) return
    form.steps.forEachIndexed { i, (days, amt) ->
        Text(stringResource(R.string.taper_phase, i + 1), style = AppTheme.type.label, color = c.text)
        Row(horizontalArrangement = Arrangement.spacedBy(Space[3]), verticalAlignment = Alignment.CenterVertically) {
            Stepper(days, { v -> set(form.copy(steps = form.steps.toMutableList().also { it[i] = v to amt })) }, min = 1.0, max = 90.0,
                unit = stringResource(R.string.unit_days), label = stringResource(R.string.taper_days))
            Stepper(amt, { v -> set(form.copy(steps = form.steps.toMutableList().also { it[i] = days to v })) }, min = 0.5, max = 20.0, step = 0.5,
                unit = DOSE_UNITS[form.doseUnit], label = stringResource(R.string.label_amount))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
        AppButton(stringResource(R.string.taper_add), { set(form.copy(steps = form.steps + (3.0 to (form.steps.lastOrNull()?.second ?: 1.0)))) },
            variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
        if (form.steps.size > 1) AppButton(stringResource(R.string.taper_remove), { set(form.copy(steps = form.steps.dropLast(1))) },
            variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
    }
    Text(form.steps.sumOf { it.first }.toInt().let { pluralStringResource(R.plurals.taper_total, it, it) }, style = AppTheme.type.bodySm, color = c.textMuted)
}

/** [←] then a segmented bar, one segment per step, filled up to the current one. */
@Composable
private fun WizardHeader(step: Int, of: Int, onBack: () -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.padding(horizontal = Space[4]).padding(top = Space[3], bottom = Space[2]), verticalArrangement = Arrangement.spacedBy(Space[2])) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Space[1])) {
            repeat(of) { i -> Box(Modifier.weight(1f).height(4.dp).background(if (i <= step) c.accent else c.surfaceSunken2, RoundedCornerShape(2.dp))) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.step_of, step + 1, of), style = AppTheme.type.labelSm, color = c.textMuted)
        }
    }
}

/** Pick-one row with an icon tile on the left and a check when selected (medicine form list). */
@Composable
private fun IconOptionRow(title: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(Radius.lg), color = if (selected) c.accentSoft else c.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.border),
        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(Space[3]), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(c.surfaceSunken, RoundedCornerShape(Radius.default)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.accent)
            }
            Spacer(Modifier.width(Space[4]))
            Text(title, style = AppTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = c.accent)
        }
    }
}

/** Optional detail: icon + title + "Add" button; opens to show its fields. Already-set details start open. */
@Composable
private fun DetailCard(title: String, icon: ImageVector, isSet: Boolean, onOpen: () -> Unit = {}, content: @Composable () -> Unit) {
    val c = AppTheme.colors
    var open by remember { mutableStateOf(isSet) }
    Surface(shape = RoundedCornerShape(Radius.xl), color = c.surface, border = BorderStroke(1.dp, c.border), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space[4]), verticalArrangement = Arrangement.spacedBy(Space[3])) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(c.surfaceSunken, RoundedCornerShape(Radius.default)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = c.accent)
                }
                Spacer(Modifier.width(Space[4]))
                Text(title, style = AppTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
                if (!open) AppButton(stringResource(R.string.action_add_short), { open = true; onOpen() }, size = ButtonSize.Sm)
            }
            if (open) content()
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = AppTheme.type.headlineLg, color = AppTheme.colors.text,
    modifier = Modifier.padding(top = Space[2]).semantics { heading() })

@Composable
private fun Label(text: String) = Text(text, style = AppTheme.type.label, color = AppTheme.colors.text, modifier = Modifier.semantics { heading() })
