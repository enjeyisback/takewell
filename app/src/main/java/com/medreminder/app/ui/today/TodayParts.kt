package com.medreminder.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.medreminder.app.R
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.softShadow
import com.medreminder.app.ui.components.IconButtonStyle
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Space
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * One row of 7 days around [selected]; the selected day gets a soft pill, today a dark dot behind its letter.
 * ‹ › (or a swipe) moves a week back or forward, keeping the same weekday selected.
 */
@Composable
fun WeekStrip(selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val first: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val start = selected.with(TemporalAdjusters.previousOrSame(first))
    var drag by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().padding(vertical = Space[1]).pointerInput(selected) {
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = { if (drag > 120f) onSelect(selected.minusWeeks(1)) else if (drag < -120f) onSelect(selected.plusWeeks(1)) },
            ) { _, dx -> drag += dx }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeekArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.week_prev)) { onSelect(selected.minusWeeks(1)) }
        Row(Modifier.weight(1f).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0L until 7L) {
                val d = start.plusDays(i)
                val isSel = d == selected
                val isToday = d == today
                val tile = RoundedCornerShape(12.dp)
                Column(
                    Modifier.weight(1f)
                        .softShadow(tile, if (isSel) 8.dp else 3.dp)
                        .background(if (isSel) c.accent else c.surface, tile)
                        .then(if (isSel) Modifier.border(2.dp, c.onAccent.copy(alpha = 0.55f), tile) else Modifier)
                        .selectable(isSel, role = Role.Tab, onClick = { onSelect(d) })
                        .padding(top = 10.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = AppTheme.type.title,
                        color = if (isSel) c.onAccent else c.text)
                    // the date sits in its own circle; white on the selected day, like a pressed bead
                    Box(
                        Modifier.size(30.dp).background(if (isSel) c.surface else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(d.dayOfMonth.toString(), style = AppTheme.type.title.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSel) c.accent else if (d.isAfter(today)) c.textMuted else c.text)
                    }
                    Box(Modifier.size(4.dp).background(if (isToday) (if (isSel) c.onAccent else c.accent) else Color.Transparent, CircleShape))
                }
            }
        }
        WeekArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.week_next)) { onSelect(selected.plusWeeks(1)) }
    }
}

@Composable
private fun WeekArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(width = 28.dp, height = 48.dp).clickable(onClick = onClick, role = Role.Button).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = AppTheme.colors.textMuted, modifier = Modifier.size(22.dp))
    }
}

/** A white card for one reminder time: big "7:00 am" + a sound button, then the doses at that time. */
@Composable
fun TimeGroupCard(
    time: String,
    muted: Boolean?,                 // null = no sound button (past day / preview / nothing open)
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier,
    rows: List<@Composable () -> Unit>,
) {
    val c = AppTheme.colors
    Surface(shape = RoundedCornerShape(Radius.xl), color = c.surface, border = BorderStroke(1.dp, c.border), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Space[4], vertical = Space[3])) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                val (hm, ampm) = splitTime(time)
                Text(hm, style = AppTheme.type.display.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                if (ampm.isNotEmpty()) {
                    Spacer(Modifier.width(Space[1]))
                    Text(ampm, style = AppTheme.type.title, color = c.text, modifier = Modifier.padding(top = Space[2]))
                }
                Spacer(Modifier.weight(1f))
                if (muted != null) AppIconButton(
                    if (muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    stringResource(if (muted) R.string.group_unmute else R.string.group_mute), onToggleSound, style = IconButtonStyle.Tonal,
                )
            }
            HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(vertical = Space[2]))
            rows.forEach { it() }
        }
    }
}

/** "7:00 AM" -> ("7:00", "am"); 24-hour strings stay whole. */
private fun splitTime(t: String): Pair<String, String> {
    val parts = t.trim().split(Regex("[\\s\\u202F\\u00A0]+"))
    return if (parts.size == 2 && parts[1].any(Char::isLetter)) parts[0] to parts[1].lowercase() else t to ""
}

enum class DoseLook { Open, Due, Taken, Skipped, Missed, Snoozed, Planned }

/** Medicine row inside a time card: icon tile, name, one line of detail, ⋮ menu. */
@Composable
fun DoseItem(
    title: String,
    detail: String,
    look: DoseLook,
    onClick: (() -> Unit)?,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val (icon, fg, bg) = when (look) {
        DoseLook.Taken -> Triple(Icons.Rounded.Check, c.onAccent, c.accent)
        DoseLook.Skipped -> Triple(Icons.Rounded.Close, c.textMuted, c.surfaceSunken2)
        DoseLook.Missed -> Triple(Icons.Rounded.PriorityHigh, c.danger, c.surfaceSunken2)
        DoseLook.Snoozed -> Triple(Icons.Rounded.Snooze, c.accent, c.accentSoft)
        DoseLook.Due -> Triple(com.medreminder.app.ui.components.MedIcons.Capsule, c.onAccent, c.accent)
        else -> Triple(com.medreminder.app.ui.components.MedIcons.Capsule, c.textMuted, c.surfaceSunken)
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Space[2]),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(bg, RoundedCornerShape(Radius.default)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Space[3]))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.title, color = if (look == DoseLook.Planned) c.textMuted else c.text)
            Text(detail, style = AppTheme.type.bodySm, color = if (look == DoseLook.Missed) c.danger else c.textMuted)
        }
        if (onMore != null) AppIconButton(Icons.Rounded.MoreVert, stringResource(R.string.dose_more), onMore, style = IconButtonStyle.Tonal)
    }
}

/** Tap a dose: two big answers, Skipped and Taken, and "Later" to close. */
@Composable
fun LogDoseDialog(title: String, detail: String, onTaken: () -> Unit, onSkipped: () -> Unit, onDismiss: () -> Unit, counter: String? = null) {
    val c = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(Radius.xl), color = c.surface) {
            Column(Modifier.padding(Space[5]), verticalArrangement = Arrangement.spacedBy(Space[4]), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(listOfNotNull(counter, stringResource(R.string.dose_sheet_q)).joinToString(" · "), style = AppTheme.type.labelSm, color = c.textMuted)
                Text(title, style = AppTheme.type.headline, color = c.text)
                Text(detail, style = AppTheme.type.bodySm, color = c.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(Space[3])) {
                    BigAnswer(stringResource(R.string.action_skipped), Icons.Rounded.Close, c.surfaceSunken2, c.text, onSkipped)
                    BigAnswer(stringResource(R.string.action_taken), Icons.Rounded.Check, c.accent, c.onAccent, onTaken)
                }
                Text(stringResource(R.string.action_later), style = AppTheme.type.label, color = c.text,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(Space[3]))
            }
        }
    }
}

@Composable
private fun RowScope.BigAnswer(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, fg: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(Radius.xl), color = bg, contentColor = fg,
        modifier = Modifier.weight(1f).height(120.dp).semantics { contentDescription = label }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(Space[2]))
            Text(label, style = AppTheme.type.titleLg)
        }
    }
}
