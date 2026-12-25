package com.triack.app.presentation.detail.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.components.LiquidGlassVariant
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.components.triackLiquidGlass
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SwipeToMarkPill(
    nextUnitLabel: String,
    accentColor: Color,
    isCompleted: Boolean,
    onSwipeConfirmed: () -> Unit,
    onOpenPrecisionStepper: () -> Unit,
    onRewatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val pillShape = CircleShape
    val thumbSizeDp = 44.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val horizontalPaddingPx = with(density) { 5.dp.toPx() }
    val pillRadiusPx = with(density) { 27.dp.toPx() }
    val flickVelocityThresholdPx = with(density) { 900.dp.toPx() }

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val maxDragPx = (trackWidthPx - thumbSizePx - horizontalPaddingPx * 2f).coerceAtLeast(1f)
    val thresholdFraction = 0.68f

    val offsetX = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }

    fun triggerConfirmWithFeedback() {
        haptics.confirm()
        sound.play(TriackSoundEffect.COMPLETE)
        onSwipeConfirmed()
        if (!reducedMotion) {
            scope.launch {
                offsetX.animateTo(maxDragPx, TriackMotion.snapSpring())
                offsetX.animateTo(0f, TriackMotion.tactileSpring())
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isCompleted) {
            val rewatchInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .triackPressScale(rewatchInteraction)
                    .triackFocusRing(shape = pillShape, ringColor = accentColor)
                    .triackLiquidGlass(
                        shape = pillShape,
                        variant = LiquidGlassVariant.ACTION_PILL,
                        accentTint = TriackColors.ActionIvory,
                        elevation = 8.dp,
                    )
                    .clickable(
                        interactionSource = rewatchInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Start rewatch or reread",
                    ) {
                        haptics.confirm()
                        sound.play(TriackSoundEffect.CLICK)
                        onRewatch()
                    }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = null,
                        tint = TriackColors.VoidCanvas,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Completed · Watch or read again",
                        style = TriackTypography.CardTitleCompact.copy(fontWeight = FontWeight.SemiBold),
                        color = TriackColors.VoidCanvas,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            val trackFocusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .onSizeChanged { trackWidthPx = it.width.toFloat() }
                    .triackFocusRing(shape = pillShape, ringColor = accentColor)
                    .triackLiquidGlass(
                        shape = pillShape,
                        variant = LiquidGlassVariant.CHROME_CAPSULE,
                        accentTint = Color(0xBD121217),
                        elevation = 6.dp,
                    )
                    .focusable(interactionSource = trackFocusInteraction)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.Enter ||
                                keyEvent.key == Key.NumPadEnter ||
                                keyEvent.key == Key.Spacebar)
                        ) {
                            triggerConfirmWithFeedback()
                            true
                        } else {
                            false
                        }
                    }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Mark $nextUnitLabel",
                        enabled = reducedMotion,
                    ) {
                        triggerConfirmWithFeedback()
                    }
                    .pointerInput(maxDragPx, reducedMotion) {
                        if (reducedMotion) return@pointerInput
                        val velocityTracker = VelocityTracker()
                        var cumulativeDragX = 0f
                        var latestDraggedX = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                crossedThreshold = false
                                cumulativeDragX = offsetX.value
                                latestDraggedX = offsetX.value
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val candidate = cumulativeDragX + dragAmount
                                cumulativeDragX = candidate.coerceIn(0f, maxDragPx * 1.15f)
                                val resisted = when {
                                    candidate <= 0f -> 0f
                                    candidate <= maxDragPx -> candidate
                                    else -> maxDragPx + (candidate - maxDragPx) * 0.25f
                                }
                                val clamped = resisted.coerceIn(0f, maxDragPx)
                                latestDraggedX = clamped
                                velocityTracker.addPosition(
                                    change.uptimeMillis,
                                    Offset(cumulativeDragX, 0f),
                                )
                                scope.launch {
                                    offsetX.snapTo(clamped)
                                }
                                val nowCrossed = (clamped / maxDragPx) >= thresholdFraction
                                if (nowCrossed != crossedThreshold) {
                                    crossedThreshold = nowCrossed
                                    haptics.segmentTick()
                                    sound.play(TriackSoundEffect.STEP)
                                }
                            },
                            onDragCancel = {
                                crossedThreshold = false
                                scope.launch {
                                    offsetX.animateTo(0f, TriackMotion.tactileSpring())
                                }
                            },
                            onDragEnd = {
                                val progress = latestDraggedX / maxDragPx
                                val velocityX = velocityTracker.calculateVelocity().x
                                val isConfirmed = progress >= thresholdFraction ||
                                    (progress >= 0.25f && velocityX >= flickVelocityThresholdPx)
                                crossedThreshold = false
                                if (isConfirmed) {
                                    triggerConfirmWithFeedback()
                                } else {
                                    scope.launch {
                                        offsetX.animateTo(0f, TriackMotion.tactileSpring())
                                    }
                                }
                            },
                        )
                    }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = "Mark $nextUnitLabel"
                        onClick(label = "Mark $nextUnitLabel") {
                            triggerConfirmWithFeedback()
                            true
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val cornerRadius = CornerRadius(pillRadiusPx, pillRadiusPx)
                            val activeBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.16f),
                                    accentColor.copy(alpha = 0.36f),
                                ),
                            )
                            onDrawBehind {
                                val currentOffset = offsetX.value
                                if (currentOffset > 0.5f) {
                                    val fillWidth = (currentOffset + thumbSizePx + horizontalPaddingPx)
                                        .coerceIn(0f, size.width)
                                    clipRect(right = fillWidth) {
                                        drawRoundRect(
                                            brush = activeBrush,
                                            size = Size(size.width, size.height),
                                            cornerRadius = cornerRadius,
                                        )
                                    }
                                }
                            }
                        },
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 54.dp, end = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (crossedThreshold) {
                            "Release to Mark $nextUnitLabel"
                        } else {
                            "Swipe to Mark $nextUnitLabel"
                        },
                        style = TriackTypography.CardTitleCompact.tabular.copy(fontWeight = FontWeight.Medium),
                        color = if (crossedThreshold) {
                            TriackColors.ObsidianPearl
                        } else {
                            TriackColors.MutedTitanium
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                        .size(thumbSizeDp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (crossedThreshold) {
                            Icons.Rounded.Check
                        } else {
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight
                        },
                        contentDescription = null,
                        tint = TriackColors.VoidCanvas,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .triackFocusRing(shape = CircleShape, ringColor = accentColor)
                .triackLiquidGlass(
                    shape = CircleShape,
                    variant = LiquidGlassVariant.ACTION_PILL,
                    accentTint = Color(0xBD18181F),
                    elevation = 4.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(
                onClick = {
                    haptics.tick()
                    sound.play(TriackSoundEffect.SHEET_OPEN)
                    onOpenPrecisionStepper()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Precision stepper",
                    tint = TriackColors.ObsidianPearl,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
