package com.triack.app.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
val LocalTriackHaptics = staticCompositionLocalOf<TriackHaptics> {
    error("LocalTriackHaptics not provided inside TriackTheme")
}

private val TriackDarkColorScheme = darkColorScheme(
    primary = TriackColors.ChampagneAmber,
    onPrimary = TriackColors.VoidCanvas,
    secondary = TriackColors.SilverMist,
    onSecondary = TriackColors.VoidCanvas,
    tertiary = TriackColors.WarmAmberGlow,
    onTertiary = TriackColors.VoidCanvas,
    background = TriackColors.VoidCanvas,
    onBackground = TriackColors.ObsidianPearl,
    surface = TriackColors.ElevatedSurface,
    onSurface = TriackColors.ObsidianPearl,
    surfaceVariant = TriackColors.InteractiveCard,
    onSurfaceVariant = TriackColors.MutedTitanium,
    outline = TriackColors.SubtleGraphite,
    error = TriackColors.CrimsonRuby,
    onError = TriackColors.ObsidianPearl,
)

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
    content: @Composable () -> Unit,
) {
    val haptics = rememberTriackHaptics()
    val reducedMotion = rememberPrefersReducedMotion()
    CompositionLocalProvider(
        LocalTriackHaptics provides haptics,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = TriackDarkColorScheme,
            typography = TriackTypography.MaterialTypography,
            content = content,
        )
    }
}
