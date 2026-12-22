package com.triack.app.presentation.detail.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.haptics.TriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.presentation.detail.SeasonGroupUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

fun LazyListScope.adaptiveMediaTrackerSection(
    bundle: MediaDetailBundle,
    seasons: ImmutableList<SeasonGroupUi>,
    loggedUnitsSet: ImmutableSet<Int>,
    chapterAnchorUnit: Int?,
    accentColor: Color,
    haptics: TriackHaptics,
    onToggleSeason: (Int) -> Unit,
    onMarkEpisode: (unitNumber: Int, seasonNumber: Int) -> Unit,
    onSelectChapterCell: (Int) -> Unit,
    onClearAnchor: () -> Unit,
    reducedMotion: Boolean = false,
) {
    if (bundle.media.mediaType.isEpisodicScreen) {
        item(
            key = "section_header_episodic",
            contentType = "section_header",
        ) {
            Text(
                text = "Episodes & Sessions",
                style = TriackTypography.SectionTitle,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
            )
        }

        item(
            key = "seasons_grouped_container",
            contentType = "season_grouped_panel",
        ) {
            TonalPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                cornerRadius = TriackShapes.CardCorner,
                containerColor = TriackColors.ElevatedSurface,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    seasons.forEachIndexed { sIdx, season ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = if (season.isExpanded) {
                                        "Collapse ${season.title}"
                                    } else {
                                        "Expand ${season.title}"
                                    },
                                ) {
                                    haptics.tick()
                                    onToggleSeason(season.seasonNumber)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = season.title,
                                    style = TriackTypography.CardTitle,
                                )
                                Text(
                                    text = "${bundle.media.mediaType.unitPlural} ${season.startUnit}–${season.endUnit}",
                                    style = TriackTypography.NumericMeta,
                                    color = TriackColors.SubtleGraphite,
                                )
                            }
                            Icon(
                                imageVector = if (season.isExpanded) {
                                    Icons.Rounded.ExpandLess
                                } else {
                                    Icons.Rounded.ExpandMore
                                },
                                contentDescription = null,
                                tint = TriackColors.MutedTitanium,
                            )
                        }

                        AnimatedVisibility(
                            visible = season.isExpanded,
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                for (unit in season.startUnit..season.endUnit) {
                                    TriackHairlineDivider(
                                        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
                                    )
                                    val isDone = unit <= bundle.status.currentUnit || unit in loggedUnitsSet
                                    val isNext = unit == bundle.nextUnitNumber
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .background(
                                                if (isNext) TriackColors.InteractiveCard
                                                else Color.Transparent,
                                            )
                                            .clickable(
                                                role = Role.Button,
                                                onClickLabel = "Mark ${bundle.media.mediaType.unitSingular} $unit",
                                            ) {
                                                haptics.confirm()
                                                onMarkEpisode(unit, season.seasonNumber)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isDone -> TriackColors.JadeMint.copy(alpha = 0.18f)
                                                            isNext -> TriackColors.ChampagneAmber.copy(alpha = 0.22f)
                                                            else -> TriackColors.InteractiveCard
                                                        },
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isDone) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = TriackColors.JadeMint,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                } else {
                                                    Text(
                                                        text = unit.toString(),
                                                        style = TriackTypography.NumericMeta,
                                                        color = if (isNext) {
                                                            TriackColors.ChampagneAmber
                                                        } else {
                                                            TriackColors.SubtleGraphite
                                                        },
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "${bundle.media.mediaType.unitSingular} $unit",
                                                style = TriackTypography.CardTitleCompact.tabular,
                                                color = if (isDone) {
                                                    TriackColors.MutedTitanium
                                                } else {
                                                    TriackColors.ObsidianPearl
                                                },
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = "${bundle.media.unitRuntimeMinutes}m",
                                                style = TriackTypography.NumericMeta,
                                                color = TriackColors.SubtleGraphite,
                                            )
                                            Text(
                                                text = when {
                                                    isDone -> "Logged"
                                                    isNext -> "Up Next"
                                                    else -> "Mark"
                                                },
                                                style = TriackTypography.NumericMeta.copy(fontWeight = FontWeight.SemiBold),
                                                color = when {
                                                    isDone -> TriackColors.JadeMint
                                                    isNext -> TriackColors.ChampagneAmber
                                                    else -> TriackColors.MutedTitanium
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (sIdx < seasons.lastIndex) {
                            TriackHairlineDivider()
                        }
                    }
                }
            }
        }
    } else {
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
                        text = bundle.media.mediaType.unitPlural,
                        style = TriackTypography.SectionTitle,
                    )
                    Text(
                        text = if (chapterAnchorUnit != null) {
                            "Anchored at $chapterAnchorUnit · Tap target to log range"
                        } else {
                            "Tap one cell to anchor, second to mark range"
                        },
                        style = TriackTypography.NumericMeta,
                        color = TriackColors.SubtleGraphite,
                    )
                }

                if (chapterAnchorUnit != null) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(TriackShapes.PillShape)
                            .background(TriackColors.InteractiveCard)
                            .hairlineBorder(shape = TriackShapes.PillShape)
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
                                tint = TriackColors.ObsidianPearl,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cancel",
                                style = TriackTypography.NumericMeta,
                                color = TriackColors.ObsidianPearl,
                            )
                        }
                    }
                }
            }
        }

        val totalChapters = (bundle.media.totalUnits ?: maxOf(bundle.status.currentUnit + 25, 40))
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .aspectRatio(1.22f)
                                .clip(cellShape)
                                .background(
                                    when {
                                        isAnchor -> TriackColors.ChampagneAmber
                                        isNext -> TriackColors.ActionIvory
                                        isLogged -> TriackColors.ChampagneAmber.copy(alpha = 0.14f)
                                        else -> TriackColors.ElevatedSurface
                                    },
                                )
                                .let { mod ->
                                    if (!isAnchor && !isNext && !isLogged) {
                                        mod.hairlineBorder(shape = cellShape)
                                    } else {
                                        mod
                                    }
                                }
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "${bundle.media.mediaType.unitSingular} $unit",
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
                                    isAnchor || isNext -> TriackColors.VoidCanvas
                                    isLogged -> accentColor.takeIf { it != Color.Transparent } ?: TriackColors.ChampagneAmber
                                    else -> TriackColors.MutedTitanium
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
