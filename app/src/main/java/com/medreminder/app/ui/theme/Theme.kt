package com.medreminder.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalAppColors = staticCompositionLocalOf { LightColors }
private val LocalAppType = staticCompositionLocalOf { DefaultType }

/** Access tokens as AppTheme.colors.accent, AppTheme.type.title. Never raw hex in components. */
object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
    val type: AppType
        @Composable @ReadOnlyComposable get() = LocalAppType.current
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val c = if (darkTheme) DarkColors else LightColors
    // Material components (TimePicker, Switch, dialogs) read the M3 scheme, so map roles onto it.
    val scheme = if (darkTheme) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent,
        primaryContainer = c.accentSoft, onPrimaryContainer = c.onAccentSoft,
        secondaryContainer = c.accentSoft, onSecondaryContainer = c.onAccentSoft,
        secondary = c.accentTrack,
        background = c.bg, onBackground = c.text,
        surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceSunken, onSurfaceVariant = c.textMuted,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surfaceSunken, surfaceContainer = c.surfaceSunken, surfaceContainerHigh = c.surfaceSunken2, surfaceContainerHighest = c.surfaceSunken2,
        inverseSurface = c.inverse, inverseOnSurface = c.onInverse,
        outline = c.borderInput, outlineVariant = c.border,
        error = c.danger, onError = c.onDanger,
        errorContainer = c.dangerSoft, onErrorContainer = c.onDangerSoft,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent,
        primaryContainer = c.accentSoft, onPrimaryContainer = c.onAccentSoft,
        secondaryContainer = c.accentSoft, onSecondaryContainer = c.onAccentSoft,
        secondary = c.accentTrack,
        background = c.bg, onBackground = c.text,
        surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceSunken, onSurfaceVariant = c.textMuted,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surfaceSunken, surfaceContainer = c.surfaceSunken, surfaceContainerHigh = c.surfaceSunken2, surfaceContainerHighest = c.surfaceSunken2,
        inverseSurface = c.inverse, inverseOnSurface = c.onInverse,
        outline = c.borderInput, outlineVariant = c.border,
        error = c.danger, onError = c.onDanger,
        errorContainer = c.dangerSoft, onErrorContainer = c.onDangerSoft,
    )
    val t = DefaultType
    val typography = MaterialTheme.typography.copy(
        displaySmall = t.display, headlineLarge = t.headlineLg, headlineSmall = t.headline,
        titleLarge = t.titleLg, titleMedium = t.title, titleSmall = t.label,
        bodyLarge = t.body, bodyMedium = t.bodySm, bodySmall = t.bodySm,
        labelLarge = t.label, labelMedium = t.labelSm, labelSmall = t.labelSm,
    )
    CompositionLocalProvider(LocalAppColors provides c, LocalAppType provides t) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
