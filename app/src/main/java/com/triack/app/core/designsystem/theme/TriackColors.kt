package com.triack.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.GlassIntensity

@Immutable
data class TriackPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceLowest: Color,
    val card: Color,
    val elevated: Color,
    val raisedControl: Color,
    val floatingPillBackdrop: Color,
    val frostedCard: Color,
    val liquidGlassBackdrop: Color,
    val liquidGlassTint: Color,
    val liquidRimTop: Color,
    val liquidRimBottom: Color,
    val border: Color,
    val borderSubtle: Color,
    val frostedBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val activePillBg: Color,
    val activePillContent: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val destructive: Color,
)

fun buildTriackPalette(
    darkTheme: Boolean,
    accentPreset: AccentPreset = AccentPreset.VOLT,
    glassIntensity: GlassIntensity = GlassIntensity.LIQUID_CRYSTAL,
): TriackPalette {
    val base = if (darkTheme) TriackDarkPalette else TriackLightPalette
    val resolvedAccent = Color(if (darkTheme) accentPreset.darkAccentHex else accentPreset.lightAccentHex)
    val resolvedOnAccent = Color(if (darkTheme) accentPreset.darkOnAccentHex else accentPreset.lightOnAccentHex)

    val pillBackdropAlpha = when (glassIntensity) {
        GlassIntensity.LIQUID_CRYSTAL -> if (darkTheme) 0.56f else 0.72f
        GlassIntensity.FROSTED -> if (darkTheme) 0.76f else 0.84f
        GlassIntensity.SOLID -> if (darkTheme) 0.94f else 0.96f
    }
    val glassSurfaceAlpha = when (glassIntensity) {
        GlassIntensity.LIQUID_CRYSTAL -> if (darkTheme) 0.44f else 0.62f
        GlassIntensity.FROSTED -> if (darkTheme) 0.64f else 0.78f
        GlassIntensity.SOLID -> if (darkTheme) 0.92f else 0.94f
    }
    val rimTopAlpha = when (glassIntensity) {
        GlassIntensity.LIQUID_CRYSTAL -> if (darkTheme) 0.34f else 0.85f
        GlassIntensity.FROSTED -> if (darkTheme) 0.22f else 0.60f
        GlassIntensity.SOLID -> if (darkTheme) 0.12f else 0.24f
    }
    val rimBottomAlpha = when (glassIntensity) {
        GlassIntensity.LIQUID_CRYSTAL -> if (darkTheme) 0.14f else 0.30f
        GlassIntensity.FROSTED -> if (darkTheme) 0.08f else 0.18f
        GlassIntensity.SOLID -> if (darkTheme) 0.04f else 0.08f
    }

    val backdropBase = if (darkTheme) Color(0xFF141418) else Color(0xFFFFFFFF)
    val glassTint = if (darkTheme) {
        Color.White.copy(alpha = if (glassIntensity == GlassIntensity.LIQUID_CRYSTAL) 0.05f else 0.03f)
    } else {
        Color.White.copy(alpha = if (glassIntensity == GlassIntensity.LIQUID_CRYSTAL) 0.32f else 0.48f)
    }

    return base.copy(
        accent = resolvedAccent,
        onAccent = resolvedOnAccent,
        floatingPillBackdrop = backdropBase.copy(alpha = pillBackdropAlpha),
        frostedCard = if (darkTheme) Color(0xFF16161B).copy(alpha = glassSurfaceAlpha) else Color(0xFF141414).copy(alpha = 0.74f),
        liquidGlassBackdrop = backdropBase.copy(alpha = glassSurfaceAlpha),
        liquidGlassTint = glassTint,
        liquidRimTop = Color.White.copy(alpha = rimTopAlpha),
        liquidRimBottom = if (darkTheme) Color.White.copy(alpha = rimBottomAlpha) else Color.Black.copy(alpha = rimBottomAlpha * 0.45f),
    )
}

