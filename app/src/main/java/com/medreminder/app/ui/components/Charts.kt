package com.medreminder.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Space

/** Health card: title, subtitle, "View all >", then a chart or tiles. */
@Composable
fun ChartCard(
    title: String,
    subtitle: String?,
    onViewAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = AppTheme.colors
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = AppTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
                subtitle?.let { Text(it, style = AppTheme.type.bodySm, color = c.textMuted) }
            }
            onViewAll?.let {
                AppButton(
                    stringResource(R.string.action_view_all), it, variant = ButtonVariant.Ghost, size = ButtonSize.Sm,
                )
            }
        }
        Spacer(Modifier.height(Space[4]))
        content()
    }
}

/**
 * Rounded vertical bars with a right-hand axis (Daily Water). Bars under `goal` use the soft colour.
 * The whole chart is one TalkBack node: "Daily water, last 7 days: S 40, M 15, ...".
 */
@Composable
fun BarChart(values: List<Float>, labels: List<String>, axis: List<Int>, a11y: String, goal: Float, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val max = axis.max().toFloat()
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = a11y }) {
        Row(Modifier.fillMaxWidth().height(120.dp)) {
            Canvas(Modifier.weight(1f).fillMaxWidth().height(120.dp)) {
                val slot = size.width / values.size
                val barW = 16.dp.toPx()
                drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                values.forEachIndexed { i, v ->
                    val h = (v / max).coerceIn(0f, 1f) * size.height
                    drawRoundRect(
                        if (v >= goal) c.chartWater else c.chartWaterSoft,
                        topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                        size = GeoSize(barW, h), cornerRadius = CornerRadius(barW / 2),
                    )
                }
            }
            Column(Modifier.padding(start = Space[3]).height(120.dp), verticalArrangement = Arrangement.SpaceBetween) {
                axis.sortedDescending().forEach { Text(it.toString(), style = AppTheme.type.monoSm, color = c.chartAxis) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Space[2], end = 36.dp)) {
            labels.forEach { Text(it, style = AppTheme.type.labelSm, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
    }
}

/** Mood-style line with points and dashed guides; last point is highlighted. */
@Composable
fun LineChart(values: List<Float>, labels: List<String>, axis: List<Int>, a11y: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.chartMood) {
    val c = AppTheme.colors
    val lo = axis.min().toFloat(); val hi = axis.max().toFloat()
    if (values.size < 2) {
        Text(a11y, style = AppTheme.type.bodySm, color = c.textMuted, modifier = modifier)
        return
    }
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = a11y }) {
        Row(Modifier.fillMaxWidth().height(72.dp)) {
            Canvas(Modifier.weight(1f).height(72.dp).padding(horizontal = Space[5])) {
                fun y(v: Float) = size.height - (v - lo) / (hi - lo) * size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                axis.forEach { drawLine(c.border, Offset(0f, y(it.toFloat())), Offset(size.width, y(it.toFloat())), 1.dp.toPx(), pathEffect = dash) }
                val step = size.width / (values.size - 1)
                val pts = values.mapIndexed { i, v -> Offset(i * step, y(v)) }
                pts.zipWithNext().forEach { (a, b) -> drawLine(color, a, b, 2.5.dp.toPx()) }
                pts.forEachIndexed { i, p ->
                    val last = i == pts.lastIndex
                    drawCircle(if (last || values[i] > lo + 1) color else c.chartAxis, radius = if (last) 5.dp.toPx() else 4.dp.toPx(), center = p)
                }
            }
            Column(Modifier.padding(start = Space[3]).height(72.dp), verticalArrangement = Arrangement.SpaceBetween) {
                axis.sortedDescending().forEach { Text(it.toString(), style = AppTheme.type.monoSm, color = c.chartAxis) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Space[3], end = 24.dp)) {
            labels.forEach { Text(it, style = AppTheme.type.monoSm, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
    }
}

/** Small sunken tile: "Sleep / 7h 40m". */
@Composable
fun VitalTile(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = AppTheme.colors
    Column(
        modifier.background(c.surfaceSunken, RoundedCornerShape(Radius.md))
            .then(if (onClick != null) Modifier.selectable(false, role = Role.Button, onClick = onClick) else Modifier)
            .padding(Space[3])
            .semantics(mergeDescendants = true) { contentDescription = "$label, $value" },
        verticalArrangement = Arrangement.spacedBy(Space[1]),
    ) {
        Text(label, style = AppTheme.type.labelSm.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = c.textMuted)
        Text(value, style = AppTheme.type.title, color = c.text)
    }
}

/** Per-day adherence level. Shape differs too: filled, tinted, grey, outlined. */
/** Empty = no doses that day; None = doses due, none taken; Planned = a future day with doses scheduled. */
enum class DayLevel { Full, High, Partial, None, Empty, Future, Planned }

data class CalendarDay(val day: Int, val level: DayLevel, val a11y: String)

/**
 * Record month grid. `days` covers the month; `leadingBlanks` = weekday offset of the 1st (0 = Sunday).
 */
@Composable
fun MonthCalendar(
    month: String,
    summary: String,
    weekdays: List<String>,
    leadingBlanks: Int,
    days: List<CalendarDay>,
    today: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDay: (Int) -> Unit,
    onDetails: (() -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Int? = null,
) {
    val c = AppTheme.colors
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(month, style = AppTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
                Text(summary, style = AppTheme.type.bodySm, color = c.textMuted)
            }
            AppIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.action_prev_month), onPrev, style = IconButtonStyle.Tonal)
            AppIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.action_next_month), onNext, style = IconButtonStyle.Tonal)
        }
        Spacer(Modifier.height(Space[3]))
        HorizontalDivider(color = c.border)
        Row(Modifier.fillMaxWidth().padding(vertical = Space[3])) {
            weekdays.forEach { Text(it, style = AppTheme.type.labelSm, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        val cells = List(leadingBlanks) { null } + days
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { d ->
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (d != null) DayDot(d, d.day == today, d.day == selected) { onDay(d.day) }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Space[3]), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            LegendDot(DayLevel.Full, "100%"); Spacer(Modifier.width(Space[3]))
            LegendDot(DayLevel.High, "~99%"); Spacer(Modifier.width(Space[3]))
            LegendDot(DayLevel.Partial, "~50%"); Spacer(Modifier.width(Space[3]))
            LegendDot(DayLevel.None, "0%")
        }
        if (onDetails != null) {
            Spacer(Modifier.height(Space[3]))
            HorizontalDivider(color = c.border)
            AppButton(stringResource(R.string.action_view_details), onDetails, variant = ButtonVariant.Ghost, fullWidth = true)
        }
    }
}

/** Fill and text colour for a calendar day. */
private fun DayLevel.colors(c: com.medreminder.app.ui.theme.AppColors): Pair<Color, Color> = when (this) {
    DayLevel.Full -> c.accent to c.onAccent
    DayLevel.High -> c.accentTrack to c.text
    DayLevel.Partial -> c.warningSoft to c.onWarningSoft
    DayLevel.None -> c.dangerSoft to c.onDangerSoft
    DayLevel.Planned -> c.surfaceSunken2 to c.text
    DayLevel.Empty -> Color.Transparent to c.text
    DayLevel.Future -> Color.Transparent to c.textMuted
}

@Composable
private fun DayDot(d: CalendarDay, isToday: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val (bg, fg) = d.level.colors(c)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    Box(
        Modifier.padding(3.dp).fillMaxSize()
            .then(if (isSelected) Modifier.softShadow(shape, 6.dp) else Modifier)
            .background(bg, shape)
            .then(
                when {
                    isSelected -> Modifier.border(2.dp, c.text, shape)
                    isToday -> Modifier.border(2.dp, c.accent, shape)
                    else -> Modifier
                },
            )
            .selectable(isSelected, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = d.a11y },
        contentAlignment = Alignment.Center,
    ) {
        Text(d.day.toString(), style = AppTheme.type.title.copy(fontFeatureSettings = "tnum", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            color = if (isToday && bg == Color.Transparent) c.accent else fg)
        if (d.level == DayLevel.Planned) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(4.dp).background(c.accent, CircleShape))
    }
}

@Composable
private fun LegendDot(level: DayLevel, label: String) {
    val c = AppTheme.colors
    Box(Modifier.size(12.dp).background(level.colors(c).first, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)))
    Spacer(Modifier.width(5.dp))
    Text(label, style = AppTheme.type.labelSm, color = c.textMuted)
}
