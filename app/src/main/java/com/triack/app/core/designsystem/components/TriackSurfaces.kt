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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.triackPressScale

fun Modifier.hairlineBorder(
    shape: Shape = TriackShapes.CardShape,
    borderWidth: Dp = 0.75.dp,
    color: Color = TriackColors.Hairline,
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

fun Modifier.glassSurface(
    cornerRadius: Dp = TriackShapes.CardCorner,
    containerColor: Color = TriackColors.FloatingPillBackdrop,
    accentBorder: Color? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = accentBorder?.copy(alpha = 0.40f) ?: TriackColors.Hairline
    return this
        .clip(shape)
        .background(containerColor)
        .hairlineBorder(shape = shape, borderWidth = 0.75.dp, color = borderColor)
}

@Composable
fun TonalPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = TriackShapes.CardCorner,
    containerColor: Color = TriackColors.ElevatedSurface,
    borderColor: Color? = TriackColors.Hairline,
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
                    mod.hairlineBorder(shape = shape, borderWidth = 0.75.dp, color = borderColor)
                } else {
                    mod
                }
            }
            .then(interactiveMod),
        content = content,
    )
}

@Composable
fun TriackHairlineDivider(
    modifier: Modifier = Modifier,
    color: Color = TriackColors.HairlineSubtle,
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
    containerColor: Color = TriackColors.GlassBackdrop,
    accentBorder: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.glassSurface(
            cornerRadius = cornerRadius,
            containerColor = containerColor,
            accentBorder = accentBorder,
        ),
        content = content,
    )
}

@Composable
fun FloatingGlassNavigationPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(TriackColors.FloatingPillBackdrop)
            .hairlineBorder(
                shape = CircleShape,
                borderWidth = 0.75.dp,
                color = Color.White.copy(alpha = 0.09f),
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