val TriackDarkPalette = TriackPalette(
    isDark = true,
    canvas = Color(0xFF0A0A0A),
    surfaceLowest = Color(0xFF0F0F0F),
    card = Color(0xFF141414),
    elevated = Color(0xFF1E1E1E),
    raisedControl = Color(0xFF282828),
    floatingPillBackdrop = Color(0x8F141418),
    frostedCard = Color(0xA6141414),
    liquidGlassBackdrop = Color(0x70141418),
    liquidGlassTint = Color.White.copy(alpha = 0.05f),
    liquidRimTop = Color.White.copy(alpha = 0.34f),
    liquidRimBottom = Color.White.copy(alpha = 0.14f),
    border = Color.White.copy(alpha = 0.08f),
    borderSubtle = Color.White.copy(alpha = 0.05f),
    frostedBorder = Color.White.copy(alpha = 0.14f),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFF9E9EA8),
    textTertiary = Color(0xFF6E6E78),
    activePillBg = Color(0xFFFFFFFF),
    activePillContent = Color(0xFF0A0A0A),
    accent = Color(0xFFD9F93B),
    onAccent = Color(0xFF0A0A0A),
    success = Color(0xFF34D399),
    destructive = Color(0xFFF87171),
)

val TriackLightPalette = TriackPalette(
    isDark = false,
    canvas = Color(0xFFF6F6F5),
    surfaceLowest = Color(0xFFEEEEEC),
    card = Color(0xFFFFFFFF),
    elevated = Color(0xFFEFEFED),
    raisedControl = Color(0xFFE4E4E1),
    floatingPillBackdrop = Color(0xB8FFFFFF),
    frostedCard = Color(0xBF141414),
    liquidGlassBackdrop = Color(0x9EFFFFFF),
    liquidGlassTint = Color.White.copy(alpha = 0.32f),
    liquidRimTop = Color.White.copy(alpha = 0.85f),
    liquidRimBottom = Color.Black.copy(alpha = 0.12f),
    border = Color(0xFFE5E5E5),
    borderSubtle = Color(0xFFEEEEEE),
    frostedBorder = Color(0x26000000),
    textPrimary = Color(0xFF111111),
    textSecondary = Color(0xFF5C5C64),
    textTertiary = Color(0xFF8A8A93),
    activePillBg = Color(0xFF111111),
    activePillContent = Color(0xFFFFFFFF),
    accent = Color(0xFF111111),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF16A34A),
    destructive = Color(0xFFDC2626),
)

object TriackColors {
    val VoidCanvas = Color(0xFF0A0A0A)
    val SurfaceLowest = Color(0xFF0F0F0F)
    val ElevatedSurface = Color(0xFF141414)
    val InteractiveCard = Color(0xFF1E1E1E)
    val RaisedControl = Color(0xFF282828)

    val GlassBackdrop = Color(0xCC141414)
    val FloatingPillBackdrop = Color(0xEB141414)

    val Hairline = Color(0x14FFFFFF)
    val HairlineSubtle = Color(0x0DFFFFFF)
    val SpecularTop = Color.White.copy(alpha = 0.24f)
    val SpecularBottom = Color.White.copy(alpha = 0.05f)

    val ObsidianPearl = Color(0xFFF5F5F5)
    val MutedTitanium = Color(0xFF9E9EA8)
    val SubtleGraphite = Color(0xFF6E6E78)
    val HairlineInk = Color(0xFF44444C)

    val SignatureVolt = Color(0xFFD9F93B)
    val ChampagneAmber = Color(0xFFD9F93B)
    val WarmAmberGlow = Color(0xFFA7C422)
    val ActionIvory = Color(0xFFFFFFFF)
    val SilverMist = Color(0xFFD4D4D8)
    val SlateCool = Color(0xFF71717A)
    val JadeMint = Color(0xFF34D399)
    val CrimsonRuby = Color(0xFFF87171)

    val HeatmapIdle = Color(0xFF181818)
    val HeatmapLow = Color(0xFF303814)
    val HeatmapMedium = Color(0xFF65781E)
    val HeatmapHigh = Color(0xFF9EB82B)
    val HeatmapPeak = Color(0xFFD9F93B)
}
