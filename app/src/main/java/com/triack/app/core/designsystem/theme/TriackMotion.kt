package com.triack.app.core.designsystem.theme

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

object TriackMotion {
    fun <T> tactileSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> snapSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> smoothSettleSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> dockIndicatorSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 430f,
    )

    fun <T> sheetMorphSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 340f,
    )

    fun counterSlideSpring(): SpringSpec<IntOffset> = spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun staggerDelayMs(index: Int, reducedMotion: Boolean): Int =
        if (reducedMotion) 0 else (index.coerceIn(0, 8) * 28)

    val PosterBoundsTransform: BoundsTransform = BoundsTransform { _, _ ->
        spring(
            dampingRatio = 0.90f,
            stiffness = Spring.StiffnessMediumLow,
        )
    }
}

@Composable
fun Modifier.triackPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    if (!enabled || reducedMotion) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val animatedScale = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = TriackMotion.snapSpring(),
        label = "triackPressScale",
    )
    return this.graphicsLayer {
        val s = animatedScale.value
        scaleX = s
        scaleY = s
    }
}

@Composable
fun Modifier.triackFocusRing(
    shape: Shape = TriackShapes.PillShape,
    ringColor: Color = TriackThemeTokens.palette.accent,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    var isFocused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .drawWithContent {
            drawContent()
            if (isFocused) {
                val stroke = 2.dp.toPx()
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(
                    outline = outline,
                    color = ringColor,
                    style = Stroke(width = stroke),
                )
            }
        }
}

fun Modifier.triackDirectionalKeys(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onActivate: (() -> Unit)? = null,
): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionLeft -> {
            onPrevious()
            true
        }
        Key.DirectionRight -> {
            onNext()
            true
        }
        Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
            if (onActivate != null) {
                onActivate()
                true
            } else {
                false
            }
        }
        else -> false
    }
}

suspend fun Animatable<Float, *>.snapOrAnimateTo(
    targetValue: Float,
    reducedMotion: Boolean,
) {
    if (reducedMotion) {
        snapTo(targetValue)
    } else {
        animateTo(targetValue, TriackMotion.tactileSpring())
    }
}

