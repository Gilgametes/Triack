package com.triack.app.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.triack.app.core.designsystem.haptics.TriackHaptics
import com.triack.app.core.designsystem.haptics.rememberTriackHaptics

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalTriackPalette = staticCompositionLocalOf { TriackDarkPalette }
val LocalTriackHaptics = staticCompositionLocalOf<TriackHaptics> {
    error("LocalTriackHaptics not provided inside TriackTheme")
}

private val TriackDarkColorScheme = darkColorScheme(
    primary = TriackDarkPalette.activePillBg,
    onPrimary = TriackDarkPalette.activePillContent,
    secondary = TriackDarkPalette.accent,
    onSecondary = TriackDarkPalette.onAccent,
    tertiary = TriackColors.SilverMist,
    onTertiary = TriackDarkPalette.canvas,
    background = TriackDarkPalette.canvas,
    onBackground = TriackDarkPalette.textPrimary,
    surface = TriackDarkPalette.card,
    onSurface = TriackDarkPalette.textPrimary,
    surfaceVariant = TriackDarkPalette.elevated,
    onSurfaceVariant = TriackDarkPalette.textSecondary,
    outline = TriackDarkPalette.border,
    error = TriackDarkPalette.destructive,
    onError = TriackDarkPalette.textPrimary,
)

private val TriackLightColorScheme = lightColorScheme(
    primary = TriackLightPalette.activePillBg,
    onPrimary = TriackLightPalette.activePillContent,
    secondary = TriackLightPalette.accent,
    onSecondary = TriackLightPalette.onAccent,
    tertiary = TriackLightPalette.textSecondary,
    onTertiary = TriackLightPalette.card,
    background = TriackLightPalette.canvas,
    onBackground = TriackLightPalette.textPrimary,
    surface = TriackLightPalette.card,
    onSurface = TriackLightPalette.textPrimary,
    surfaceVariant = TriackLightPalette.elevated,
    onSurfaceVariant = TriackLightPalette.textSecondary,
    outline = TriackLightPalette.border,
    error = TriackLightPalette.destructive,
    onError = TriackLightPalette.card,
)

object TriackThemeTokens {
    val palette: TriackPalette
        @Composable get() = LocalTriackPalette.current
}

@Composable
fun rememberPrefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

@Composable
fun TriackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val haptics = rememberTriackHaptics()
    val reducedMotion = rememberPrefersReducedMotion()
    val palette = if (darkTheme) TriackDarkPalette else TriackLightPalette
    val colorScheme = if (darkTheme) TriackDarkColorScheme else TriackLightColorScheme

    CompositionLocalProvider(
        LocalTriackPalette provides palette,
        LocalTriackHaptics provides haptics,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TriackTypography.MaterialTypography,
            content = content,
        )
    }
}
