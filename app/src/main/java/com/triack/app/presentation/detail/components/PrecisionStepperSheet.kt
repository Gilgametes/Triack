package com.triack.app.presentation.detail.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.components.LiquidGlassPillButton
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackFocusRing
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
    val palette = TriackThemeTokens.palette
    val shapes = TriackThemeTokens.shapes
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxUnit = bundle.effectiveTotalUnits ?: maxOf(bundle.status.currentUnit + 100, 999)
    var draftUnit by rememberSaveable(bundle.status.currentUnit, bundle.status.bookUnitMode) {
        mutableIntStateOf(bundle.status.currentUnit)
    }
    var directInput by rememberSaveable(bundle.status.currentUnit, bundle.status.bookUnitMode) {
        mutableStateOf(bundle.status.currentUnit.toString())
    }
    val draftSeason by rememberSaveable(bundle.status.currentSeason) { mutableIntStateOf(bundle.status.currentSeason) }
    var draftRating by rememberSaveable(bundle.status.userRating) {
        mutableFloatStateOf(bundle.status.userRating ?: 0f)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.elevated,
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) snap() else TriackMotion.sheetMorphSpring(),
                )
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
                    color = palette.textPrimary,
                )
                Text(
                    text = "Adjust ${bundle.activeUnitSingular.lowercase()} progress & score",
                    style = TriackTypography.NumericMeta,
                    color = palette.textSecondary,
                )
            }

            TonalPanel(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = shapes.heroCorner,
                containerColor = palette.card,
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
                        val decreaseInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(decreaseInteraction)
                                .triackFocusRing(shape = CircleShape)
                                .clip(CircleShape)
                                .background(palette.elevated)
                                .hairlineBorder(shape = CircleShape, color = palette.border)
                                .clickable(
                                    interactionSource = decreaseInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Decrease ${bundle.activeUnitSingular}",
                                ) {
                                    if (draftUnit > 0) {
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.STEP)
                                        draftUnit -= 1
                                        directInput = draftUnit.toString()
                                    } else {
                                        haptics.reject()
                                        sound.play(TriackSoundEffect.REJECT)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = palette.textPrimary)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            RollingNumberText(
                                value = draftUnit,
                                style = TriackTypography.BentoMetricMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = bundle.effectiveTotalUnits?.let { "of $it ${bundle.activeUnitPlural.lowercase()}" }
                                    ?: bundle.activeUnitPlural.lowercase(),
                                style = TriackTypography.NumericMeta,
                                color = palette.textSecondary,
                            )
                        }

                        val increaseInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(increaseInteraction)
                                .triackFocusRing(shape = CircleShape)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .clickable(
                                    interactionSource = increaseInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Increase ${bundle.activeUnitSingular}",
                                ) {
                                    if (draftUnit < maxUnit) {
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.STEP)
                                        draftUnit += 1
                                        directInput = draftUnit.toString()
                                    } else {
                                        haptics.reject()
                                        sound.play(TriackSoundEffect.REJECT)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = palette.onAccent)
                        }
                    }

                    Slider(
                        value = draftUnit.toFloat().coerceIn(0f, maxUnit.toFloat()),
                        onValueChange = { raw ->
                            val rounded = raw.roundToInt().coerceIn(0, maxUnit)
                            if (rounded != draftUnit) {
                                haptics.tick()
                                sound.play(TriackSoundEffect.STEP)
                                draftUnit = rounded
                                directInput = rounded.toString()
                            }
                        },
                        valueRange = 0f..maxUnit.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.textPrimary,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.elevated,
                        ),
                    )

                    OutlinedTextField(
                        value = directInput,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit)
                            directInput = digits
                            digits.toIntOrNull()?.let { typed ->
                                draftUnit = typed.coerceIn(0, maxUnit)
                            }
                        },
                        label = { Text("Direct ${bundle.activeUnitSingular} Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.textPrimary,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.textPrimary,
                            unfocusedLabelColor = palette.textSecondary,
                            cursorColor = palette.accent,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf(1, 5, 10, 25).forEach { jump ->
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                            .triackPressScale(interaction)
                            .triackFocusRing(shape = shapes.controlShape)
                            .clip(shapes.controlShape)
                            .background(palette.card)
                            .hairlineBorder(shape = shapes.controlShape, color = palette.border)
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClickLabel = "Add $jump",
                            ) {
                                haptics.tick()
                                sound.play(TriackSoundEffect.STEP)
                                draftUnit = (draftUnit + jump).coerceAtMost(maxUnit)
                                directInput = draftUnit.toString()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+$jump",
                            style = TriackTypography.NumericMeta.tabular,
                            color = palette.textPrimary,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Status",
                    style = TriackTypography.CardTitleCompact,
                    color = palette.textSecondary,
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
                                .defaultMinSize(minHeight = 44.dp)
                                .triackPressScale(interaction)
                                .triackFocusRing(shape = TriackShapes.PillShape)
                                .clip(TriackShapes.PillShape)
                                .background(
                                    if (selected) palette.activePillBg else palette.card,
                                )
                                .let { mod ->
                                    if (selected) mod else mod.hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                                }
                                .clickable(
                                    interactionSource = interaction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Set status ${stateOption.displayName}",
                                ) {
                                    haptics.tick()
                                    sound.play(TriackSoundEffect.TAB_TICK)
                                    onSelectState(stateOption)
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stateOption.displayName,
                                style = TriackTypography.ChipLabel,
                                color = if (selected) palette.activePillContent else palette.textPrimary,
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
                        color = palette.textSecondary,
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
                            sound.play(TriackSoundEffect.STEP)
                            draftRating = snapped
                        }
                    },
                    onValueChangeFinished = {
                        onUpdateRating(draftRating.takeIf { it > 0.1f })
                    },
                    valueRange = 0f..10f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.textPrimary,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.card,
                    ),
                )
            }

            LiquidGlassPillButton(
                label = "Save Progress",
                emphasized = true,
                soundEffect = TriackSoundEffect.COMPLETE,
                onClick = {
                    haptics.confirm()
                    onApplyProgress(draftUnit, draftSeason)
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
