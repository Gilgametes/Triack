package com.triack.app.presentation.detail.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.TrackingState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PrecisionStepperSheet(
    bundle: MediaDetailBundle,
    accentColor: Color,
    onDismiss: () -> Unit,
    onApplyProgress: (targetUnit: Int, seasonNumber: Int) -> Unit,
    onSelectState: (TrackingState) -> Unit,
    onUpdateRating: (Float?) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxUnit = bundle.media.totalUnits ?: 9999
    var draftUnit by rememberSaveable(bundle.status.currentUnit) { mutableIntStateOf(bundle.status.currentUnit) }
    val draftSeason by rememberSaveable(bundle.status.currentSeason) { mutableIntStateOf(bundle.status.currentSeason) }
    var draftRating by rememberSaveable(bundle.status.userRating) {
        mutableFloatStateOf(bundle.status.userRating ?: 0f)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TriackColors.ElevatedSurface,
        contentColor = TriackColors.ObsidianPearl,
        scrimColor = Color.Black.copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bundle.media.title,
                    style = TriackTypography.SectionTitle,
                )
                Text(
                    text = "Set ${bundle.media.mediaType.unitSingular.lowercase()} progress & score",
                    style = TriackTypography.NumericMeta,
                )
            }

            TonalPanel(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = TriackShapes.CardCorner,
                containerColor = TriackColors.InteractiveCard,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val decreaseInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .triackPressScale(decreaseInteraction)
                            .clip(CircleShape)
                            .background(TriackColors.ElevatedSurface)
                            .hairlineBorder(shape = CircleShape)
                            .clickable(
                                interactionSource = decreaseInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Decrease ${bundle.media.mediaType.unitSingular}",
                            ) {
                                if (draftUnit > 0) {
                                    haptics.tick()
                                    draftUnit -= 1
                                } else {
                                    haptics.reject()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = TriackColors.ObsidianPearl)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RollingNumberText(
                            value = draftUnit,
                            style = TriackTypography.BentoMetricMedium,
                            color = TriackColors.ObsidianPearl,
                        )
                        Text(
                            text = bundle.media.totalUnits?.let { "of $it ${bundle.media.mediaType.unitPlural.lowercase()}" }
                                ?: bundle.media.mediaType.unitPlural.lowercase(),
                            style = TriackTypography.NumericMeta,
                        )
                    }

                    val increaseInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .triackPressScale(increaseInteraction)
                            .clip(CircleShape)
                            .background(TriackColors.ChampagneAmber)
                            .clickable(
                                interactionSource = increaseInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Increase ${bundle.media.mediaType.unitSingular}",
                            ) {
                                if (draftUnit < maxUnit) {
                                    haptics.tick()
                                    draftUnit += 1
                                } else {
                                    haptics.reject()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = TriackColors.VoidCanvas)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf(1, 5, 10).forEach { jump ->
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .triackPressScale(interaction)
                            .clip(TriackShapes.ControlShape)
                            .background(TriackColors.InteractiveCard)
                            .hairlineBorder(shape = TriackShapes.ControlShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Add $jump",
                            ) {
                                haptics.tick()
                                draftUnit = (draftUnit + jump).coerceAtMost(maxUnit)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+$jump",
                            style = TriackTypography.NumericMeta.tabular,
                            color = TriackColors.ObsidianPearl,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Status",
                    style = TriackTypography.CardTitleCompact,
                    color = TriackColors.MutedTitanium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrackingState.entries.forEach { stateOption ->
                        val selected = bundle.status.state == stateOption
                        val interaction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .triackPressScale(interaction)
                                .clip(TriackShapes.PillShape)
                                .background(
                                    if (selected) TriackColors.ActionIvory
                                    else TriackColors.InteractiveCard,
                                )
                                .let { mod ->
                                    if (selected) mod else mod.hairlineBorder(shape = TriackShapes.PillShape)
                                }
                                .clickable(
                                    interactionSource = interaction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Set status ${stateOption.displayName}",
                                ) {
                                    haptics.tick()
                                    onSelectState(stateOption)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stateOption.displayName,
                                style = TriackTypography.ChipLabel,
                                color = if (selected) TriackColors.VoidCanvas else TriackColors.ObsidianPearl,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Personal Score",
                        style = TriackTypography.CardTitleCompact,
                        color = TriackColors.MutedTitanium,
                    )
                    Text(
                        text = if (draftRating <= 0.1f) {
                            "Unrated"
                        } else {
                            String.format(Locale.US, "%.1f / 10", draftRating)
                        },
                        style = TriackTypography.ChipLabel,
                        color = accentColor,
                    )
                }
                Slider(
                    value = draftRating,
                    onValueChange = { raw ->
                        val snapped = (raw * 2f).roundToInt() / 2f
                        if (snapped != draftRating) {
                            haptics.tick()
                            draftRating = snapped
                        }
                    },
                    onValueChangeFinished = {
                        onUpdateRating(draftRating.takeIf { it > 0.1f })
                    },
                    valueRange = 0f..10f,
                    colors = SliderDefaults.colors(
                        thumbColor = TriackColors.ActionIvory,
                        activeTrackColor = TriackColors.ChampagneAmber,
                        inactiveTrackColor = TriackColors.RaisedControl,
                    ),
                )
            }

            val commitInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .triackPressScale(commitInteraction)
                    .clip(TriackShapes.PillShape)
                    .background(TriackColors.ActionIvory)
                    .clickable(
                        interactionSource = commitInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                    ) {
                        haptics.confirm()
                        onApplyProgress(draftUnit, draftSeason)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Save Progress",
                    style = TriackTypography.ButtonLabel,
                    color = TriackColors.VoidCanvas,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
