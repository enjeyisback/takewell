package com.medreminder.app.ui.today

import com.medreminder.app.ui.components.softShadow
import com.medreminder.app.ui.components.unitArt
import com.medreminder.app.ui.components.HeaderButton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppColors
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space

@Composable
fun TodayBackdrop(modifier: Modifier = Modifier) = com.medreminder.app.ui.components.ScreenBackdrop(modifier)

/** Big title, date line with a calendar glyph, round action buttons on the right. */
@Composable
fun TodayHeader(title: String, date: String, actions: @Composable RowScope.() -> Unit) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxWidth().padding(top = Space[4])) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = Space[2])) {
                Text(title, style = AppTheme.type.display.copy(fontSize = if (title.length <= 8) 38.sp else 28.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold),
                    color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space[1])) {
                    Icon(Icons.Outlined.CalendarToday, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Space[2]))
                    Text(date, style = AppTheme.type.body, color = c.textMuted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space[2]), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** Ring with the share done, the counts as chips. */
@Composable
fun ProgressSummaryCard(title: String, taken: Int, skipped: Int, upcoming: Int, total: Int) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(26.dp)
    val ratio = if (total == 0) 0f else taken / total.toFloat()
    Surface(shape = shape, color = c.surface, modifier = Modifier.fillMaxWidth().softShadow(shape)) {
        Column(Modifier.padding(Space[4])) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                        val sw = 10.dp.toPx()
                        drawArc(c.surfaceSunken2, 0f, 360f, false, style = Stroke(sw))
                        drawArc(Brush.sweepGradient(listOf(c.accentTrack, c.accent, c.accentTrack)), -90f, 360f * ratio, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text("${(ratio * 100).toInt()}%", style = AppTheme.type.headline.copy(fontWeight = FontWeight.Bold), color = c.accent)
                }
                Spacer(Modifier.width(Space[4]))
                Column(Modifier.weight(1f)) {
                    Text(title, style = AppTheme.type.headline.copy(fontWeight = FontWeight.Bold), color = c.text)
                    Text(stringResource(R.string.progress_completed, taken, total), style = AppTheme.type.bodySm, color = c.textMuted)
                }
            }
            Spacer(Modifier.height(Space[3]))
            Row(
                Modifier.fillMaxWidth().background(c.surfaceSunken, RoundedCornerShape(18.dp)).padding(horizontal = Space[2], vertical = Space[2]),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                CountChip(Icons.Rounded.Check, c.success, "$taken " + stringResource(R.string.status_taken))
                CountChip(Icons.Rounded.Close, c.danger, "$skipped " + stringResource(R.string.status_skipped))
                CountChip(Icons.Rounded.Schedule, c.warning, "$upcoming " + stringResource(R.string.status_upcoming))
            }
        }
    }
}

@Composable
private fun CountChip(icon: ImageVector, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(text, style = AppTheme.type.label, color = AppTheme.colors.text, maxLines = 1)
    }
}

private data class LookStyle(val color: Color, val soft: Color, val icon: ImageVector, val label: Int?)

private fun DoseLook.style(c: AppColors): LookStyle = when (this) {
    DoseLook.Taken -> LookStyle(c.success, c.successSoft, Icons.Rounded.Check, R.string.status_taken)
    DoseLook.Skipped -> LookStyle(c.danger, c.dangerSoft, Icons.Rounded.Close, R.string.status_skipped)
    DoseLook.Missed -> LookStyle(c.danger, c.dangerSoft, Icons.Rounded.PriorityHigh, R.string.status_missed)
    DoseLook.Snoozed -> LookStyle(c.warning, c.warningSoft, Icons.Rounded.Snooze, R.string.status_snoozed)
    DoseLook.Due -> LookStyle(c.accent, c.accentSoft, Icons.Rounded.NotificationsActive, R.string.status_due)
    DoseLook.Open -> LookStyle(c.warning, c.warningSoft, Icons.Rounded.Schedule, R.string.status_upcoming)
    DoseLook.Planned -> LookStyle(c.textMuted, c.surfaceSunken2, Icons.Rounded.Schedule, null)
}

/**
 * One dose on the Today timeline: status dot and line on the left, then a tinted card with
 * the time, a medicine tile, name + detail, the status pill and ⋮.
 */
