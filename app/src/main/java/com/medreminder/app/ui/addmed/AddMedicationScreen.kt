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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.medreminder.app.data.NewMedication
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.ChoiceChips
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.PillTabs
import com.medreminder.app.ui.components.StepHeader
import com.medreminder.app.ui.components.Stepper
import com.medreminder.app.ui.components.TimeChip
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId

private val STRENGTH_UNITS = listOf("mg", "mcg", "g", "ml", "IU")
private val DOSE_UNITS = listOf("tablet", "capsule", "ml", "drop", "puff", "unit")
private val MEALS = listOf("none", "before_meal", "with_meal", "after_meal", "empty_stomach")
private val DEFAULT_TIMES = listOf(listOf("08:00"), listOf("08:00", "20:00"), listOf("08:00", "14:00", "20:00"))

/** S04 + S05 + S06 condensed into one page for the vertical slice. Splits into the 3-step wizard later. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicationScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val repo = (context.applicationContext as App).container.repo
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors

    var name by remember { mutableStateOf("") }
    var strength by remember { mutableStateOf("") }
    var strengthUnit by remember { mutableIntStateOf(0) }
    var doseUnit by remember { mutableIntStateOf(0) }
    var freqTab by remember { mutableIntStateOf(0) }       // 0 daily, 1 specific days, 2 as needed
    var perDay by remember { mutableIntStateOf(0) }        // 0..2 => 1..3 times
    val times = remember { mutableStateListOf(*DEFAULT_TIMES[0].map(LocalTime::parse).toTypedArray()) }
    val weekdays = remember { mutableStateListOf(true, true, true, true, true, false, false) }
    var amount by remember { mutableDoubleStateOf(1.0) }
    var meal by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }

    val strengthValue = strength.replace(',', '.').toDoubleOrNull()
    val nameError = if (showErrors && name.isBlank()) stringResource(R.string.err_name) else null
    val strengthError = if (strength.isNotBlank() && strengthValue == null) stringResource(R.string.err_number) else null
    val daysError = freqTab == 1 && weekdays.none { it }
    val valid = name.isNotBlank() && strengthError == null && !daysError

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        StepHeader(1, 1, onBack = onDone)
        Text(stringResource(R.string.add_title), style = AppTheme.type.headlineLg, color = c.text, modifier = Modifier.semantics { heading() })

        AppTextField(name, { name = it }, stringResource(R.string.field_name), Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.field_name_hint), error = nameError,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Row(horizontalArrangement = Arrangement.spacedBy(Space[3]), verticalAlignment = Alignment.Top) {
            AppTextField(strength, { strength = it }, stringResource(R.string.field_strength), Modifier.weight(1f),
                suffix = STRENGTH_UNITS[strengthUnit], error = strengthError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        ChoiceChips(STRENGTH_UNITS, { it == strengthUnit }, { strengthUnit = it })

        Label(stringResource(R.string.label_form))
        ChoiceChips(DOSE_UNITS.map { it.replaceFirstChar(Char::uppercase) }, { it == doseUnit }, { doseUnit = it })

        Label(stringResource(R.string.label_how_often))
        PillTabs(listOf(stringResource(R.string.freq_daily), stringResource(R.string.freq_days), stringResource(R.string.freq_prn)), freqTab, { freqTab = it })

        if (freqTab == 1) {
            ChoiceChips(listOf("M", "T", "W", "T", "F", "S", "S"), { weekdays[it] }, { weekdays[it] = !weekdays[it] },
                a11yLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
            if (daysError) Text(stringResource(R.string.err_days), style = AppTheme.type.bodySm, color = c.danger)
        }
        if (freqTab != 2) {
            Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                listOf(R.string.times_1, R.string.times_2, R.string.times_3).forEachIndexed { i, res ->
                    OptionRow(stringResource(res), perDay == i, {
                        perDay = i
                        times.clear(); times.addAll(DEFAULT_TIMES[i].map(LocalTime::parse))
                    })
                }
            }
            Label(stringResource(R.string.label_times))
            val is24 = DateFormat.is24HourFormat(context)
            times.forEachIndexed { i, t ->
                val dup = times.count { it == t } > 1
                TimeChip(Format.time(t.atDate(java.time.LocalDate.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()),
                    Format.amount(amount, DOSE_UNITS[doseUnit]), { editing = i }, Modifier.fillMaxWidth(), isError = dup)
            }
            Stepper(amount, { amount = it }, min = 0.5, max = 20.0, step = 0.5, unit = DOSE_UNITS[doseUnit], label = stringResource(R.string.label_amount))
            editing?.let { idx ->
                val state = rememberTimePickerState(times[idx].hour, times[idx].minute, is24)
                AlertDialog(
                    onDismissRequest = { editing = null },
                    confirmButton = { TextButton({ times[idx] = LocalTime.of(state.hour, state.minute); editing = null }) { Text(stringResource(R.string.ok)) } },
                    dismissButton = { TextButton({ editing = null }) { Text(stringResource(R.string.cancel)) } },
                    text = { TimePicker(state) },
                )
            }
        }

        Label(stringResource(R.string.label_meal))
        ChoiceChips(listOf(R.string.meal_none, R.string.meal_before, R.string.meal_with, R.string.meal_after, R.string.meal_empty).map { stringResource(it) },
            { it == meal }, { meal = it })

        AppButton(stringResource(R.string.save_medicine), onClick = {
            showErrors = true
            if (!valid || saving) return@AppButton
            saving = true
            scope.launch {
                val me = repo.ensureSelf()
                val mask = weekdays.foldIndexed(0) { i, acc, on -> if (on) acc or (1 shl i) else acc }
                repo.createMedication(me.id, NewMedication(
                    name = name, strength = strengthValue, strengthUnit = strengthValue?.let { STRENGTH_UNITS[strengthUnit] },
                    doseUnit = DOSE_UNITS[doseUnit], mealInstruction = MEALS[meal],
                    kind = when (freqTab) { 0 -> "daily"; 1 -> "weekdays"; else -> "prn" },
                    times = if (freqTab == 2) emptyList() else times.distinct().map { it to amount },
                    weekdaysMask = if (freqTab == 1) mask else null,
                ))
                onDone()
            }
        }, fullWidth = true, loading = saving)
    }
}

@Composable
private fun Label(text: String) = Text(text, style = AppTheme.type.label, color = AppTheme.colors.text, modifier = Modifier.semantics { heading() })
