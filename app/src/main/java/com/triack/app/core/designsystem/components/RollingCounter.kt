package com.triack.app.core.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular

@Composable
fun RollingNumberText(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = TriackColors.ObsidianPearl,
    formatter: (Int) -> String = { it.toString() },
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                odometerTransform(targetState >= initialState)
            }
        },
        label = "rollingNumber",
    ) { target ->
        Text(
            text = formatTabularText(formatter(target)),
            style = style.tabular,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun RollingFormattedMetric(
    keyMetric: Long,
    formattedText: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = TriackColors.ObsidianPearl,
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = keyMetric to formattedText,
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                odometerTransform(targetState.first >= initialState.first)
            }
        },
        label = "rollingFormattedMetric",
    ) { (_, text) ->
        Text(
            text = formatTabularText(text),
            style = style.tabular,
            color = color,
            maxLines = 1,
        )
    }
}

private fun odometerTransform(incrementing: Boolean): ContentTransform {
    val direction = if (incrementing) 1 else -1
    val enter = slideInVertically(
        animationSpec = TriackMotion.counterSlideSpring(),
        initialOffsetY = { fullHeight -> direction * fullHeight / 2 },
    ) + fadeIn(animationSpec = TriackMotion.smoothSettleSpring())

    val exit = slideOutVertically(
        animationSpec = TriackMotion.counterSlideSpring(),
        targetOffsetY = { fullHeight -> -direction * fullHeight / 2 },
    ) + fadeOut(animationSpec = TriackMotion.snapSpring())

    return enter togetherWith exit
}
