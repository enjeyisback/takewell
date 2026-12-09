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
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.CheckCircle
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

/** Profile photo, "Good morning" + date line, round action buttons on the right. */
@Composable
fun TodayHeader(title: String, date: String, leading: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = Space[4]), verticalAlignment = Alignment.CenterVertically) {
        leading?.let { it(); Spacer(Modifier.width(Space[3])) }
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.titleLg.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Text(date, style = AppTheme.type.bodySm, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space[2]), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** "Good morning" / afternoon / evening / night for the hour, so the header changes through the day. */
fun greetingFor(hour: Int): Int = when (hour) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    in 17..20 -> R.string.greeting_evening
    else -> R.string.greeting_night
}

/** Ring with the share done, the counts as chips. */
@Composable
fun ProgressSummaryCard(title: String, taken: Int, skipped: Int, upcoming: Int, total: Int) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val ratio = if (total == 0) 0f else taken / total.toFloat()
    val on = c.onHero
    Box(
        Modifier.fillMaxWidth().softShadow(shape, 12.dp).clip(shape)
            .background(Brush.linearGradient(listOf(c.heroStart, lerp(c.heroStart, c.heroEnd, 0.55f), c.heroEnd)))
            .semantics(mergeDescendants = true) {},
    ) {
        // soft glass highlight in the corner, like frosted light on the card
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * 0.9f, center = Offset(size.width * 0.95f, -size.height * 0.15f))
        }
        Column(Modifier.padding(horizontal = Space[5], vertical = Space[4])) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.SemiBold), color = on)
                    Spacer(Modifier.height(Space[3]))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space[6])) {
                        HeroFigure(stringResource(R.string.progress_total), total.toString(), on)
                        HeroFigure(stringResource(R.string.status_taken), taken.toString(), on)
                    }
                }
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                        val sw = 8.dp.toPx()
                        drawArc(on.copy(alpha = 0.22f), 0f, 360f, false, style = Stroke(sw))
                        drawArc(Brush.sweepGradient(listOf(on.copy(alpha = 0.7f), on, on.copy(alpha = 0.7f))), -90f, 360f * ratio, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(ratio * 100).toInt()}%", style = AppTheme.type.headline.copy(fontWeight = FontWeight.Bold), color = on)
                        Text(stringResource(R.string.progress_complete_word), style = AppTheme.type.labelSm.copy(fontSize = 10.sp), color = on.copy(alpha = 0.85f))
                    }
                }
            }
            Spacer(Modifier.height(Space[3]))
            Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
                CountChip(Icons.Rounded.Check, "$taken " + stringResource(R.string.status_taken))
                CountChip(Icons.Rounded.Close, "$skipped " + stringResource(R.string.status_skipped))
                CountChip(Icons.Rounded.Schedule, "$upcoming " + stringResource(R.string.status_upcoming))
            }
        }
    }
}

@Composable
private fun HeroFigure(label: String, value: String, color: Color) {
    Column {
        Text(label, style = AppTheme.type.bodySm, color = color.copy(alpha = 0.85f), maxLines = 1)
        Text(value, style = AppTheme.type.headlineLg.copy(fontWeight = FontWeight.Medium), color = color)
    }
}

