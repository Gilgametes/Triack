package com.triack.app.core.designsystem.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.haptics.TriackHaptics
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.LocalTriackHazeState
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.preferences.GlassIntensity
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@Immutable
enum class LiquidGlassVariant {
    CHROME_CAPSULE,
    ACTION_PILL,
    SHEET_SURFACE,
    DETAIL_CARD,
}

/**
 * AGSL optical rim & subtle micro-dispersion shader inspired by Liquid Glass SDF optics.
 * Keeps center crystal clear for legibility while illuminating the curved upper-left bezel
 * with a chromatic specular highlight.
 */
private const val LIQUID_OPTICAL_RIM_AGSL = """
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float bezelWidth;
    uniform float specularAlpha;
    uniform float chromaticStrength;
    uniform float darkMode;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - (b - float2(r));
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = resolution * 0.5;
        float r = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));
        float2 p = fragCoord - halfSize;
        float sd = sdRoundedBox(p, halfSize, r);
        if (sd > 0.5) {
            return half4(0.0);
        }

        float distInside = max(0.0, -sd);
        float bezel = clamp(bezelWidth, 4.0, min(halfSize.x, halfSize.y));
        float rimT = clamp(1.0 - (distInside / bezel), 0.0, 1.0);
        float rimCurve = rimT * rimT * (3.0 - 2.0 * rimT);

        // Directional normal in smoothed corner field (-40 deg upper-left key light)
        float2 normVec = length(p) > 0.001 ? normalize(p) : float2(-0.7, -0.7);
        float2 lightDir = float2(-0.766, -0.642);
        float keyDot = clamp(dot(normVec, lightDir), 0.0, 1.0);
        float counterDot = clamp(dot(normVec, -lightDir), 0.0, 1.0);

        // Concentrated crisp rim ring + soft inner bevel caustics
        float edgeStroke = exp(-distInside * 0.85);
        float bevelWash = rimCurve * (0.28 * keyDot + 0.10 * counterDot);
        float specularIntensity = (edgeStroke * (0.42 + 0.58 * keyDot) + bevelWash) * specularAlpha;

        // Subtle chromatic edge shimmer strictly within bezel band
        float chromaPhase = (p.x - p.y) * 0.025;
        float chromaEdge = edgeStroke * rimT * chromaticStrength;
        float red = specularIntensity * (1.0 + chromaEdge * (0.35 + 0.65 * sin(chromaPhase)));
        float green = specularIntensity * (1.0 + chromaEdge * 0.10);
        float blue = specularIntensity * (1.0 + chromaEdge * (0.45 - 0.65 * cos(chromaPhase)));

        // Gentle vertical light reflection sheen along upper portion
        float topSheen = clamp(1.0 - (fragCoord.y / max(resolution.y, 1.0)) * 2.2, 0.0, 1.0);
        float topWash = topSheen * (darkMode > 0.5 ? 0.055 : 0.14);

        float alpha = clamp(specularIntensity + topWash, 0.0, 0.85);
        float3 col = clamp(float3(red + topWash, green + topWash, blue + topWash), 0.0, 1.0);
        return half4(col * alpha, alpha);
    }
"""

