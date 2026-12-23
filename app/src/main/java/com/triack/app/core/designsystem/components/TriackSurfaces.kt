package com.triack.app.core.designsystem.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.triackPressScale

fun Modifier.hairlineBorder(
    shape: Shape = TriackShapes.CardShape,
    borderWidth: Dp = 1.dp,
    color: Color = Color.White.copy(alpha = 0.08f),
): Modifier = this.drawWithCache {
    val strokeWidthPx = borderWidth.toPx()
    val stroke = Stroke(width = strokeWidthPx)
    val outline = shape.createOutline(size, layoutDirection, this)
    onDrawWithContent {
        drawContent()
        drawOutline(
            outline = outline,
            color = color,
            style = stroke,
        )
    }
}

@Composable
fun Modifier.themedHairlineBorder(
    shape: Shape = TriackShapes.CardShape,
    borderWidth: Dp = 1.dp,
    color: Color = TriackThemeTokens.palette.border,
): Modifier = hairlineBorder(
    shape = shape,
    borderWidth = borderWidth,
    color = color,
)

fun Modifier.glassSurface(
    cornerRadius: Dp = TriackShapes.CardCorner,
    containerColor: Color = Color(0xEB141414),
    borderColor: Color = Color.White.copy(alpha = 0.12f),
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(containerColor)
        .hairlineBorder(shape = shape, borderWidth = 1.dp, color = borderColor)
}

@Composable
fun TonalPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = TriackShapes.CardCorner,
    containerColor: Color = TriackThemeTokens.palette.card,
    borderColor: Color? = TriackThemeTokens.palette.border,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = if (onClick != null) remember { MutableInteractionSource() } else null
    val interactiveMod = if (onClick != null && interactionSource != null) {
        Modifier
            .triackPressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .let { mod ->
                if (borderColor != null) {
                    mod.hairlineBorder(shape = shape, borderWidth = 1.dp, color = borderColor)
                } else {
                    mod
                }
            }
            .then(interactiveMod),
        content = content,
    )
}

@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = TriackShapes.HeroCorner,
    containerColor: Color = TriackThemeTokens.palette.frostedCard,
    borderColor: Color = TriackThemeTokens.palette.frostedBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    TonalPanel(
        modifier = modifier,
        cornerRadius = cornerRadius,
        containerColor = containerColor,
        borderColor = borderColor,
        onClick = onClick,
        content = content,
    )
}

@Composable
fun TriackHairlineDivider(
    modifier: Modifier = Modifier,
    color: Color = TriackThemeTokens.palette.borderSubtle,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = TriackShapes.CardCorner,
    containerColor: Color = TriackThemeTokens.palette.frostedCard,
    accentBorder: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val border = accentBorder?.copy(alpha = 0.35f) ?: TriackThemeTokens.palette.frostedBorder
    Box(
        modifier = modifier.glassSurface(
            cornerRadius = cornerRadius,
            containerColor = containerColor,
            borderColor = border,
        ),
        content = content,
    )
}

@Composable
fun BottomNavFadeOverlay(
    modifier: Modifier = Modifier,
    height: Dp = 136.dp,
) {
    val canvas = TriackThemeTokens.palette.canvas
    val brush = remember(canvas) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.35f to canvas.copy(alpha = 0.72f),
            0.66f to canvas.copy(alpha = 0.96f),
            1f to canvas,
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(brush),
    )
}

@Composable
fun FloatingGlassNavigationPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = TriackThemeTokens.palette
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(palette.floatingPillBackdrop)
            .hairlineBorder(
                shape = CircleShape,
                borderWidth = 1.dp,
                color = palette.border,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
