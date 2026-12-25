package com.triack.app.presentation.dashboard.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.WeeklyActivityPoint
import kotlin.math.ceil
import kotlinx.collections.immutable.ImmutableList

@Composable
fun WeeklyActivityChartCard(
    points: ImmutableList<WeeklyActivityPoint>,
    selectedDayIndex: Int? = null,
    onSelectDay: (Int?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val weeklyTotal = remember(points) { points.sumOf { it.totalUnits } }
    val maxUnits = remember(points) { (points.maxOfOrNull { it.totalUnits } ?: 1).coerceAtLeast(1) }
    val dotRows = 6

    val highlighted = selectedDayIndex?.let { points.getOrNull(it) }

    TonalPanel(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = palette.card,
        borderColor = palette.border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Weekly Cadence",
                        style = TriackTypography.CardTitle,
                        color = palette.textPrimary,
                    )
                    AnimatedContent(
                        targetState = highlighted,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(TriackMotion.snapSpring()) togetherWith fadeOut(TriackMotion.snapSpring())
                            }
                        },
                        label = "weeklyCadenceReadout",
                    ) { day ->
                        Text(
                            text = day?.let { d ->
                                "${d.dayLabel} · ${d.totalUnits} logged · ${d.totalMinutes}m"
                            } ?: "Last 7 days activity",
                            style = TriackTypography.NumericMeta,
                            color = if (day != null) palette.accent else palette.textSecondary,
                        )
                    }
                }

                Text(
                    text = formatTabularText(
                        MediaNormalizer.formatUnitCount(weeklyTotal, "entry", "entries"),
                    ),
                    style = TriackTypography.NumericMeta.tabular,
                    color = palette.textSecondary,
                )
            }

            if (points.isEmpty() || weeklyTotal == 0) {
                Text(
                    text = "Log episodes, chapters, or pages to populate your 7-day cadence grid.",
                    style = TriackTypography.BodyCompact,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                val activeColor = palette.accent
                val idleDotColor = palette.elevated
                val strokeColor = palette.border
                val selectedRingColor = palette.textPrimary
                val dotRadiusPx = with(density) { 5.dp.toPx() }
                val ringWidthPx = with(density) { 1.5.dp.toPx() }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .triackFocusRing(shape = TriackShapes.ControlShape)
                        .focusable()
                        .triackDirectionalKeys(
                            onPrevious = {
                                val current = selectedDayIndex ?: points.lastIndex
                                val prev = (current - 1 + points.size) % points.size
                                haptics.tick()
                                onSelectDay(prev)
                            },
                            onNext = {
                                val current = selectedDayIndex ?: -1
                                val next = (current + 1) % points.size
                                haptics.tick()
                                onSelectDay(next)
                            },
                        )
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val colWidth = size.width.toFloat() / points.size.toFloat()
                                val tappedCol = (offset.x / colWidth).toInt().coerceIn(0, points.lastIndex)
                                haptics.tick()
                                onSelectDay(tappedCol)
                            }
                        },
                ) {
                    val colCount = points.size.coerceAtLeast(1)
                    val colWidth = size.width / colCount
                    val verticalStep = size.height / (dotRows + 0.4f)

                    points.forEachIndexed { colIndex, point ->
                        val ratio = point.totalUnits.toFloat() / maxUnits.toFloat()
                        val litDots = if (point.totalUnits == 0) {
                            0
                        } else {
                            ceil(ratio * dotRows).toInt().coerceIn(1, dotRows)
                        }
                        val centerX = colWidth * (colIndex + 0.5f)
                        val isColSelected = selectedDayIndex == colIndex

                        for (rowFromBottom in 0 until dotRows) {
                            val rowFromTop = (dotRows - 1) - rowFromBottom
                            val centerY = verticalStep * (rowFromTop + 0.7f)
                            val isLit = rowFromBottom < litDots
                            val color = when {
                                isLit -> activeColor.copy(
                                    alpha = (0.55f + (0.45f * (rowFromBottom + 1) / dotRows.toFloat())).coerceIn(0.5f, 1f),
                                )
                                else -> idleDotColor
                            }
                            drawCircle(
                                color = color,
                                radius = dotRadiusPx,
                                center = Offset(centerX, centerY),
                            )
                            if (!isLit) {
                                drawCircle(
                                    color = strokeColor,
                                    radius = dotRadiusPx,
                                    center = Offset(centerX, centerY),
                                    style = Stroke(width = 1f),
                                )
                            } else if (isColSelected && rowFromBottom == litDots - 1) {
                                drawCircle(
                                    color = selectedRingColor,
                                    radius = dotRadiusPx + ringWidthPx * 1.4f,
                                    center = Offset(centerX, centerY),
                                    style = Stroke(width = ringWidthPx),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    points.forEachIndexed { idx, point ->
                        Text(
                            text = point.dayLabel,
                            style = TriackTypography.NumericMeta,
                            color = if (selectedDayIndex == idx) palette.textPrimary else palette.textTertiary,
                        )
                    }
                }
            }
        }
    }
}
