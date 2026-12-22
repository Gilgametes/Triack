package com.triack.app.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.TriackColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val ShimmerHighlightColors = listOf(
    TriackColors.ElevatedSurface,
    TriackColors.InteractiveCard,
    TriackColors.RaisedControl,
    TriackColors.InteractiveCard,
    TriackColors.ElevatedSurface,
)

private val ShimmerBorderVeil = TriackColors.HairlineSubtle

fun Modifier.obsidianShimmer(
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
): Modifier =
    if (!enabled) {
        this
    } else {
        this then ObsidianShimmerElement(cornerRadius = cornerRadius)
    }

private data class ObsidianShimmerElement(
    val cornerRadius: Dp,
) : ModifierNodeElement<ObsidianShimmerNode>() {

    override fun create(): ObsidianShimmerNode = ObsidianShimmerNode(cornerRadius = cornerRadius)

    override fun update(node: ObsidianShimmerNode) {
        node.updateCornerRadius(cornerRadius)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "obsidianShimmer"
        properties["cornerRadius"] = cornerRadius
    }
}

private class ObsidianShimmerNode(
    private var cornerRadius: Dp,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {

    private val phase = Animatable(-0.6f)
    private var reducedMotion: Boolean = false
    private var animationJob: Job? = null

    fun updateCornerRadius(newRadius: Dp) {
        if (cornerRadius != newRadius) {
            cornerRadius = newRadius
            invalidateDraw()
        }
    }

    override fun onAttach() {
        updateReducedMotionState()
    }

    override fun onDetach() {
        animationJob?.cancel()
        animationJob = null
    }

    override fun onObservedReadsChanged() {
        updateReducedMotionState()
    }

    private fun updateReducedMotionState() {
        var prefersReduced = false
        observeReads {
            prefersReduced = currentValueOf(LocalReducedMotion)
        }
        if (reducedMotion != prefersReduced || animationJob == null) {
            reducedMotion = prefersReduced
            syncAnimationLoop()
        }
        invalidateDraw()
    }

    private fun syncAnimationLoop() {
        animationJob?.cancel()
        animationJob = null
        if (reducedMotion) return
        animationJob = coroutineScope.launch {
            while (isActive) {
                phase.snapTo(-0.6f)
                phase.animateTo(
                    targetValue = 1.6f,
                    animationSpec = tween(
                        durationMillis = 1450,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val radiusPx = cornerRadius.toPx()
        val corner = CornerRadius(radiusPx, radiusPx)
        if (reducedMotion) {
            drawRoundRect(
                color = TriackColors.ElevatedSurface,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = ShimmerBorderVeil,
                cornerRadius = corner,
            )
        } else {
            val p = phase.value
            val halfBand = size.width * 0.45f
            val center = size.width * p
            val brush = Brush.linearGradient(
                colors = ShimmerHighlightColors,
                start = Offset(center - halfBand, 0f),
                end = Offset(center + halfBand, size.height),
            )
            drawRoundRect(
                brush = brush,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = ShimmerBorderVeil,
                cornerRadius = corner,
            )
        }
        drawContent()
    }
}

@Composable
fun ShimmerSkeletonCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
) {
    Box(
        modifier = modifier.obsidianShimmer(
            enabled = true,
            cornerRadius = cornerRadius,
        ),
    )
}
