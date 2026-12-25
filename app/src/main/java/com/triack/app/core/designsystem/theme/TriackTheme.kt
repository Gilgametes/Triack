package com.triack.app.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.NoOpTriackSoundController
import com.triack.app.core.designsystem.audio.SoundProfile
import com.triack.app.core.designsystem.audio.TriackSoundController
import com.triack.app.core.designsystem.haptics.TriackHaptics
import com.triack.app.core.designsystem.haptics.rememberTriackHaptics
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.CardCornerStyle
import com.triack.app.domain.preferences.GlassIntensity
import com.triack.app.domain.preferences.MotionPreference
import com.triack.app.domain.preferences.TriackStartTab
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import dev.chrisbanes.haze.HazeState

@Immutable
data class TriackCustomizationTokens(
    val accentPreset: AccentPreset = AccentPreset.VOLT,
    val glassIntensity: GlassIntensity = GlassIntensity.LIQUID_CRYSTAL,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.BALANCED,
    val motionPreference: MotionPreference = MotionPreference.SYSTEM,
    val startTab: TriackStartTab = TriackStartTab.HOME,
    val gridColumnCount: Int = 3,
    val showDockLabels: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val soundProfile: SoundProfile = SoundProfile.CRYSTAL,
    val soundVolume: Float = 0.65f,
    val hapticsEnabled: Boolean = true,
) {
    companion object {
        fun fromPreferences(prefs: UserPreferencesSnapshot): TriackCustomizationTokens =
            TriackCustomizationTokens(
                accentPreset = prefs.accentPreset,
                glassIntensity = prefs.glassIntensity,
                cardCornerStyle = prefs.cardCornerStyle,
                motionPreference = prefs.motionPreference,
                startTab = prefs.startTab,
                gridColumnCount = prefs.gridColumnCount.coerceIn(2, 4),
                showDockLabels = prefs.showDockLabels,
                soundEffectsEnabled = prefs.soundEffectsEnabled,
                soundProfile = prefs.soundProfile,
                soundVolume = prefs.soundVolume,
                hapticsEnabled = prefs.hapticsEnabled,
            )
    }
}

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }
val LocalTriackHazeState = compositionLocalOf<HazeState?> { null }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalTriackPalette = staticCompositionLocalOf { TriackDarkPalette }
val LocalTriackShapes = staticCompositionLocalOf { TriackCustomShapes() }
val LocalTriackCustomization = staticCompositionLocalOf { TriackCustomizationTokens() }
val LocalTriackHaptics = staticCompositionLocalOf<TriackHaptics> {
    error("LocalTriackHaptics not provided inside TriackTheme")
}

object TriackThemeTokens {
    val palette: TriackPalette
        @Composable get() = LocalTriackPalette.current

    val shapes: TriackCustomShapes
        @Composable get() = LocalTriackShapes.current

    val customization: TriackCustomizationTokens
        @Composable get() = LocalTriackCustomization.current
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
    preferences: UserPreferencesSnapshot = UserPreferencesSnapshot(),
    soundController: TriackSoundController = NoOpTriackSoundController,
    content: @Composable () -> Unit,
) {
    val haptics = rememberTriackHaptics(enabled = preferences.hapticsEnabled)
    val systemReducedMotion = rememberPrefersReducedMotion()
    val reducedMotion = when (preferences.motionPreference) {
        MotionPreference.SYSTEM -> systemReducedMotion
        MotionPreference.FULL -> false
        MotionPreference.REDUCED -> true
    }

    val palette = remember(darkTheme, preferences.accentPreset, preferences.glassIntensity) {
        buildTriackPalette(
            darkTheme = darkTheme,
            accentPreset = preferences.accentPreset,
            glassIntensity = preferences.glassIntensity,
        )
    }
    val customShapes = remember(preferences.cardCornerStyle) {
        TriackCustomShapes.fromStyle(preferences.cardCornerStyle)
    }
    val customization = remember(preferences) {
        TriackCustomizationTokens.fromPreferences(preferences)
    }

    val colorScheme = remember(palette, darkTheme) {
        if (darkTheme) {
            darkColorScheme(
                primary = palette.activePillBg,
                onPrimary = palette.activePillContent,
                secondary = palette.accent,
                onSecondary = palette.onAccent,
                tertiary = TriackColors.SilverMist,
                onTertiary = palette.canvas,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.card,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.elevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.destructive,
                onError = palette.textPrimary,
            )
        } else {
            lightColorScheme(
                primary = palette.activePillBg,
                onPrimary = palette.activePillContent,
                secondary = palette.accent,
                onSecondary = palette.onAccent,
                tertiary = palette.textSecondary,
                onTertiary = palette.card,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.card,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.elevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.destructive,
                onError = palette.card,
            )
        }
    }

    CompositionLocalProvider(
        LocalTriackPalette provides palette,
        LocalTriackShapes provides customShapes,
        LocalTriackCustomization provides customization,
        LocalTriackHaptics provides haptics,
        LocalTriackSound provides soundController,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TriackTypography.MaterialTypography,
            content = content,
        )
    }
}
