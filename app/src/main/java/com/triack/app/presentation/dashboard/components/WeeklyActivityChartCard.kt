package com.triack.app.presentation.dashboard.components

import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.continuous
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.LayeredComponent
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import com.patrykandpatrick.vico.core.common.shape.MarkerCorneredShape
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.domain.model.WeeklyActivityPoint
import kotlinx.collections.immutable.ImmutableList

@Composable
fun WeeklyActivityChartCard(
    points: ImmutableList<WeeklyActivityPoint>,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val modelProducer = remember { CartesianChartModelProducer() }
    val weeklyTotal = remember(points) { points.sumOf { it.totalUnits } }

    LaunchedEffect(points) {
        if (points.isNotEmpty()) {
            modelProducer.runTransaction {
                lineSeries {
                    series(points.map { it.totalUnits })
                }
            }
        }
    }

    val bottomFormatter = remember(points) {
        CartesianValueFormatter { _, value, _ ->
            points.getOrNull(value.toInt())?.dayLabel ?: ""
        }
    }

    val markerLabel = rememberTextComponent(
        color = TriackColors.ObsidianPearl,
        textSize = 12.sp,
        padding = insets(horizontal = 10.dp, vertical = 5.dp),
        background = rememberShapeComponent(
            fill = fill(TriackColors.InteractiveCard),
            shape = MarkerCorneredShape(CorneredShape.Pill),
            strokeFill = fill(TriackColors.Hairline),
            strokeThickness = 1.dp,
        ),
    )

    val markerIndicatorOuter = rememberShapeComponent(
        fill = fill(TriackColors.ChampagneAmber.copy(alpha = 0.24f)),
        shape = CorneredShape.Pill,
    )
    val markerIndicatorInner = rememberShapeComponent(
        fill = fill(TriackColors.ChampagneAmber),
        shape = CorneredShape.Pill,
    )

    val marker = rememberDefaultCartesianMarker(
        label = markerLabel,
        indicator = {
            LayeredComponent(
                back = markerIndicatorOuter,
                front = markerIndicatorInner,
                padding = insets(4.dp),
            )
        },
        indicatorSize = 14.dp,
        guideline = rememberLineComponent(
            fill = fill(TriackColors.ChampagneAmber.copy(alpha = 0.28f)),
            thickness = 1.dp,
        ),
    )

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
                        text = "Weekly Momentum",
                        style = TriackTypography.SectionTitle,
                    )
                    Text(
                        text = "Last 7 days",
                        style = TriackTypography.NumericMeta,
                        color = TriackColors.SubtleGraphite,
                    )
                }

                if (weeklyTotal > 0) {
                    Text(
                        text = "$weeklyTotal units",
                        style = TriackTypography.NumericMeta.tabular,
                        color = TriackColors.ChampagneAmber,
                    )
                }
            }

            if (points.isEmpty() || points.all { it.totalUnits == 0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Log episodes or chapters to chart your 7-day cadence.",
                        style = TriackTypography.Body,
                    )
                }
            } else {
                val line = LineCartesianLayer.rememberLine(
                    fill = LineCartesianLayer.LineFill.single(fill(TriackColors.ChampagneAmber)),
                    stroke = LineCartesianLayer.LineStroke.continuous(thickness = 2.dp),
                    areaFill = LineCartesianLayer.AreaFill.single(
                        fill = fill(
                            ShaderProvider.verticalGradient(
                                arrayOf(
                                    TriackColors.ChampagneAmber.copy(alpha = 0.20f),
                                    TriackColors.ChampagneAmber.copy(alpha = 0.01f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                    ),
                    pointConnector = LineCartesianLayer.PointConnector.cubic(curvature = 0.42f),
                )

                val lineLayer = rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(line),
                )

                val axisLabel = rememberAxisLabelComponent(
                    color = TriackColors.SubtleGraphite,
                    textSize = 11.sp,
                )

                val guideline = rememberLineComponent(
                    fill = fill(TriackColors.HairlineSubtle),
                    thickness = 0.75.dp,
                )

                val maxUnits = remember(points) { points.maxOfOrNull { it.totalUnits } ?: 1 }
                val yStep = remember(maxUnits) {
                    when {
                        maxUnits <= 4 -> 1.0
                        maxUnits <= 12 -> 3.0
                        maxUnits <= 24 -> 6.0
                        else -> ((maxUnits / 4 + 4) / 5 * 5).coerceAtLeast(5).toDouble()
                    }
                }
                val startPlacer = remember(yStep) {
                    VerticalAxis.ItemPlacer.step(step = { yStep })
                }
                val startFormatter = remember {
                    CartesianValueFormatter { _, value, _ ->
                        kotlin.math.round(value).toInt().toString()
                    }
                }

                val chart = rememberCartesianChart(
                    lineLayer,
                    startAxis = VerticalAxis.rememberStart(
                        label = axisLabel,
                        valueFormatter = startFormatter,
                        itemPlacer = startPlacer,
                        line = null,
                        tick = null,
                        guideline = guideline,
                    ),
                    bottomAxis = HorizontalAxis.rememberBottom(
                        label = axisLabel,
                        valueFormatter = bottomFormatter,
                        line = null,
                        tick = null,
                        guideline = null,
                    ),
                    marker = marker,
                )

                CartesianChartHost(
                    chart = chart,
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(186.dp),
                    animationSpec = if (reducedMotion) snap() else TriackMotion.smoothSettleSpring(),
                    animateIn = !reducedMotion,
                )
            }
        }
    }
}
