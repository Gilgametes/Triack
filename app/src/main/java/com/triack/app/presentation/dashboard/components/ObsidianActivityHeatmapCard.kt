package com.triack.app.presentation.dashboard.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.triack.app.domain.model.HeatmapDayCell
import com.triack.app.domain.model.HeatmapIntensity
import com.triack.app.domain.model.MediaNormalizer
import kotlinx.collections.immutable.ImmutableList

@Immutable
private data class PreparedHeatmapGrid(
    val columnCount: Int,
    val rowCount: Int,
    val activeDayCount: Int,
    val lookupByCoord: Map<Long, HeatmapDayCell>,
    val orderedCells: List<HeatmapDayCell>,
)

@Composable
fun ObsidianActivityHeatmapCard(
    cells: ImmutableList<HeatmapDayCell>,
    selectedCell: HeatmapDayCell?,
    onSelectCell: (HeatmapDayCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current

    val prepared = remember(cells) {
        if (cells.isEmpty()) {
            PreparedHeatmapGrid(
                columnCount = 13,
                rowCount = 7,
                activeDayCount = 0,
                lookupByCoord = emptyMap(),
                orderedCells = emptyList(),
            )
        } else {
            val map = HashMap<Long, HeatmapDayCell>(cells.size * 2)
            var maxCol = 0
            var activeCount = 0
            cells.forEach { cell ->
                if (cell.weekColumn > maxCol) maxCol = cell.weekColumn
                if (cell.totalUnits > 0) activeCount++
                map[(cell.weekColumn.toLong() shl 16) or (cell.dayOfWeekRow.toLong() and 0xFFFFL)] = cell
            }
            PreparedHeatmapGrid(
                columnCount = (maxCol + 1).coerceAtLeast(1),
                rowCount = 7,
                activeDayCount = activeCount,
                lookupByCoord = map,
                orderedCells = cells,
            )
        }
    }

    val cellSizeDp = 17.dp
    val spacingDp = 6.dp
    val cellPx = with(density) { cellSizeDp.toPx() }
    val spacingPx = with(density) { spacingDp.toPx() }
    val stridePx = cellPx + spacingPx
    val canvasWidthDp = cellSizeDp * prepared.columnCount + spacingDp * (prepared.columnCount - 1)
    val canvasHeightDp = cellSizeDp * prepared.rowCount + spacingDp * (prepared.rowCount - 1)

    val levelColors = remember(palette) {
        mapOf(
            HeatmapIntensity.NONE to palette.elevated,
            HeatmapIntensity.LOW to palette.accent.copy(alpha = 0.25f),
            HeatmapIntensity.MEDIUM to palette.accent.copy(alpha = 0.50f),
            HeatmapIntensity.HIGH to palette.accent.copy(alpha = 0.78f),
            HeatmapIntensity.PEAK to palette.accent,
        )
    }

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
                        text = "Obsidian Heatmap",
                        style = TriackTypography.CardTitle,
                        color = palette.textPrimary,
                    )
                    AnimatedContent(
                        targetState = selectedCell,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(TriackMotion.snapSpring()) togetherWith fadeOut(TriackMotion.snapSpring())
                            }
                        },
                        label = "heatmapCellReadout",
                    ) { cell ->
                        Text(
                            text = cell?.let { c ->
                                "${c.dateString} · ${c.totalUnits} logged · ${c.totalMinutes}m"
                            } ?: "90-day cadence matrix",
                            style = TriackTypography.NumericMeta,
                            color = if (cell != null) palette.accent else palette.textSecondary,
                        )
                    }
                }

                Text(
                    text = formatTabularText(
                        "${MediaNormalizer.formatUnitCount(prepared.activeDayCount, "active day", "active days")}",
                    ),
                    style = TriackTypography.NumericMeta.tabular,
                    color = palette.textSecondary,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(
                    modifier = Modifier
                        .width(canvasWidthDp)
                        .height(canvasHeightDp)
                        .semantics {
                            contentDescription = "90 day activity matrix. ${prepared.activeDayCount} active days."
                        }
                        .pointerInput(prepared, stridePx) {
                            detectTapGestures { offset ->
                                val col = (offset.x / stridePx).toInt().coerceIn(0, prepared.columnCount - 1)
                                val row = (offset.y / stridePx).toInt().coerceIn(0, prepared.rowCount - 1)
                                val coord = (col.toLong() shl 16) or (row.toLong() and 0xFFFFL)
                                prepared.lookupByCoord[coord]?.let { hit ->
                                    haptics.tick()
                                    onSelectCell(hit)
                                }
                            }
                        },
                ) {
                    val radius = cellPx / 2f
                    val borderStroke = Stroke(width = 1.dp.toPx())
                    val ringStroke = Stroke(width = 1.5.dp.toPx())
                    val borderColor = palette.border
                    val ringColor = palette.textPrimary

                    for (cell in prepared.orderedCells) {
                        val cx = cell.weekColumn * stridePx + radius
                        val cy = cell.dayOfWeekRow * stridePx + radius
                        val color = levelColors[cell.intensity] ?: palette.elevated
                        drawCircle(
                            color = color,
                            radius = radius,
                            center = Offset(cx, cy),
                        )
                        if (cell.intensity == HeatmapIntensity.NONE) {
                            drawCircle(
                                color = borderColor,
                                radius = radius,
                                center = Offset(cx, cy),
                                style = borderStroke,
                            )
                        }
                        if (selectedCell?.dateString == cell.dateString) {
                            drawCircle(
                                color = ringColor,
                                radius = radius + 1.5.dp.toPx(),
                                center = Offset(cx, cy),
                                style = ringStroke,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Less",
                    style = TriackTypography.NumericMeta,
                    color = palette.textTertiary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        HeatmapIntensity.NONE,
                        HeatmapIntensity.LOW,
                        HeatmapIntensity.MEDIUM,
                        HeatmapIntensity.HIGH,
                        HeatmapIntensity.PEAK,
                    ).forEach { intensity ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(levelColors[intensity] ?: Color.Transparent),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "More",
                    style = TriackTypography.NumericMeta,
                    color = palette.textTertiary,
                )
            }
        }
    }
}
