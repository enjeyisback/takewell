package com.medreminder.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppColors
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Size
import com.medreminder.app.ui.theme.Space

/** Mirrors tokens.json dose_status plus two medication states. Outlined icons, like the sample. */
enum class ChipStatus(val icon: ImageVector, @StringRes val label: Int) {
    Upcoming(Icons.Outlined.Schedule, R.string.status_upcoming),
    Due(Icons.Outlined.Medication, R.string.status_due),
    Snoozed(Icons.Outlined.Snooze, R.string.status_snoozed),
    Taken(Icons.Outlined.CheckCircle, R.string.status_taken),
    Skipped(Icons.Outlined.DoNotDisturbOn, R.string.status_skipped),
    Missed(Icons.Outlined.ErrorOutline, R.string.status_missed),
    LowStock(Icons.Outlined.Inventory2, R.string.status_low_stock),
    Paused(Icons.Outlined.PauseCircle, R.string.status_paused);

    /** Trailing pill: fg to bg. */
    fun pill(c: AppColors): Pair<Color, Color> = when (this) {
        Upcoming, Skipped, Paused -> c.textMuted to c.surfaceSunken
        Due -> c.onAccentSoft to c.accentSoft
        Snoozed, LowStock -> c.onWarningSoft to c.warningSoft
        Taken -> c.onSuccessSoft to c.successSoft
        Missed -> c.onDangerSoft to c.dangerSoft
    }

    /** Leading 40dp badge: fg to bg. */
    fun badge(c: AppColors): Pair<Color, Color> = when (this) {
        Upcoming, Skipped, Paused -> c.textMuted to c.surfaceSunken
        Due -> c.warning to c.avatarYellow
        Snoozed, LowStock -> c.onWarningSoft to c.warningSoft
        Taken -> c.success to c.successSoft
        Missed -> c.onDangerSoft to c.dangerSoft
    }
}

/** Trailing word pill: "Taken", "Active", "Missed". Text always present. */
@Composable
fun StatusPill(status: ChipStatus, modifier: Modifier = Modifier, text: String? = null, showIcon: Boolean = false) {
    val (fg, bg) = status.pill(AppTheme.colors)
    Row(
        modifier.background(bg, CircleShape).padding(horizontal = 10.dp, vertical = Space[1]),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space[1]),
    ) {
        if (showIcon) Icon(status.icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text ?: stringResource(status.label), style = AppTheme.type.labelSm, color = fg)
    }
}

/** Leading round icon badge on list rows. Decorative: the row's text carries the meaning. */
@Composable
fun StatusBadge(status: ChipStatus, modifier: Modifier = Modifier) {
    val (fg, bg) = status.badge(AppTheme.colors)
    IconBadge(status.icon, fg, bg, modifier)
}

@Composable
fun IconBadge(icon: ImageVector, fg: Color, bg: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = Size.badge) {
    Box(modifier.size(size).background(bg, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(size / 2))
    }
}
