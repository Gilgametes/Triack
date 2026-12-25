package com.triack.app.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHazeState
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import kotlinx.coroutines.delay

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
    shape: Shape = TriackThemeTokens.shapes.cardShape,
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
    cornerRadius: Dp? = null,
    containerColor: Color = TriackThemeTokens.palette.card,
    borderColor: Color? = TriackThemeTokens.palette.border,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedRadius = cornerRadius ?: TriackThemeTokens.shapes.cardCorner
    val shape = RoundedCornerShape(resolvedRadius)
    val sound = LocalTriackSound.current
    val interactionSource = if (onClick != null) remember { MutableInteractionSource() } else null
    val interactiveMod = if (onClick != null && interactionSource != null) {
        Modifier
            .triackPressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    sound.play(TriackSoundEffect.CLICK)
                    onClick()
                },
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
    cornerRadius: Dp? = null,
    containerColor: Color = TriackThemeTokens.palette.frostedCard,
    borderColor: Color = TriackThemeTokens.palette.frostedBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedRadius = cornerRadius ?: TriackThemeTokens.shapes.heroCorner
    val shape = RoundedCornerShape(resolvedRadius)
    val sound = LocalTriackSound.current
    val interaction = if (onClick != null) remember { MutableInteractionSource() } else null
    val clickableMod = if (onClick != null && interaction != null) {
        Modifier
            .triackPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    sound.play(TriackSoundEffect.CLICK)
                    onClick()
                },
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .triackLiquidGlass(
                shape = shape,
                variant = LiquidGlassVariant.DETAIL_CARD,
                accentTint = containerColor,
            )
            .then(clickableMod),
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
    cornerRadius: Dp? = null,
    containerColor: Color = TriackThemeTokens.palette.frostedCard,
    accentBorder: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedRadius = cornerRadius ?: TriackThemeTokens.shapes.cardCorner
    val shape = RoundedCornerShape(resolvedRadius)
    Box(
        modifier = modifier
            .triackLiquidGlass(
                shape = shape,
                variant = LiquidGlassVariant.SHEET_SURFACE,
                accentTint = containerColor,
            )
            .let { mod ->
                if (accentBorder != null) {
                    mod.hairlineBorder(shape = shape, borderWidth = 1.dp, color = accentBorder.copy(alpha = 0.4f))
                } else {
                    mod
                }
            },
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
            0.35f to canvas.copy(alpha = 0.64f),
            0.70f to canvas.copy(alpha = 0.90f),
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
    Box(
        modifier = modifier.triackLiquidGlass(
            shape = CircleShape,
            variant = LiquidGlassVariant.CHROME_CAPSULE,
            hazeState = LocalTriackHazeState.current,
            elevation = 16.dp,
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

@Composable
fun SlidingSegmentedPillBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = TriackThemeTokens.palette.liquidGlassBackdrop,
    indicatorColor: Color = TriackThemeTokens.palette.activePillBg,
    selectedTextColor: Color = TriackThemeTokens.palette.activePillContent,
    unselectedTextColor: Color = TriackThemeTokens.palette.textSecondary,
    borderColor: Color = TriackThemeTokens.palette.border,
) {
    if (labels.isEmpty()) return
    val palette = TriackThemeTokens.palette
    val sound = LocalTriackSound.current
    val reducedMotion = LocalReducedMotion.current
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .triackLiquidGlass(
                shape = TriackShapes.PillShape,
                variant = LiquidGlassVariant.ACTION_PILL,
                accentTint = containerColor,
                elevation = 2.dp,
            )
            .triackDirectionalKeys(
                onPrevious = {
                    val prev = (safeIndex - 1 + labels.size) % labels.size
                    sound.play(TriackSoundEffect.TAB_TICK)
                    onSelectIndex(prev)
                },
                onNext = {
                    val next = (safeIndex + 1) % labels.size
                    sound.play(TriackSoundEffect.TAB_TICK)
                    onSelectIndex(next)
                },
            )
            .padding(3.dp),
    ) {
        val slotWidth = maxWidth / labels.size
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * safeIndex,
            animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
            label = "segmentedPillOffset",
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .height(36.dp)
                .clip(TriackShapes.PillShape)
                .background(indicatorColor),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { idx, label ->
                val isSelected = idx == safeIndex
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(TriackShapes.PillShape)
                        .triackFocusRing(shape = TriackShapes.PillShape, ringColor = palette.accent)
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = {
                                sound.play(TriackSoundEffect.TAB_TICK)
                                onSelectIndex(idx)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = TriackTypography.NumericMeta,
                        color = if (isSelected) selectedTextColor else unselectedTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun EditorialRevealItem(
    index: Int,
    key: Any? = Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        Box(modifier = modifier) { content() }
        return
    }
    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        val delayMs = TriackMotion.staggerDelayMs(index, false)
        if (delayMs > 0) delay(delayMs.toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = TriackMotion.smoothSettleSpring(),
        label = "revealAlpha",
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = TriackMotion.smoothSettleSpring(),
        label = "revealOffsetY",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY.toPx()
        },
    ) {
        content()
    }
}
