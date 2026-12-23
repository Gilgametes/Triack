package com.triack.app.presentation.dashboard

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.presentation.dashboard.components.CompletedTitlesBentoCard
import com.triack.app.presentation.dashboard.components.GenreDonutChartCard
import com.triack.app.presentation.dashboard.components.HeroStreakBentoCard
import com.triack.app.presentation.dashboard.components.ObsidianActivityHeatmapCard
import com.triack.app.presentation.dashboard.components.TotalHoursBentoCard
import com.triack.app.presentation.dashboard.components.WeeklyActivityChartCard

@Composable
fun DashboardRoute(
    onOpenSettings: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onIntent: (DashboardIntent) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val haptics = LocalTriackHaptics.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TriackColors.VoidCanvas),
    ) {
        if (uiState.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(140.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerSkeletonCard(modifier = Modifier.weight(1f).height(124.dp))
                    ShimmerSkeletonCard(modifier = Modifier.weight(1f).height(124.dp))
                }
                ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(240.dp))
            }
        } else {
            val snapshot = uiState.snapshot

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = 120.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(
                    span = { GridItemSpan(2) },
                    key = "dashboard_header",
                    contentType = "header",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "Pulse",
                                style = TriackTypography.HeroTitle,
                            )
                            Text(
                                text = "Cadence, hours, and genre balance",
                                style = TriackTypography.BodyCompact,
                            )
                        }

                        val settingsInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(settingsInteraction)
                                .clip(CircleShape)
                                .background(TriackColors.ElevatedSurface)
                                .hairlineBorder(shape = CircleShape)
                                .clickable(
                                    interactionSource = settingsInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Settings & Vault",
                                ) {
                                    haptics.tick()
                                    onOpenSettings()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = TriackColors.ObsidianPearl,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                if (snapshot.totalUnitsLogged == 0L) {
                    item(
                        span = { GridItemSpan(2) },
                        key = "showcase_prompt",
                        contentType = "prompt_card",
                    ) {
                        TonalPanel(
                            cornerRadius = TriackShapes.HeroCorner,
                            containerColor = TriackColors.ElevatedSurface,
                            borderColor = TriackColors.Hairline,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "No activity recorded yet",
                                        style = TriackTypography.CardTitle,
                                    )
                                    Text(
                                        text = "Load sample history to populate streaks and charts.",
                                        style = TriackTypography.BodyCompact,
                                    )
                                }
                                Spacer(modifier = Modifier.size(12.dp))
                                val seedInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .triackPressScale(seedInteraction)
                                        .clip(TriackShapes.PillShape)
                                        .background(TriackColors.ActionIvory)
                                        .clickable(
                                            interactionSource = seedInteraction,
                                            indication = LocalIndication.current,
                                            role = Role.Button,
                                        ) {
                                            haptics.confirm()
                                            onIntent(DashboardIntent.LoadShowcaseData)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Load Samples",
                                        style = TriackTypography.ChipLabel,
                                        color = TriackColors.VoidCanvas,
                                    )
                                }
                            }
                        }
                    }
                }

                item(
                    span = { GridItemSpan(2) },
                    key = "hero_streak_card",
                    contentType = "hero_streak_bento",
                ) {
                    HeroStreakBentoCard(
                        streakDays = snapshot.currentStreakDays,
                        totalUnitsLogged = snapshot.totalUnitsLogged,
                    )
                }

                item(
                    span = { GridItemSpan(1) },
                    key = "total_hours_card",
                    contentType = "metric_bento",
                ) {
                    TotalHoursBentoCard(
                        totalHoursConsumed = snapshot.totalHoursConsumed,
                    )
                }

                item(
                    span = { GridItemSpan(1) },
                    key = "completed_titles_card",
                    contentType = "metric_bento",
                ) {
                    CompletedTitlesBentoCard(
                        completedTitlesCount = snapshot.completedTitlesCount,
                    )
                }

                item(
                    span = { GridItemSpan(2) },
                    key = "weekly_chart_card",
                    contentType = "weekly_chart",
                ) {
                    WeeklyActivityChartCard(
                        points = snapshot.weeklyActivity,
                    )
                }

                item(
                    span = { GridItemSpan(2) },
                    key = "genre_donut_card",
                    contentType = "genre_donut",
                ) {
                    GenreDonutChartCard(
                        slices = snapshot.genreSlices,
                        selectedIndex = uiState.selectedGenreIndex,
                        activeSlice = uiState.activeGenreSlice,
                        onSelectSlice = { idx ->
                            onIntent(DashboardIntent.SelectGenreSlice(idx))
                        },
                    )
                }

                item(
                    span = { GridItemSpan(2) },
                    key = "heatmap_card",
                    contentType = "heatmap",
                ) {
                    ObsidianActivityHeatmapCard(
                        cells = snapshot.heatmapCells,
                        selectedCell = uiState.selectedHeatmapCell,
                        onSelectCell = { cell ->
                            onIntent(DashboardIntent.SelectHeatmapCell(cell))
                        },
                    )
                }
            }
        }
    }
}