/** White pill on the gradient card: "✓ 1 Taken". */
@Composable
private fun CountChip(icon: ImageVector, text: String) {
    val c = AppTheme.colors
    Row(
        Modifier.background(Color.White.copy(alpha = if (c.isDark) 0.16f else 0.95f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (c.isDark) c.onHero else c.accent
        Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = AppTheme.type.labelSm, color = fg, maxLines = 1)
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
        val shape = RoundedCornerShape(12.dp)
        val cardBg = if (look == DoseLook.Taken || look == DoseLook.Planned || look == DoseLook.Open) c.surface else lerp(c.surface, s.soft, if (c.isDark) 0.35f else 0.4f)
        Row(
            Modifier.weight(1f).padding(vertical = 6.dp).softShadow(shape, 6.dp).clip(shape).background(cardBg)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
                .heightIn(min = 84.dp).padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (hm, ampm) = splitTimeParts(time)
            Column(
                Modifier.widthIn(min = 62.dp).background(lerp(c.surface, s.soft, 0.75f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(hm, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
                if (ampm.isNotEmpty()) Text(ampm.uppercase(), style = AppTheme.type.labelSm, color = c.textMuted)
            }
            Spacer(Modifier.width(10.dp))
            val (glyph, fg, bg) = unitArt(doseUnit, c)
            Box(Modifier.size(44.dp).background(bg, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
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
    val shape = RoundedCornerShape(12.dp)
    val taken = takenTime != null
    Row(
        Modifier.fillMaxWidth().softShadow(shape, 6.dp).clip(shape).background(c.surface)
            .clickable(onClick = onClick, role = Role.Button).heightIn(min = 80.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (taken) {
            val (hm, ampm) = splitTimeParts(takenTime!!)
            Column(
                Modifier.widthIn(min = 62.dp).background(lerp(c.surface, c.successSoft, 0.75f), RoundedCornerShape(10.dp)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(hm, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
                if (ampm.isNotEmpty()) Text(ampm.uppercase(), style = AppTheme.type.labelSm, color = c.textMuted)
            }
            Spacer(Modifier.width(10.dp))
        }
        val (glyph, fg, bg) = unitArt(doseUnit, c)
        Box(Modifier.size(44.dp).background(bg, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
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
    val shape = RoundedCornerShape(12.dp)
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

/** Which part of the day a dose belongs to, for the "Morning · 2 medicines" sections on Today. */
fun daySection(hour: Int): Int = when (hour) {
    in 4..11 -> R.string.section_morning
    in 12..16 -> R.string.section_afternoon
    in 17..20 -> R.string.section_evening
    else -> R.string.section_night
}

/** "Morning ··· 2 medicines" above a group of dose cards. */
@Composable
fun DaySectionHeader(title: String, count: Int) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = Space[2], start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AppTheme.type.titleLg.copy(fontWeight = FontWeight.SemiBold), color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
        Text(androidx.compose.ui.res.pluralStringResource(R.plurals.section_count, count, count), style = AppTheme.type.bodySm, color = c.textMuted)
    }
}

/** A pill button on a dose card: filled (Taken / Take), soft (Upcoming) or grey (Snooze / More). */
@Composable
private fun DosePill(label: String, icon: ImageVector?, bg: Color, fg: Color, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
            .heightIn(min = 34.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint = fg, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)) }
        Text(label, style = AppTheme.type.labelSm, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Small grey chip under the name: "🕒 7:00 AM", "📊 16 left". */
@Composable
private fun InfoChip(icon: ImageVector, text: String, warn: Boolean = false) {
    val c = AppTheme.colors
    Row(
        Modifier.background(if (warn) c.warningSoft else c.surfaceSunken2, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (warn) c.onWarningSoft else c.textMuted, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = AppTheme.type.labelSm.copy(fontWeight = FontWeight.Medium), color = if (warn) c.onWarningSoft else c.textMuted, maxLines = 1)
    }
}

/**
 * One dose on Today, sample style: round medicine icon, a tag (meal or time), the name, the amount,
 * time and stock chips, and on the right the status button with Snooze / More under it.
 * Long-press opens the dose menu too.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DoseCard(
    time: String,
    title: String,
    amount: String,
    tag: String?,
    extra: String?,
    extraWarn: Boolean,
    look: DoseLook,
    doseUnit: String?,
    onClick: (() -> Unit)?,
    onPrimary: (() -> Unit)?,
    onSnooze: (() -> Unit)?,
    onMore: (() -> Unit)?,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().softShadow(shape, 6.dp).clip(shape).background(c.surface)
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onMore, role = Role.Button) else Modifier)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (glyph, fg, bg) = unitArt(doseUnit, c)
        Box(Modifier.size(42.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
            Icon(glyph, null, tint = fg, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            tag?.let {
                // meal note pink like the sample; taken green; snoozed amber
                val (tagBg, tagFg) = when (look) {
                    DoseLook.Taken -> c.successSoft to c.onSuccessSoft
                    DoseLook.Snoozed -> c.warningSoft to c.onWarningSoft
                    else -> c.dangerSoft.copy(alpha = if (c.isDark) 0.6f else 0.55f) to c.onDangerSoft
                }
                Text(it, style = AppTheme.type.labelSm.copy(fontSize = 11.sp), color = tagFg, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp).background(tagBg, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
            }
            Text(title, style = AppTheme.type.title.copy(fontWeight = FontWeight.SemiBold), color = if (look == DoseLook.Planned) c.textMuted else c.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(amount, style = AppTheme.type.bodySm, color = c.textMuted, maxLines = 1)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                InfoChip(Icons.Rounded.Schedule, time)
                extra?.let { InfoChip(Icons.Rounded.BarChart, it, extraWarn) }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(100.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (look) {
                DoseLook.Taken -> DosePill(stringResource(R.string.status_taken), Icons.Rounded.CheckCircle, c.accent, c.onAccent, onPrimary)
                DoseLook.Due -> DosePill(stringResource(R.string.action_take), Icons.Rounded.Check, c.accent, c.onAccent, onPrimary)
                DoseLook.Snoozed -> DosePill(stringResource(R.string.action_take), Icons.Rounded.Check, c.accent, c.onAccent, onPrimary)
                DoseLook.Open -> DosePill(stringResource(R.string.status_upcoming), Icons.Rounded.Schedule, c.accentSoft, c.onAccentSoft, onPrimary)
                DoseLook.Skipped -> DosePill(stringResource(R.string.status_skipped), Icons.Rounded.Close, c.dangerSoft, c.onDangerSoft, onPrimary)
                DoseLook.Missed -> DosePill(stringResource(R.string.status_missed), Icons.Rounded.PriorityHigh, c.dangerSoft, c.onDangerSoft, onPrimary)
                DoseLook.Planned -> DosePill(stringResource(R.string.status_planned), null, c.surfaceSunken2, c.textMuted, null)
            }
            when {
                onSnooze != null -> DosePill(stringResource(R.string.action_snooze), Icons.Rounded.Snooze, c.surfaceSunken2, c.text, onSnooze)
                onMore != null -> DosePill(stringResource(R.string.dose_more_short), Icons.Rounded.MoreHoriz, c.surfaceSunken2, c.text, onMore)
            }
        }
    }
}
