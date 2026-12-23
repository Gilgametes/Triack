package com.triack.app.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.triack.app.R

val TextStyle.tabular: TextStyle
    get() = copy(fontFeatureSettings = "tnum")

fun formatTabularText(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    text.forEachIndexed { index, ch ->
        if (ch == '.' || ch == ':') {
            addStyle(SpanStyle(fontFeatureSettings = "pnum"), index, index + 1)
        }
    }
}

object TriackTypography {
    @OptIn(ExperimentalTextApi::class)
    val GroteskFamily = FontFamily(
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400)),
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
    )

    @OptIn(ExperimentalTextApi::class)
    val DotoDisplayFamily = FontFamily(
        Font(
            resId = R.font.doto,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
        Font(
            resId = R.font.doto,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
        Font(
            resId = R.font.doto,
            weight = FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(800)),
        ),
    )

    @OptIn(ExperimentalTextApi::class)
    val MonoTelemetryFamily = FontFamily(
        Font(
            resId = R.font.jetbrains_mono,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
        Font(
            resId = R.font.jetbrains_mono,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
    )

    val HeroTitle = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.8).sp,
        color = TriackColors.ObsidianPearl,
    )

    val DisplayTitle = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.6).sp,
        color = TriackColors.ObsidianPearl,
    )

    val EditorialPlateTitle = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.5).sp,
        color = TriackColors.ObsidianPearl,
    )

    val DotoRank = TextStyle(
        fontFamily = DotoDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.ObsidianPearl,
    )

    val BentoHeroMetric = TextStyle(
        fontFamily = DotoDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.ObsidianPearl,
    )

    val BentoMetricMedium = TextStyle(
        fontFamily = DotoDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.ObsidianPearl,
    )

    val BentoMetricCompact = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.ObsidianPearl,
    )

    val SectionTitle = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
        color = TriackColors.ObsidianPearl,
    )

    val CardTitle = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
        color = TriackColors.ObsidianPearl,
    )

    val CardTitleCompact = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = TriackColors.ObsidianPearl,
    )

    val ButtonLabel = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = TriackColors.ObsidianPearl,
    )

    val Body = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        color = TriackColors.MutedTitanium,
    )

    val BodyCompact = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = TriackColors.MutedTitanium,
    )

    val NumericMeta = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.MutedTitanium,
    )

    val MonoMeta = TextStyle(
        fontFamily = MonoTelemetryFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.MutedTitanium,
    )

    val ChipLabel = TextStyle(
        fontFamily = GroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
        color = TriackColors.ObsidianPearl,
    )

    val MaterialTypography = Typography(
        displayLarge = HeroTitle,
        displayMedium = DisplayTitle,
        headlineMedium = SectionTitle,
        titleMedium = CardTitle,
        bodyMedium = Body,
        bodySmall = BodyCompact,
        labelLarge = ButtonLabel,
        labelMedium = NumericMeta,
        labelSmall = ChipLabel,
    )
}