@Composable
fun TimelineDose(
    time: String,
    title: String,
    detail: String,
    look: DoseLook,
    doseUnit: String?,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: (() -> Unit)?,
    onMore: (() -> Unit)?,
) {
    val c = AppTheme.colors
    val s = look.style(c)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // timeline rail
        Column(Modifier.width(30.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(2.dp).weight(1f).background(if (isFirst) Color.Transparent else c.border))
            Box(Modifier.size(26.dp).background(c.surface, CircleShape).padding(2.dp).background(s.color, CircleShape), contentAlignment = Alignment.Center) {
                Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Box(Modifier.width(2.dp).weight(1f).background(if (isLast) Color.Transparent else c.border))
        }
        Spacer(Modifier.width(Space[2]))
        val shape = RoundedCornerShape(22.dp)
        val cardBg = if (look == DoseLook.Taken || look == DoseLook.Planned) c.surface else lerp(c.surface, s.soft, if (c.isDark) 0.35f else 0.4f)
        Row(
            Modifier.weight(1f).padding(vertical = 6.dp).softShadow(shape, 6.dp).clip(shape).background(cardBg)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
                .heightIn(min = 84.dp).padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (hm, ampm) = splitTimeParts(time)
            Column(
                Modifier.widthIn(min = 62.dp).background(lerp(c.surface, s.soft, 0.75f), RoundedCornerShape(16.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(hm, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
                if (ampm.isNotEmpty()) Text(ampm.uppercase(), style = AppTheme.type.labelSm, color = c.textMuted)
            }
            Spacer(Modifier.width(10.dp))
            val (glyph, fg, bg) = unitArt(doseUnit, c)
            Box(Modifier.size(44.dp).background(bg, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(glyph, null, tint = fg, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = AppTheme.type.title.copy(fontWeight = FontWeight.Bold), color = if (look == DoseLook.Planned) c.textMuted else c.text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detail, style = AppTheme.type.bodySm, color = if (look == DoseLook.Missed) c.danger else c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                s.label?.let { l ->
                    Row(
                        Modifier.padding(top = 6.dp).background(s.soft, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(s.icon, null, tint = s.color, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(l), style = AppTheme.type.labelSm, color = s.color)
                    }
                }
            }
            if (onMore != null) Box(
                Modifier.size(width = 36.dp, height = 48.dp).clickable(onClick = onMore, role = Role.Button),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.dose_more), tint = c.textMuted) }
            else Spacer(Modifier.width(8.dp))
        }
    }
}

/** "7:00 AM" -> ("7:00", "am"); 24-hour strings stay whole. */
internal fun splitTimeParts(t: String): Pair<String, String> {
    val parts = t.trim().split(Regex("[\\s\\u202F\\u00A0]+"))
    return if (parts.size == 2 && parts[1].any(Char::isLetter)) parts[0] to parts[1].lowercase() else t to ""
}

/** Bold section title used on Today ("As needed"). */
@Composable
fun TodaySectionTitle(text: String) {
    Text(text, style = AppTheme.type.headline.copy(fontWeight = FontWeight.Bold), color = AppTheme.colors.text,
        modifier = Modifier.padding(top = Space[2]).semantics { heading() })
}

/**
 * One as-needed medicine: a logged extra dose shows its time and a Taken pill;
 * a PRN medicine not yet taken shows a round ✓ button to log one now.
 */
@Composable
fun AsNeededCard(title: String, detail: String, doseUnit: String?, takenTime: String?, onClick: () -> Unit, onLog: (() -> Unit)?, logLabel: String) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val taken = takenTime != null
    Row(
        Modifier.fillMaxWidth().softShadow(shape, 6.dp).clip(shape).background(c.surface)
            .clickable(onClick = onClick, role = Role.Button).heightIn(min = 80.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (taken) {
            val (hm, ampm) = splitTimeParts(takenTime!!)
            Column(
                Modifier.widthIn(min = 62.dp).background(lerp(c.surface, c.successSoft, 0.75f), RoundedCornerShape(16.dp)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(hm, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
                if (ampm.isNotEmpty()) Text(ampm.uppercase(), style = AppTheme.type.labelSm, color = c.textMuted)
            }
            Spacer(Modifier.width(10.dp))
        }
        val (glyph, fg, bg) = unitArt(doseUnit, c)
        Box(Modifier.size(44.dp).background(bg, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(glyph, null, tint = fg, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.title.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, style = AppTheme.type.bodySm, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (taken) Row(
                Modifier.padding(top = 6.dp).background(c.successSoft, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Check, null, tint = c.success, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.status_taken), style = AppTheme.type.labelSm, color = c.success)
            }
        }
        if (onLog != null) {
            Spacer(Modifier.width(Space[2]))
            Surface(onClick = onLog, shape = CircleShape, color = c.accent, contentColor = c.onAccent,
                modifier = Modifier.size(44.dp).softShadow(CircleShape, 4.dp).semantics { contentDescription = logLabel }) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(24.dp)) }
            }
        }
    }
}

/** Soft accent pill: "+ Log extra dose". */
@Composable
fun LogExtraButton(label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.accentSoft).border(1.dp, c.accentTrack, shape)
            .clickable(onClick = onClick, role = Role.Button).heightIn(min = 52.dp).padding(horizontal = Space[4]),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, null, tint = c.onAccentSoft, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Space[2]))
        Text(label, style = AppTheme.type.title.copy(fontWeight = FontWeight.Bold), color = c.onAccentSoft)
    }
}
