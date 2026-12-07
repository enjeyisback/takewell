package com.medreminder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Space

/** S02 today's progress. */
@Composable
fun ProgressRing(taken: Int, total: Int, modifier: Modifier = Modifier, diameter: Int = 72) {
    val c = AppTheme.colors
    val done = total > 0 && taken >= total
    val a11y = stringResource(R.string.progress_today, taken, total)
    Box(modifier.size(diameter.dp).semantics(mergeDescendants = true) { contentDescription = a11y }, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { if (total == 0) 0f else taken / total.toFloat() },
            modifier = Modifier.size(diameter.dp),
            color = if (done) c.success else c.accent,
            trackColor = c.surfaceSunken,
            strokeWidth = 8.dp,
        )
        if (done) Icon(Icons.Rounded.CheckCircle, null, tint = c.success, modifier = Modifier.size(28.dp))
        else Text(stringResource(R.string.progress_center, taken, total), style = AppTheme.type.label.copy(fontFeatureSettings = "tnum"), color = c.text)
    }
}

/** S12 adherence %, streak, counts. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(Radius.md), color = c.surface, border = BorderStroke(1.dp, c.border),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label, $value" },
    ) {
        Column(Modifier.padding(Space[4]), verticalArrangement = Arrangement.spacedBy(Space[1])) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Icon(it, null, tint = c.accent, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(Space[1])) }
                Text(value, style = AppTheme.type.display.copy(fontFeatureSettings = "tnum"), color = c.text)
            }
            Text(label, style = AppTheme.type.labelSm, color = c.textMuted)
        }
    }
}

enum class PermissionState { NotGranted, Granted, DeniedPermanently }

/** S01 / S02 banner / S19. Status is read before the action. */
@Composable
fun PermissionCard(
    title: String,
    reason: String,
    state: PermissionState,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    required: Boolean = true,
    icon: ImageVector? = null,
) {
    val c = AppTheme.colors
    val stateText = stringResource(if (state == PermissionState.Granted) R.string.state_granted else R.string.state_not_granted)
    Surface(
        shape = RoundedCornerShape(Radius.md), color = c.surface,
        border = BorderStroke(1.dp, if (required && state != PermissionState.Granted) c.accent else c.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Space[4]), verticalArrangement = Arrangement.spacedBy(Space[2])) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = stateText },
            ) {
                icon?.let { Icon(it, null, tint = c.accent); Spacer(Modifier.width(Space[3])) }
                Text(title, style = AppTheme.type.title, color = c.text, modifier = Modifier.weight(1f))
                if (state == PermissionState.Granted) StatusPill(ChipStatus.Taken, text = stateText)
            }
            if (state != PermissionState.Granted) {
                Text(reason, style = AppTheme.type.bodySm, color = c.textMuted)
                AppButton(
                    text = stringResource(if (state == PermissionState.DeniedPermanently) R.string.action_open_settings else R.string.action_allow),
                    onClick = onAction,
                    variant = if (required) ButtonVariant.Primary else ButtonVariant.Secondary,
                    size = ButtonSize.Sm,
                )
            }
        }
    }
}

/** S02 / S03 / S12. The illustration slot gets original art later; decorative for TalkBack. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val c = AppTheme.colors
    Column(
        modifier.fillMaxWidth().padding(Space[6]),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space[3]),
    ) {
        Box(Modifier.size(120.dp).background(c.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.onAccentSoft, modifier = Modifier.size(56.dp))
        }
        Text(title, style = AppTheme.type.title, color = c.text, textAlign = TextAlign.Center)
        Text(body, style = AppTheme.type.bodySm, color = c.textMuted, textAlign = TextAlign.Center)
        actionLabel?.let { AppButton(it, onAction) }
    }
}
