package com.triack.app.core.designsystem.theme

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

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

    fun counterSlideSpring(): SpringSpec<IntOffset> = spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMediumLow,
    )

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
