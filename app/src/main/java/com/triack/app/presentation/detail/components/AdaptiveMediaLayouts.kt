package com.triack.app.presentation.detail.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.FrostedGlassCard
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.haptics.TriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaType
import com.triack.app.presentation.detail.SeasonGroupUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlin.math.roundToInt

fun LazyListScope.adaptiveMediaTrackerSection(
    bundle: MediaDetailBundle,
    seasons: ImmutableList<SeasonGroupUi>,
    loggedUnitsSet: ImmutableSet<Int>,
    chapterAnchorUnit: Int?,
    markUpToModeEnabled: Boolean,
    accentColor: Color,
    haptics: TriackHaptics,
    onToggleSeason: (Int) -> Unit,
    onToggleMarkUpToMode: () -> Unit,
    onMarkEpisode: (unitNumber: Int, seasonNumber: Int) -> Unit,
    onMarkEpisodesUpTo: (unitNumber: Int, seasonNumber: Int) -> Unit,
    onSelectChapterCell: (Int) -> Unit,
    onClearAnchor: () -> Unit,
    onEditEpisodeCount: () -> Unit,
    reducedMotion: Boolean = false,
) {
    val isMovie = bundle.media.mediaType == MediaType.MOVIE
    val isBookPagesMode = bundle.media.mediaType == MediaType.BOOK &&
        bundle.status.bookUnitMode == BookTrackingUnit.PAGES

    if (isMovie) {
        return
    }

    if (bundle.media.mediaType.isEpisodicScreen) {
        item(
            key = "section_header_episodic",
            contentType = "section_header",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Episode Checklist",
                        style = TriackTypography.SectionTitle,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = if (markUpToModeEnabled) {
                            "Tap episode to fill up to it"
                        } else {
                            "Tap to toggle episodes"
                        },
                        style = TriackTypography.NumericMeta,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val upToInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .triackPressScale(upToInteraction)
                            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accentColor)
                            .clip(TriackShapes.PillShape)
                            .background(
                                if (markUpToModeEnabled) TriackColors.SignatureVolt else Color.White.copy(alpha = 0.10f),
                            )
                            .hairlineBorder(
                                shape = TriackShapes.PillShape,
                                color = Color.White.copy(alpha = 0.14f),
                            )
                            .clickable(
                                interactionSource = upToInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Toggle mark all up to here mode",
                            ) {
                                haptics.tick()
                                onToggleMarkUpToMode()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = if (markUpToModeEnabled) Color(0xFF0A0A0A) else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Up To Here",
                            style = TriackTypography.NumericMeta,
                            color = if (markUpToModeEnabled) Color(0xFF0A0A0A) else Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    val editCountInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .triackPressScale(editCountInteraction)
                            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accentColor)
                            .clip(TriackShapes.PillShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .hairlineBorder(
                                shape = TriackShapes.PillShape,
                                color = Color.White.copy(alpha = 0.14f),
                            )
                            .clickable(
                                interactionSource = editCountInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Edit total count",
                            ) {
                                haptics.tick()
                                onEditEpisodeCount()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Total",
                            style = TriackTypography.NumericMeta,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (seasons.isNotEmpty()) {
            item(
                key = "seasons_grouped_container",
                contentType = "season_grouped_panel",
            ) {
                val defaultSeason = seasons.firstOrNull { it.isExpanded }?.seasonNumber
                    ?: seasons.first().seasonNumber
                var selectedSeasonNumber by rememberSaveable(bundle.media.id) {
                    mutableIntStateOf(defaultSeason)
                }
                var checklistExpanded by rememberSaveable(bundle.media.id) {
                    mutableStateOf(true)
                }
                val activeSeason = seasons.firstOrNull { it.seasonNumber == selectedSeasonNumber }
                    ?: seasons.first()
                val activeIdx = seasons.indexOf(activeSeason).coerceAtLeast(0)
                val totalEpisodeCount = seasons.sumOf { it.episodeCount }
                val totalLoggedAcrossSeasons = seasons.sumOf { s ->
                    (s.startUnit..s.endUnit).count { unit ->
                        unit <= bundle.status.currentUnit || unit in loggedUnitsSet
                    }
                }
                val tabMetrics = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
                val density = LocalDensity.current

                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    cornerRadius = TriackShapes.HeroCorner,
                    containerColor = Color(0xB8141418),
                    borderColor = Color.White.copy(alpha = 0.12f),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Must-style collapsible "All Episodes | count" summary bar
                        val headerInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .triackFocusRing(shape = TriackShapes.CardShape, ringColor = accentColor)
                                .clickable(
                                    interactionSource = headerInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = if (checklistExpanded) {
                                        "Collapse all ${bundle.activeUnitPlural.lowercase()}"
                                    } else {
                                        "Expand all ${bundle.activeUnitPlural.lowercase()}"
                                    },
                                ) {
                                    haptics.tick()
                                    checklistExpanded = !checklistExpanded
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "All ${bundle.activeUnitPlural}",
                                    style = TriackTypography.CardTitle,
                                    color = Color.White,
                                )
                                Text(
                                    text = formatTabularText("$totalLoggedAcrossSeasons/$totalEpisodeCount"),
                                    style = TriackTypography.NumericMeta.tabular,
                                    color = accentColor,
                                )
                            }

                            Icon(
                                imageVector = if (checklistExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (checklistExpanded) "Collapse" else "Expand",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        AnimatedVisibility(
                            visible = checklistExpanded,
                            enter = if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                expandVertically(TriackMotion.smoothSettleSpring()) + fadeIn()
                            },
                            exit = if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                shrinkVertically(TriackMotion.snapSpring()) + fadeOut()
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TriackHairlineDivider(color = Color.White.copy(alpha = 0.08f))

                                // Anchored horizontal Season Pill Switcher with sliding capsule highlight
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                        .clip(TriackShapes.PillShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .hairlineBorder(
                                            shape = TriackShapes.PillShape,
                                            color = Color.White.copy(alpha = 0.10f),
                                        )
                                        .triackDirectionalKeys(
                                            onPrevious = {
                                                val prev = seasons[(activeIdx - 1 + seasons.size) % seasons.size]
                                                haptics.tick()
                                                selectedSeasonNumber = prev.seasonNumber
                                                if (!prev.isExpanded) onToggleSeason(prev.seasonNumber)
                                            },
                                            onNext = {
                                                val next = seasons[(activeIdx + 1) % seasons.size]
                                                haptics.tick()
                                                selectedSeasonNumber = next.seasonNumber
                                                if (!next.isExpanded) onToggleSeason(next.seasonNumber)
                                            },
                                        )
                                        .horizontalScroll(rememberScrollState())
                                        .padding(4.dp),
                                ) {
                                    val activeMetric = tabMetrics[activeSeason.seasonNumber]
                                    val indicatorX by animateIntAsState(
                                        targetValue = activeMetric?.first ?: 0,
                                        animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
                                        label = "seasonTabIndicatorX",
                                    )
                                    val indicatorW by animateIntAsState(
                                        targetValue = activeMetric?.second ?: 0,
                                        animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
                                        label = "seasonTabIndicatorW",
                                    )

                                    if (indicatorW > 0) {
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(indicatorX, 0) }
                                                .width(with(density) { indicatorW.toDp() })
                                                .height(36.dp)
                                                .clip(TriackShapes.PillShape)
                                                .background(Color.White),
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.selectableGroup(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        seasons.forEach { season ->
                                            val isSelected = season.seasonNumber == activeSeason.seasonNumber
                                            val doneInSeason = (season.startUnit..season.endUnit).count { unit ->
                                                unit <= bundle.status.currentUnit || unit in loggedUnitsSet
                                            }
                                            val tabInteraction = remember(season.seasonNumber) { MutableInteractionSource() }
                                            Row(
                                                modifier = Modifier
                                                    .onGloballyPositioned { coords ->
                                                        tabMetrics[season.seasonNumber] =
                                                            coords.positionInParent().x.roundToInt() to coords.size.width
                                                    }
                                                    .height(36.dp)
                                                    .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accentColor)
                                                    .clip(TriackShapes.PillShape)
                                                    .semantics {
                                                        selected = isSelected
                                                    }
                                                    .clickable(
                                                        interactionSource = tabInteraction,
                                                        indication = LocalIndication.current,
                                                        role = Role.Tab,
                                                        onClickLabel = season.title,
                                                    ) {
                                                        haptics.tick()
                                                        selectedSeasonNumber = season.seasonNumber
                                                        if (!season.isExpanded) {
                                                            onToggleSeason(season.seasonNumber)
                                                        }
                                                    }
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = season.title,
                                                    style = TriackTypography.ChipLabel,
                                                    color = if (isSelected) Color(0xFF0A0A0A) else Color.White.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                                Text(
                                                    text = formatTabularText("$doneInSeason/${season.episodeCount}"),
                                                    style = TriackTypography.NumericMeta.tabular,
                                                    color = when {
                                                        isSelected -> Color(0xFF4A4A52)
                                                        doneInSeason >= season.episodeCount -> TriackColors.SignatureVolt
                                                        else -> Color.White.copy(alpha = 0.52f)
                                                    },
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Smooth horizontal crossfading episode grid for the anchored active season
                                AnimatedContent(
                                    targetState = activeSeason,
                                    transitionSpec = {
                                        if (reducedMotion) {
                                            EnterTransition.None togetherWith ExitTransition.None
                                        } else {
                                            val forward = targetState.seasonNumber >= initialState.seasonNumber
                                            (slideInHorizontally(TriackMotion.smoothSettleSpring()) { w ->
                                                if (forward) w / 4 else -w / 4
                                            } + fadeIn(TriackMotion.smoothSettleSpring())) togetherWith
                                                (slideOutHorizontally(TriackMotion.snapSpring()) { w ->
                                                    if (forward) -w / 5 else w / 5
                                                } + fadeOut(TriackMotion.snapSpring()))
                                        }
                                    },
                                    label = "activeSeasonChecklist",
                                ) { season ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val seasonUnits = (season.startUnit..season.endUnit).toList()
                                        val chunked = seasonUnits.chunked(5)
                                        chunked.forEach { rowUnits ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                for (slot in 0 until 5) {
                                                    val unit = rowUnits.getOrNull(slot)
                                                    if (unit == null) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    } else {
                                                        val isDone = unit <= bundle.status.currentUnit || unit in loggedUnitsSet
                                                        val isNext = unit == bundle.nextUnitNumber
                                                        val cellShape = TriackShapes.ChipShape
                                                        val cellInteraction = remember(unit) { MutableInteractionSource() }
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .defaultMinSize(minHeight = 46.dp)
                                                                .aspectRatio(1.18f)
                                                                .triackPressScale(cellInteraction)
                                                                .triackFocusRing(shape = cellShape, ringColor = accentColor)
                                                                .clip(cellShape)
                                                                .background(
                                                                    when {
                                                                        isDone -> TriackColors.SignatureVolt.copy(alpha = 0.18f)
                                                                        isNext -> Color.White
                                                                        else -> Color.White.copy(alpha = 0.07f)
                                                                    },
                                                                )
                                                                .hairlineBorder(
                                                                    shape = cellShape,
                                                                    color = when {
                                                                        isDone -> TriackColors.SignatureVolt.copy(alpha = 0.45f)
                                                                        else -> Color.White.copy(alpha = 0.12f)
                                                                    },
                                                                )
                                                                .clickable(
                                                                    interactionSource = cellInteraction,
                                                                    indication = LocalIndication.current,
                                                                    role = Role.Button,
                                                                    onClickLabel = "Toggle ${bundle.activeUnitSingular} $unit",
                                                                ) {
                                                                    haptics.confirm()
                                                                    onMarkEpisode(unit, season.seasonNumber)
                                                                },
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                if (isDone) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Check,
                                                                        contentDescription = null,
                                                                        tint = TriackColors.SignatureVolt,
                                                                        modifier = Modifier.size(12.dp),
                                                                    )
                                                                }
                                                                Text(
                                                                    text = unit.toString(),
                                                                    style = TriackTypography.NumericMeta.tabular.copy(
                                                                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                                                    ),
                                                                    color = when {
                                                                        isNext && !isDone -> Color(0xFF0A0A0A)
                                                                        isDone -> TriackColors.SignatureVolt
                                                                        else -> Color.White.copy(alpha = 0.85f)
                                                                    },
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val finishSeasonInteraction = remember(season.seasonNumber) { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 40.dp)
                                                .triackPressScale(finishSeasonInteraction)
                                                .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accentColor)
                                                .clip(TriackShapes.PillShape)
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .hairlineBorder(
                                                    shape = TriackShapes.PillShape,
                                                    color = Color.White.copy(alpha = 0.12f),
                                                )
                                                .clickable(
                                                    interactionSource = finishSeasonInteraction,
                                                    indication = LocalIndication.current,
                                                    role = Role.Button,
                                                ) {
                                                    haptics.confirm()
                                                    onMarkEpisodesUpTo(season.endUnit, season.seasonNumber)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Mark all up to ${bundle.activeUnitSingular} ${season.endUnit}",
                                                style = TriackTypography.NumericMeta,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else if (!isBookPagesMode) {
        item(
            key = "section_header_chapters",
            contentType = "section_header",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = bundle.activeUnitPlural,
                        style = TriackTypography.SectionTitle,
                        color = Color.White,
                    )
                    Text(
                        text = if (chapterAnchorUnit != null) {
                            "Anchored at $chapterAnchorUnit · Tap target to log range"
                        } else {
                            "Tap one cell to anchor, second to mark range"
                        },
                        style = TriackTypography.NumericMeta,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }

                if (chapterAnchorUnit != null) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 42.dp)
                            .triackPressScale(cancelInteraction)
                            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accentColor)
                            .clip(TriackShapes.PillShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .hairlineBorder(shape = TriackShapes.PillShape, color = Color.White.copy(alpha = 0.14f))
                            .clickable(
                                interactionSource = cancelInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Cancel anchor selection",
                            ) {
                                haptics.tick()
                                onClearAnchor()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cancel",
                                style = TriackTypography.NumericMeta,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        val totalChapters = (bundle.effectiveTotalUnits ?: maxOf(bundle.status.currentUnit + 25, 40))
            .coerceIn(1, 500)
        val rowCount = (totalChapters + 4) / 5

        items(
            count = rowCount,
            key = { rowIndex -> "chapter_row_${rowIndex * 5 + 1}" },
            contentType = { "chapter_grid_row" },
        ) { rowIndex ->
            val rowStart = rowIndex * 5 + 1
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in 0 until 5) {
                    val unit = rowStart + slot
                    if (unit > totalChapters) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        val isAnchor = chapterAnchorUnit == unit
                        val isLogged = unit <= bundle.status.currentUnit || unit in loggedUnitsSet
                        val isNext = unit == bundle.nextUnitNumber
                        val cellShape = TriackShapes.ChipShape
                        val cellInteraction = remember(unit) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .aspectRatio(1.22f)
                                .triackPressScale(cellInteraction)
                                .triackFocusRing(shape = cellShape, ringColor = accentColor)
                                .clip(cellShape)
                                .background(
                                    when {
                                        isAnchor -> TriackColors.SignatureVolt
                                        isNext -> Color.White
                                        isLogged -> TriackColors.SignatureVolt.copy(alpha = 0.16f)
                                        else -> Color(0xAD141418)
                                    },
                                )
                                .hairlineBorder(
                                    shape = cellShape,
                                    color = if (isLogged) TriackColors.SignatureVolt.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.12f),
                                )
                                .clickable(
                                    interactionSource = cellInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "${bundle.activeUnitSingular} $unit",
                                ) {
                                    if (chapterAnchorUnit != null && chapterAnchorUnit != unit) {
                                        haptics.confirm()
                                    } else {
                                        haptics.tick()
                                    }
                                    onSelectChapterCell(unit)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = unit.toString(),
                                style = TriackTypography.NumericMeta.tabular.copy(
                                    fontWeight = if (isAnchor || isNext) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = when {
                                    isAnchor || isNext -> Color(0xFF0A0A0A)
                                    isLogged -> TriackColors.SignatureVolt
                                    else -> Color.White.copy(alpha = 0.85f)
                                },
                            )
                        }
                    }
                }
            }
        }
        item(
            key = "chapter_grid_bottom_pad",
            contentType = "bottom_spacer",
        ) {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
