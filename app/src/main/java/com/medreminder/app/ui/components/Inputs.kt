package com.medreminder.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Space

private fun Double.fmt(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

/** S06 / S07 amounts and stock. step 0.5 allows half tablets. */
@Composable
fun Stepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = 999.0,
    step: Double = 1.0,
    unit: String? = null,
    label: String,
) {
    val c = AppTheme.colors
    val iconColors = IconButtonDefaults.iconButtonColors(contentColor = c.text, disabledContentColor = c.textMuted.copy(alpha = 0.5f))
    Row(
        modifier
            .background(c.surfaceSunken, CircleShape)
            .semantics(mergeDescendants = false) {
                contentDescription = label
                stateDescription = listOfNotNull(value.fmt(), unit).joinToString(" ")
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), min.toFloat()..max.toFloat())
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onValueChange((value - step).coerceAtLeast(min)) }, enabled = value > min, colors = iconColors) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.action_decrease))
        }
        // The number itself is a field: tap it and type (e.g. 90 days) instead of pressing + ninety times.
        var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(value.fmt()) }
        var focused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(value) { if (!focused || text.toDoubleOrNull() != value) text = value.fmt() }
        val typeHint = stringResource(R.string.stepper_type_value)
        Row(Modifier.widthIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            androidx.compose.foundation.text.BasicTextField(
                value = text,
                onValueChange = { t ->
                    val clean = t.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
                    text = clean
                    clean.toDoubleOrNull()?.let { onValueChange(it.coerceIn(min, max)) }
                },
                singleLine = true,
                textStyle = AppTheme.type.title.copy(fontFeatureSettings = "tnum", color = c.text, textAlign = TextAlign.Center),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.width(androidx.compose.ui.unit.max(28.dp, (text.length * 11).dp))
                    .onFocusChanged { f -> focused = f.isFocused; if (!f.isFocused) text = value.fmt() }
                    .semantics { contentDescription = typeHint },
            )
            unit?.let { Text(" $it", style = AppTheme.type.title, color = c.text) }
        }
        IconButton(onClick = { onValueChange((value + step).coerceAtMost(max)) }, enabled = value < max, colors = iconColors) {
            Icon(Icons.Rounded.Add, stringResource(R.string.action_increase))
        }
    }
}

/** S06 a scheduled time with its amount; tap opens the M3 TimePicker (owned by the screen). */
@Composable
fun TimeChip(time: String, amount: String, onClick: () -> Unit, modifier: Modifier = Modifier, isError: Boolean = false) {
    val c = AppTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Radius.md),
        color = if (isError) c.dangerSoft else c.surfaceSunken,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(Modifier.padding(horizontal = Space[4], vertical = Space[3]), verticalAlignment = Alignment.CenterVertically) {
            Text(time, style = AppTheme.type.title.copy(fontFeatureSettings = "tnum"), color = if (isError) c.onDangerSoft else c.text)
            Text("  ·  $amount", style = AppTheme.type.bodySm, color = if (isError) c.onDangerSoft else c.textMuted, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Rounded.Edit, null, tint = c.textMuted, modifier = Modifier.padding(start = Space[3]))
        }
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    suffix: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    val c = AppTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        textStyle = AppTheme.type.body,
        shape = RoundedCornerShape(Radius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.borderInput,
            focusedLabelColor = c.accent, unfocusedLabelColor = c.textMuted,
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
            errorBorderColor = c.danger, errorLabelColor = c.danger, errorSupportingTextColor = c.danger,
            cursorColor = c.accent,
        ),
        modifier = modifier.heightIn(min = 56.dp),
    )
}

