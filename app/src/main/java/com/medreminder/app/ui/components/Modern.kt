package com.medreminder.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.medreminder.app.ui.theme.AppColors
import com.medreminder.app.ui.theme.AppTheme

/** Card corner used across the app. */
val CardShape = RoundedCornerShape(12.dp)

/** Soft accent-tinted drop shadow used by cards and buttons. */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 10.dp): Modifier {
    val c = AppTheme.colors
    val tint = if (c.isDark) Color.Black.copy(alpha = 0.4f) else c.accent.copy(alpha = 0.18f)
    return this.shadow(elevation, shape, clip = false, ambientColor = tint, spotColor = tint)
}

/** Periwinkle wash behind the top of a tab; put it first in a Box under the screen's Column. */
@Composable
fun ScreenBackdrop(modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Box(modifier.fillMaxWidth().height(420.dp).background(Brush.verticalGradient(listOf(lerp(c.bg, c.backdrop, if (c.isDark) 0.6f else 0.85f), lerp(c.bg, c.backdrop, 0.35f), c.bg))))
}

/** Rounded white header button (bell, settings, share, add). */
@Composable
fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit, accent: Boolean = false) {
    val c = AppTheme.colors
    val shape = androidx.compose.foundation.shape.CircleShape
    Surface(onClick = onClick, shape = shape, color = if (accent) c.accent else c.surface.copy(alpha = if (c.isDark) 0.7f else 0.75f), contentColor = if (accent) c.onAccent else c.text,
        modifier = Modifier.size(42.dp).softShadow(shape, 6.dp).semantics { contentDescription = label }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, modifier = Modifier.size(22.dp)) }
    }
}

/** Medicine glyph and tile colours by dose unit: (icon, tint, tile background). */
fun unitArt(unit: String?, c: AppColors): Triple<ImageVector, Color, Color> = when (unit) {
    "ml", "drop" -> Triple(MedIcons.forUnit(unit), c.chartWater, lerp(c.surface, c.chartWaterSoft, 0.55f))
    "capsule" -> Triple(MedIcons.Capsule, c.danger, c.avatarPink)
    "puff" -> Triple(MedIcons.forUnit(unit), c.warning, c.avatarYellow)
    "unit" -> Triple(MedIcons.forUnit(unit), c.accent, c.accentSoft)
    else -> Triple(MedIcons.Tablet, c.success, c.avatarMint)
}

/** Rounded-square medicine tile. */
@Composable
fun MedTile(doseUnit: String?, size: Dp = 44.dp) {
    val (glyph, fg, bg) = unitArt(doseUnit, AppTheme.colors)
    Box(Modifier.size(size).background(bg, RoundedCornerShape(size * 0.24f)), contentAlignment = Alignment.Center) {
        Icon(glyph, null, tint = fg, modifier = Modifier.size(size * 0.55f))
    }
}

/** Rounded-square icon tile in any colour (menu rows on Me, stock on detail). */
@Composable
fun IconTile(icon: ImageVector, fg: Color, bg: Color, size: Dp = 44.dp) {
    Box(Modifier.size(size).background(bg, RoundedCornerShape(size * 0.24f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(size * 0.55f))
    }
}

/** One number in a [StatTiles] row. */
data class Stat(val value: String, val label: String, val color: Color)

/** A white card with 2–4 big numbers side by side ("5 Scheduled · 1 As needed · 0 Paused"). */
@Composable
fun StatTiles(stats: List<Stat>, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Surface(shape = CardShape, color = c.surface, modifier = modifier.fillMaxWidth().softShadow(CardShape, 8.dp)) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(10.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            stats.forEach { s ->
                androidx.compose.foundation.layout.Column(
                    Modifier.weight(1f).background(lerp(c.surface, s.color, if (c.isDark) 0.18f else 0.1f), RoundedCornerShape(12.dp))
                        .padding(vertical = 12.dp, horizontal = 6.dp)
                        .semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.material3.Text(s.value, style = AppTheme.type.headline.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = s.color, maxLines = 1)
                    androidx.compose.material3.Text(s.label, style = AppTheme.type.labelSm, color = c.textMuted, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}
