package com.triack.app.presentation.dashboard.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.domain.model.HeatmapDayCell
import com.triack.app.domain.model.HeatmapIntensity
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
    val haptics = LocalTriackHaptics.current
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

    val cellSizeDp = 19.dp
    val spacingDp = 6.dp
    val cellPx = with(density) { cellSizeDp.toPx() }
    val spacingPx = with(density) { spacingDp.toPx() }
    val stridePx = cellPx + spacingPx
    val cornerRadius = remember(density) {
        val r = with(density) { 4.dp.toPx() }
        CornerRadius(r, r)
    }
    val cellSize = remember(cellPx) { Size(cellPx, cellPx) }
    val selectionStroke = remember(density) { Stroke(width = with(density) { 1.4.dp.toPx() }) }
    val canvasWidthDp = remember(prepared.columnCount) {
        (cellSizeDp * prepared.columnCount) + (spacingDp * (prepared.columnCount - 1).coerceAtLeast(0))
    }
    val canvasHeightDp = remember {
        (cellSizeDp * 7) + (spacingDp * 6)
    }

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
                        style = TriackTypography.SectionTitle,
                    )
                    Text(
                        text = "${prepared.activeDayCount} active days in last 90 days",
                        style = TriackTypography.NumericMeta.tabular,
                        color = TriackColors.SubtleGraphite,
                    )
                }

                selectedCell?.let { cell ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = cell.dateString,
                            style = TriackTypography.NumericMeta.tabular,
                            color = TriackColors.MutedTitanium,
                        )
                        Text(
                            text = "${cell.totalUnits}u",
                            style = TriackTypography.ChipLabel.tabular,
                            color = TriackColors.ChampagneAmber,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Canvas(
                    modifier = Modifier
                        .width(canvasWidthDp)
                        .height(canvasHeightDp)
                        .semantics {
                            contentDescription = "90-day activity heatmap with ${prepared.activeDayCount} active days"
                        }
                        .pointerInput(prepared, stridePx, cellPx) {
                            detectTapGestures { offset ->
                                val col = (offset.x / stridePx).toInt()
                                val row = (offset.y / stridePx).toInt()
                                val inCellX = (offset.x - col * stridePx) <= cellPx + (spacingPx * 0.5f)
                                val inCellY = (offset.y - row * stridePx) <= cellPx + (spacingPx * 0.5f)
                                if (col in 0 until prepared.columnCount &&
                                    row in 0 until prepared.rowCount &&
                                    inCellX &&
                                    inCellY
                                ) {
                                    val key = (col.toLong() shl 16) or (row.toLong() and 0xFFFFL)
                                    val tappedCell = prepared.lookupByCoord[key]
                                    if (tappedCell != null) {
                                        haptics.tick()
                                        onSelectCell(tappedCell)
                                    }
                                }
                            }
                        },
                ) {
                    val selectedDate = selectedCell?.dateString
                    prepared.orderedCells.forEach { cell ->
                        val topLeft = Offset(
                            x = cell.weekColumn * stridePx,
                            y = cell.dayOfWeekRow * stridePx,
                        )
                        drawRoundRect(
                            color = heatmapColorForIntensity(cell.intensity),
                            topLeft = topLeft,
                            size = cellSize,
                            cornerRadius = cornerRadius,
                        )
                        if (selectedDate == cell.dateString) {
                            drawRoundRect(
                                color = TriackColors.ObsidianPearl,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = cornerRadius,
                                style = selectionStroke,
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
                    text = "Idle",
                    style = TriackTypography.NumericMeta,
                    color = TriackColors.SubtleGraphite,
                )
                Spacer(modifier = Modifier.size(6.dp))
                listOf(
                    TriackColors.HeatmapIdle,
                    TriackColors.HeatmapLow,
                    TriackColors.HeatmapMedium,
                    TriackColors.HeatmapHigh,
                    TriackColors.HeatmapPeak,
                ).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.5.dp))
                            .background(swatch),
                    )
                }
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Peak",
                    style = TriackTypography.NumericMeta,
                    color = TriackColors.SubtleGraphite,
                )
            }
        }
    }
}

private fun heatmapColorForIntensity(intensity: HeatmapIntensity): Color =
    when (intensity) {
        HeatmapIntensity.NONE -> TriackColors.HeatmapIdle
        HeatmapIntensity.LOW -> TriackColors.HeatmapLow
        HeatmapIntensity.MEDIUM -> TriackColors.HeatmapMedium
        HeatmapIntensity.HIGH -> TriackColors.HeatmapHigh
        HeatmapIntensity.PEAK -> TriackColors.HeatmapPeak
    }
