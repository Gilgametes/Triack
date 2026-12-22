package com.triack.app.presentation.dashboard.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.domain.model.GenreSliceUi
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.collections.immutable.ImmutableList

@Immutable
private data class DonutSegmentGeometry(
    val index: Int,
    val color: Color,
    val mutedColor: Color,
    val startAngleDeg: Float,
    val sweepAngleDeg: Float,
    val hitStartClockwiseDeg: Float,
    val hitEndClockwiseDeg: Float,
)

@Composable
fun GenreDonutChartCard(
    slices: ImmutableList<GenreSliceUi>,
    selectedIndex: Int?,
    activeSlice: GenreSliceUi?,
    onSelectSlice: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val sweepReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(slices, reducedMotion) {
        if (reducedMotion) {
            sweepReveal.snapTo(1f)
        } else {
            sweepReveal.snapTo(0f)
            sweepReveal.animateTo(1f, TriackMotion.smoothSettleSpring())
        }
    }

    val activeRingDp by animateDpAsState(
        targetValue = if (selectedIndex != null) 18.dp else 14.dp,
        animationSpec = if (reducedMotion) TriackMotion.snapSpring() else TriackMotion.tactileSpring(),
        label = "activeArcStroke",
    )

    val segments = remember(slices) {
        if (slices.isEmpty()) {
            emptyList()
        } else {
            val gapDeg = if (slices.size > 1) 4f else 0f
            val totalAvailableDeg = 360f - gapDeg * slices.size
            var canvasStart = -90f
            var clockwiseCursor = 0f
            slices.map { slice ->
                val targetSweep = (slice.fraction * totalAvailableDeg).coerceAtLeast(3f)
                val spanWithGap = targetSweep + gapDeg
                val sliceColor = Color(slice.colorArgb)
                val seg = DonutSegmentGeometry(
                    index = slice.index,
                    color = sliceColor,
                    mutedColor = sliceColor.copy(alpha = 0.28f),
                    startAngleDeg = canvasStart,
                    sweepAngleDeg = targetSweep,
                    hitStartClockwiseDeg = clockwiseCursor,
                    hitEndClockwiseDeg = clockwiseCursor + targetSweep,
                )
                canvasStart += spanWithGap
                clockwiseCursor += spanWithGap
                seg
            }
        }
    }

    val baseStrokePx = with(density) { 14.dp.toPx() }
    val activeStrokePx = with(density) { activeRingDp.toPx() }
    val baseStroke = remember(baseStrokePx) { Stroke(width = baseStrokePx, cap = StrokeCap.Round) }
    val activeStroke = remember(activeStrokePx) { Stroke(width = activeStrokePx, cap = StrokeCap.Round) }

    TonalPanel(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = TriackColors.ElevatedSurface,
        borderColor = TriackColors.Hairline,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Genre Distribution",
                    style = TriackTypography.SectionTitle,
                )
                if (slices.isNotEmpty()) {
                    Text(
                        text = "${slices.size} genres",
                        style = TriackTypography.NumericMeta.tabular,
                        color = TriackColors.SubtleGraphite,
                    )
                }
            }

            if (segments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Genres appear after you start tracking.",
                        style = TriackTypography.Body,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(204.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(190.dp)
                            .semantics {
                                contentDescription = activeSlice?.let {
                                    "Genre chart: ${it.genre} ${(it.fraction * 100f).toInt()} percent, ${it.mediaCount} titles"
                                } ?: "Genre distribution chart"
                            }
                            .pointerInput(segments) {
                                detectTapGestures { tapOffset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = tapOffset.x - cx
                                    val dy = tapOffset.y - cy
                                    val dist = hypot(dx, dy)
                                    val outerR = minOf(cx, cy)
                                    val innerR = outerR * 0.48f
                                    if (dist in innerR..outerR) {
                                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                        if (angle < 0f) angle += 360f
                                        val hit = segments.firstOrNull { seg ->
                                            angle in seg.hitStartClockwiseDeg..seg.hitEndClockwiseDeg
                                        }
                                        if (hit != null) {
                                            haptics.tick()
                                            onSelectSlice(hit.index)
                                        }
                                    }
                                }
                            },
                    ) {
                        val reveal = sweepReveal.value
                        segments.forEach { seg ->
                            val isSelected = selectedIndex == seg.index
                            val strokePx = if (isSelected) activeStrokePx else baseStrokePx
                            val inset = strokePx * 0.7f
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            val topLeft = Offset(inset, inset)
                            val animatedSweep = seg.sweepAngleDeg * reveal

                            drawArc(
                                color = if (selectedIndex == null || isSelected) seg.color else seg.mutedColor,
                                startAngle = seg.startAngleDeg,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = if (isSelected) activeStroke else baseStroke,
                            )
                        }
                    }

                    activeSlice?.let { focused ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${(focused.fraction * 100f).toInt()}%",
                                style = TriackTypography.BentoMetricCompact,
                                color = TriackColors.ObsidianPearl,
                            )
                            Text(
                                text = focused.genre,
                                style = TriackTypography.CardTitleCompact,
                                color = Color(focused.colorArgb),
                            )
                            Text(
                                text = "${focused.mediaCount} titles",
                                style = TriackTypography.NumericMeta,
                                color = TriackColors.MutedTitanium,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    slices.forEachIndexed { idx, slice ->
                        val isSelected = selectedIndex == slice.index
                        val color = Color(slice.colorArgb)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(TriackShapes.ControlShape)
                                .background(
                                    if (isSelected) TriackColors.InteractiveCard else Color.Transparent,
                                )
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Inspect genre ${slice.genre}",
                                ) {
                                    haptics.tick()
                                    onSelectSlice(slice.index)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                                Text(
                                    text = slice.genre,
                                    style = if (isSelected) TriackTypography.CardTitleCompact else TriackTypography.BodyCompact,
                                    color = if (isSelected) TriackColors.ObsidianPearl else TriackColors.MutedTitanium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "${slice.mediaCount} titles",
                                    style = TriackTypography.NumericMeta.tabular,
                                    color = TriackColors.SubtleGraphite,
                                )
                                Text(
                                    text = "${(slice.fraction * 100f).toInt()}%",
                                    style = TriackTypography.ChipLabel.tabular,
                                    color = if (isSelected) TriackColors.ObsidianPearl else TriackColors.MutedTitanium,
                                )
                            }
                        }

                        if (idx < slices.lastIndex) {
                            TriackHairlineDivider(
                                modifier = Modifier.padding(start = 28.dp),
                                color = TriackColors.HairlineSubtle,
                            )
                        }
                    }
                }
            }
        }
    }
}