@Composable
fun Modifier.triackLiquidGlass(
    shape: Shape,
    variant: LiquidGlassVariant = LiquidGlassVariant.CHROME_CAPSULE,
    hazeState: HazeState? = LocalTriackHazeState.current,
    accentTint: Color? = null,
    elevation: Dp? = null,
): Modifier {
    val palette = TriackThemeTokens.palette
    val customization = TriackThemeTokens.customization
    val intensity = customization.glassIntensity
    val isDark = palette.isDark

    val blurRadius = when (intensity) {
        GlassIntensity.LIQUID_CRYSTAL -> when (variant) {
            LiquidGlassVariant.CHROME_CAPSULE -> 22.dp
            LiquidGlassVariant.ACTION_PILL -> 16.dp
            LiquidGlassVariant.SHEET_SURFACE -> 28.dp
            LiquidGlassVariant.DETAIL_CARD -> 20.dp
        }
        GlassIntensity.FROSTED -> when (variant) {
            LiquidGlassVariant.CHROME_CAPSULE -> 16.dp
            LiquidGlassVariant.ACTION_PILL -> 12.dp
            LiquidGlassVariant.SHEET_SURFACE -> 22.dp
            LiquidGlassVariant.DETAIL_CARD -> 14.dp
        }
        GlassIntensity.SOLID -> 0.dp
    }

    val surfaceBaseColor = accentTint ?: when (variant) {
        LiquidGlassVariant.CHROME_CAPSULE -> palette.floatingPillBackdrop
        LiquidGlassVariant.ACTION_PILL -> palette.liquidGlassBackdrop
        LiquidGlassVariant.SHEET_SURFACE -> if (isDark) {
            Color(0xD8141418)
        } else {
            Color(0xECFFFFFF)
        }
        LiquidGlassVariant.DETAIL_CARD -> palette.frostedCard
    }

    val noise = when (intensity) {
        GlassIntensity.LIQUID_CRYSTAL -> 0.032f
        GlassIntensity.FROSTED -> 0.018f
        GlassIntensity.SOLID -> 0f
    }

    val resolvedShadow = elevation ?: when (variant) {
        LiquidGlassVariant.CHROME_CAPSULE -> 14.dp
        LiquidGlassVariant.ACTION_PILL -> 8.dp
        LiquidGlassVariant.SHEET_SURFACE -> 18.dp
        LiquidGlassVariant.DETAIL_CARD -> 6.dp
    }

    val localHazeState = LocalTriackHazeState.current
    val supportsSiblingHaze =
        variant == LiquidGlassVariant.CHROME_CAPSULE ||
            variant == LiquidGlassVariant.SHEET_SURFACE ||
            (hazeState != null && hazeState !== localHazeState)
    val hazeStyle = remember(surfaceBaseColor, blurRadius, noise, palette.liquidGlassTint, isDark) {
        val tints = buildList {
            add(HazeTint(surfaceBaseColor))
            if (accentTint == null) {
                add(HazeTint(palette.liquidGlassTint))
            }
        }
        HazeStyle(
            backgroundColor = surfaceBaseColor.copy(alpha = if (isDark) 0.94f else 0.96f),
            tints = tints,
            blurRadius = blurRadius,
            noiseFactor = noise,
            fallbackTint = HazeTint(surfaceBaseColor.copy(alpha = if (isDark) 0.88f else 0.92f)),
        )
    }

    val withShadow = if (resolvedShadow > 0.dp) {
        this.shadow(
            elevation = resolvedShadow,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f),
            spotColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.18f),
        )
    } else {
        this
    }

    val withBackdrop = if (
        hazeState != null &&
        accentTint == null &&
        intensity != GlassIntensity.SOLID &&
        supportsSiblingHaze
    ) {
        withShadow
            .clip(shape)
            .hazeEffect(state = hazeState, style = hazeStyle) {
                blurEnabled = true
                noiseFactor = noise
                inputScale = HazeInputScale.Default
            }
    } else {
        val solidColor = if (accentTint != null) {
            accentTint
        } else {
            surfaceBaseColor.copy(
                alpha = when (intensity) {
                    GlassIntensity.SOLID -> if (isDark) 0.95f else 0.97f
                    GlassIntensity.FROSTED -> surfaceBaseColor.alpha.coerceAtLeast(0.84f)
                    GlassIntensity.LIQUID_CRYSTAL -> surfaceBaseColor.alpha.coerceAtLeast(0.76f)
                },
            )
        }
        withShadow
            .clip(shape)
            .background(solidColor)
    }

    val rimTopColor = palette.liquidRimTop
    val rimBottomColor = palette.liquidRimBottom
    val specularStrength = when (intensity) {
        GlassIntensity.LIQUID_CRYSTAL -> if (isDark) 0.42f else 0.68f
        GlassIntensity.FROSTED -> if (isDark) 0.26f else 0.46f
        GlassIntensity.SOLID -> 0.12f
    }
    val chromaStrength = if (intensity == GlassIntensity.LIQUID_CRYSTAL) 0.32f else 0.0f

    return withBackdrop.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokePx = 1.dp.toPx()
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                rimTopColor,
                Color.White.copy(alpha = if (isDark) 0.06f else 0.22f),
                rimBottomColor,
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )

        val estimatedCornerPx = when (shape) {
            CircleShape -> size.minDimension * 0.5f
            is CornerBasedShape -> shape.topStart.toPx(size, this)
            else -> 18.dp.toPx()
        }.coerceIn(2f, size.minDimension * 0.5f)

        val agslBrush: ShaderBrush? = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            intensity == GlassIntensity.LIQUID_CRYSTAL &&
            size.minDimension > 4f
        ) {
            runCatching {
                val shader = RuntimeShader(LIQUID_OPTICAL_RIM_AGSL)
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("cornerRadius", estimatedCornerPx)
                shader.setFloatUniform("bezelWidth", (estimatedCornerPx * 0.72f).coerceIn(6f, 28.dp.toPx()))
                shader.setFloatUniform("specularAlpha", specularStrength)
                shader.setFloatUniform("chromaticStrength", chromaStrength)
                shader.setFloatUniform("darkMode", if (isDark) 1f else 0f)
                ShaderBrush(shader)
            }.getOrNull()
        } else {
            null
        }

        val glazeBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.065f else 0.26f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = size.height * 0.52f,
        )

        onDrawWithContent {
            drawContent()
            val canDrawAgsl = agslBrush != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated
            if (canDrawAgsl) {
                drawOutline(outline = outline, brush = agslBrush!!)
            } else if (intensity != GlassIntensity.SOLID) {
                drawOutline(outline = outline, brush = glazeBrush)
            }
            drawOutline(
                outline = outline,
                brush = rimBrush,
                style = Stroke(width = strokePx),
            )
        }
    }
}

@Composable
fun LiquidGlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    emphasized: Boolean = false,
    soundEffect: TriackSoundEffect = TriackSoundEffect.CLICK,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val interaction = remember { MutableInteractionSource() }
    val bgTint = if (emphasized) palette.accent else null
    val contentColor = if (emphasized) palette.onAccent else palette.textPrimary

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = CircleShape, ringColor = palette.accent)
            .triackLiquidGlass(
                shape = CircleShape,
                variant = LiquidGlassVariant.ACTION_PILL,
                accentTint = bgTint,
                elevation = if (emphasized) 10.dp else 6.dp,
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
            ) {
                haptics.tick()
                sound.play(soundEffect)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = TriackTypography.ChipLabel,
                color = contentColor,
            )
        }
    }
}

@Composable
fun LiquidGlassIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 44.dp,
    tint: Color? = null,
    accentTint: Color? = null,
    soundEffect: TriackSoundEffect = TriackSoundEffect.CLICK,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val interaction = remember { MutableInteractionSource() }
    val resolvedTint = tint ?: palette.textPrimary

    Box(
        modifier = modifier
            .size(sizeDp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = CircleShape, ringColor = palette.accent)
            .triackLiquidGlass(
                shape = CircleShape,
                variant = LiquidGlassVariant.ACTION_PILL,
                accentTint = accentTint,
                elevation = 8.dp,
            )
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
            ) {
                haptics.tick()
                sound.play(soundEffect)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(19.dp),
        )
    }
}
