package com.medreminder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Size
import com.medreminder.app.ui.theme.Space

/** S05 Daily / Periodic / As needed: separate pills. Selected = inverse (dark) fill, like the sample. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PillTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space[2]), verticalArrangement = Arrangement.spacedBy(Space[2])) {
        options.forEachIndexed { i, label ->
            val isSel = i == selected
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            Box(
                Modifier
                    .heightIn(min = Size.touchMin)
                    .background(if (isSel) c.inverse else c.surfaceSunken2, CircleShape)
                    .then(if (focused) Modifier.border(2.dp, c.focus, CircleShape) else Modifier)
                    .selectable(isSel, interactionSource = interaction, indication = androidx.compose.material3.ripple(),
                        role = Role.Tab, onClick = { onSelect(i) })
                    .padding(horizontal = Space[5]),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = AppTheme.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    color = if (isSel) c.onInverse else c.text)
            }
        }
    }
}

/** S05 / S10 single choice. Selected = accent border + accent-soft fill + accent text + check icon. */
@Composable
fun OptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(Radius.md),
        color = if (selected) c.accentSoft else c.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.border),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = Space[5], vertical = Space[4]), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = AppTheme.type.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    color = when { !enabled -> c.textMuted; selected -> c.onAccentSoft; else -> c.text })
                subtitle?.let { Text(it, style = AppTheme.type.bodySm, color = if (selected) c.onAccentSoft else c.textMuted) }
            }
            if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = c.accent)
        }
    }
}

/** S04 / S06 chips. Single or multi select is decided by the caller. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceChips(
    options: List<String>,
    isSelected: (Int) -> Boolean,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    a11yLabels: List<String> = options,
) {
    val c = AppTheme.colors
    val on = stringResource(R.string.state_selected)
    val off = stringResource(R.string.state_not_selected)
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space[2]), verticalArrangement = Arrangement.spacedBy(Space[2])) {
        options.forEachIndexed { i, label ->
            val sel = isSelected(i)
            Row(
                Modifier
                    .heightIn(min = Size.touchMin)
                    .toggleable(sel, role = Role.Checkbox, onValueChange = { onToggle(i) })
                    .semantics(mergeDescendants = true) {
                        contentDescription = a11yLabels[i]
                        stateDescription = if (sel) on else off
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .background(if (sel) c.accentSoft else c.surface, CircleShape)
                        .border(1.dp, if (sel) c.accent else c.border, CircleShape)
                        .padding(horizontal = Space[3], vertical = Space[2]),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sel) {
                        Icon(Icons.Rounded.Check, null, tint = c.onAccentSoft, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(Space[1]))
                    }
                    Text(label, style = AppTheme.type.label, color = if (sel) c.onAccentSoft else c.text)
                }
            }
        }
    }
}

enum class SettingsRowKind { Toggle, Value, Navigation, Destructive }

@Composable
fun SettingsRow(
    title: String,
    kind: SettingsRowKind,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    checked: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
    onCheckedChange: (Boolean) -> Unit = {},
) {
    val c = AppTheme.colors
    val stateOn = stringResource(R.string.state_on)
    val stateOff = stringResource(R.string.state_off)
    val clickMod = if (kind == SettingsRowKind.Toggle)
        Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { stateDescription = if (checked) stateOn else stateOff }
    else Modifier.selectable(false, enabled = enabled, role = Role.Button, onClick = onClick)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(clickMod)
            .padding(horizontal = Space[4], vertical = Space[3]),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title, style = AppTheme.type.body,
                color = when { !enabled -> c.textMuted; kind == SettingsRowKind.Destructive -> c.danger; else -> c.text },
            )
            subtitle?.let { Text(it, style = AppTheme.type.bodySm, color = c.textMuted) }
        }
        when (kind) {
            SettingsRowKind.Toggle -> Switch(
                checked = checked, onCheckedChange = null, enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = c.accent, checkedThumbColor = c.onAccent,
                    uncheckedTrackColor = c.surfaceSunken, uncheckedBorderColor = c.borderInput, uncheckedThumbColor = c.borderInput,
                ),
            )
            SettingsRowKind.Value -> value?.let { Text(it, style = AppTheme.type.bodySm, color = c.textMuted) }
            SettingsRowKind.Navigation -> Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted)
            SettingsRowKind.Destructive -> Unit
        }
    }
}
