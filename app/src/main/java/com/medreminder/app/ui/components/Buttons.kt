package com.medreminder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Size
import com.medreminder.app.ui.theme.Space

/**
 * Primary = filled accent ("Take Now"). Tonal = sunken fill + accent text ("Snooze 5m").
 * Secondary = surface + border. Ghost = text only ("Edit", "Invite", "View details").
 */
enum class ButtonVariant { Primary, Tonal, Secondary, Ghost, Danger, Inverse }
enum class ButtonSize(val height: Dp) { Sm(Size.buttonSm), Md(Size.buttonMd), Lg(Size.buttonLg) }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Md,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    fullWidth: Boolean = false,
) {
    val c = AppTheme.colors
    val (container, content) = when (variant) {
        ButtonVariant.Primary -> c.accent to c.onAccent
        ButtonVariant.Tonal -> c.surfaceSunken to c.accent
        ButtonVariant.Secondary -> c.surface to c.text
        ButtonVariant.Ghost -> Color.Transparent to c.accent
        ButtonVariant.Danger -> c.danger to c.onDanger
        ButtonVariant.Inverse -> c.inverse to c.onInverse
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border = when {
        focused -> BorderStroke(2.dp, c.focus)
        variant == ButtonVariant.Secondary -> BorderStroke(1.dp, c.border)
        else -> null
    }
    val loadingLabel = stringResource(R.string.state_loading)
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = CircleShape,
        border = border,
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = if (variant == ButtonVariant.Ghost) Color.Transparent else c.surfaceSunken2,
            disabledContentColor = c.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = if (variant == ButtonVariant.Ghost) Space[2] else Space[4]),
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .height(size.height)
            .semantics { if (loading) stateDescription = loadingLabel },
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = content, strokeWidth = 2.dp)
            Spacer(Modifier.width(Space[2]))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Size.iconSm))
            Spacer(Modifier.width(Space[1]))
        }
        Text(text, style = AppTheme.type.label)
    }
}

enum class IconButtonStyle { Outlined, Tonal, Filled }

/**
 * Outlined = 40dp rounded square on surface with border (back, share, settings, sound toggle).
 * Tonal = 36dp circle, sunken fill, accent icon (mark-as-taken check in a dose row).
 * Filled = 48dp circle, accent fill (centre "+" in the bottom nav).
 * The touch target is always at least 48dp.
 */
@Composable
fun AppIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: IconButtonStyle = IconButtonStyle.Outlined,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    val (bg, fg, visual) = when (style) {
        IconButtonStyle.Outlined -> Triple(c.surface, c.text, Size.iconButton)
        IconButtonStyle.Tonal -> Triple(c.surfaceSunken, c.accent, 36.dp)
        IconButtonStyle.Filled -> Triple(c.accent, c.onAccent, Size.navFab)
    }
    val shape = if (style == IconButtonStyle.Outlined) RoundedCornerShape(Radius.md) else CircleShape
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    androidx.compose.foundation.layout.Box(
        modifier.size(maxOf(visual, Size.touchMin)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            color = bg,
            contentColor = fg,
            interactionSource = interaction,
            border = when {
                focused -> BorderStroke(2.dp, c.focus)
                style == IconButtonStyle.Outlined -> BorderStroke(1.dp, c.border)
                else -> null
            },
            shadowElevation = if (style == IconButtonStyle.Filled) 2.dp else 0.dp,
            modifier = Modifier.size(visual).semantics { this.contentDescription = contentDescription },
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(if (style == IconButtonStyle.Filled) Size.icon else Size.iconSm))
            }
        }
    }
}

enum class AlarmActionKind { Take, Snooze, Skip }

/** Big actions on the full-screen alarm (S09). Always on alarm-bg, so colours ignore light/dark. */
@Composable
fun AlarmActionButton(
    text: String,
    kind: AlarmActionKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = AppTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val (container, content, height) = when (kind) {
        AlarmActionKind.Take -> Triple(c.alarmAction, c.onAlarmAction, Size.alarmButton)
        AlarmActionKind.Snooze -> Triple(Color.Transparent, c.onAlarm, Size.buttonLg)
        AlarmActionKind.Skip -> Triple(Color.Transparent, c.onAlarmMuted, Size.buttonMd)
    }
    val border = when {
        focused -> BorderStroke(3.dp, c.onAlarm)
        kind == AlarmActionKind.Snooze -> BorderStroke(1.5.dp, c.onAlarmMuted)
        else -> null
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = border,
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = container, contentColor = content,
            disabledContainerColor = container.copy(alpha = 0.5f), disabledContentColor = content.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .scale(if (pressed) 0.96f else 1f),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Size.icon))
            Spacer(Modifier.width(Space[2]))
        }
        Text(text, style = if (kind == AlarmActionKind.Take) AppTheme.type.titleLg else AppTheme.type.label)
    }
}
