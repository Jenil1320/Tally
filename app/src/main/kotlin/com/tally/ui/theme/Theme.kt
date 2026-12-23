package com.tally.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/**
 * The theme root. Wrap the whole app (and every preview and screenshot test) in it.
 * It publishes the app's tokens, read through [TallyTheme], and [LocalReduceMotion].
 * It also maps the colours to Material 3, for the few stock parts the app uses (the
 * date picker, dialogs and sheets).
 */
@Composable
fun TallyTheme(
    dark: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = rememberSystemReduceMotion(),
    content: @Composable () -> Unit,
) {
    val colors = if (dark) darkColors else lightColors
    val typography = rememberTallyTypography()
    val materialScheme = remember(colors) { colors.toMaterialColorScheme() }
    val materialTypography = remember(typography) { typography.toMaterialTypography() }

    CompositionLocalProvider(
        LocalTallyColors provides colors,
        LocalTallyTypography provides typography,
        LocalReduceMotion provides reduceMotion,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = materialTypography,
            content = content,
        )
    }
}

/**
 * [TallyTheme] in the colours the user chose in Settings. Draws nothing until the
 * choice is read, so the app never opens in one theme and jumps to the other.
 */
@Composable
fun ChosenTheme(
    preferences: ThemePreferences,
    content: @Composable () -> Unit,
) {
    val choice by preferences.choice.collectAsState(initial = null)
    choice?.let { TallyTheme(dark = it.isDark(phoneIsDark = isSystemInDarkTheme()), content = content) }
}

/**
 * Ergonomic accessor: `TallyTheme.colors`, `TallyTheme.typography`, etc. inside
 * any composable, mirroring `MaterialTheme.*`.
 */
object TallyTheme {
    val colors: TallyColors
        @Composable @ReadOnlyComposable
        get() = LocalTallyColors.current
    val typography: TallyTypography
        @Composable @ReadOnlyComposable
        get() = LocalTallyTypography.current
    val shapes: TallyShapes = TallyShapes()
    val spacing: TallySpacing = TallySpacing()
}

private fun TallyColors.toMaterialColorScheme() =
    (if (isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = gauge,
        onPrimary = onGauge,
        primaryContainer = tint,
        onPrimaryContainer = onTint,
        secondary = gauge,
        onSecondary = onGauge,
        secondaryContainer = tint,
        onSecondaryContainer = onTint,
        background = ground,
        onBackground = ink,
        surface = card,
        onSurface = ink,
        surfaceVariant = line,
        onSurfaceVariant = mid,
        surfaceContainerLowest = card,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = line,
        surfaceTint = card,
        error = bad,
        onError = card,
        outline = mid,
        outlineVariant = line,
    )

private fun TallyTypography.toMaterialTypography() =
    Typography(
        headlineLarge = title,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = row,
        titleSmall = support,
        bodyLarge = text,
        bodyMedium = text,
        bodySmall = support,
        labelLarge = row,
        labelMedium = support,
        labelSmall = support,
    )
