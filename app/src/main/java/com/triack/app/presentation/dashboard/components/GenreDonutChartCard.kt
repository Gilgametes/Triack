package com.triack.app.presentation.dashboard.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.domain.model.GenreSliceUi
import com.triack.app.domain.model.MediaNormalizer
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

@Composable
fun GenreDonutChartCard(
    slices: ImmutableList<GenreSliceUi>,
    selectedIndex: Int?,
    activeSlice: GenreSliceUi?,
    onSelectSlice: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current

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
                        text = "Genre Distribution",
                        style = TriackTypography.CardTitle,
                        color = palette.textPrimary,
                    )
                    AnimatedContent(
                        targetState = activeSlice,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(TriackMotion.snapSpring()) togetherWith fadeOut(TriackMotion.snapSpring())
                            }
                        },
                        label = "genreSliceReadout",
                    ) { slice ->
                        Text(
                            text = slice?.let { s ->
                                val pct = (s.fraction * 100f).roundToInt()
                                val titles = MediaNormalizer.formatUnitCount(s.mediaCount, "title", "titles")
                                "${s.genre} · $pct% · $titles"
                            } ?: "Top categories across your shelf",
                            style = TriackTypography.NumericMeta,
                            color = palette.textSecondary,
                        )
                    }
                }
            }

            if (slices.isEmpty()) {
                Text(
                    text = "Track titles with genres to inspect category distribution.",
                    style = TriackTypography.BodyCompact,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                // Crisp proportional stacked horizontal bar (no clipped arcs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(palette.elevated),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    slices.forEach { slice ->
                        val isHighlighted = selectedIndex == null || selectedIndex == slice.index
                        val resolvedColor = resolveThemeSliceColor(
                            slice = slice,
                            isDark = palette.isDark,
                            lightAccent = palette.accent,
                        )
                        val barColor = if (isHighlighted) resolvedColor else resolvedColor.copy(alpha = 0.28f)
                        val barWeight = slice.fraction.coerceAtLeast(0.03f)
                        val barInteraction = remember(slice.index) { MutableInteractionSource() }
                        val barShape = RoundedCornerShape(3.dp)
                        Box(
                            modifier = Modifier
                                .weight(barWeight)
                                .fillMaxHeight()
                                .triackFocusRing(shape = barShape)
                                .clip(barShape)
                                .background(barColor)
                                .clickable(
                                    interactionSource = barInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = slice.genre,
                                ) {
                                    haptics.tick()
                                    onSelectSlice(slice.index)
                                },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.forEachIndexed { idx, slice ->
                        val isSelected = selectedIndex == slice.index
                        val pct = (slice.fraction * 100f).roundToInt()
                        val hours = slice.totalMinutes.toFloat() / 60f
                        val interaction = remember(slice.index) { MutableInteractionSource() }
                        val legendColor = resolveThemeSliceColor(
                            slice = slice,
                            isDark = palette.isDark,
                            lightAccent = palette.accent,
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 40.dp)
                                .triackFocusRing(shape = TriackShapes.ControlShape)
                                .clip(TriackShapes.ControlShape)
                                .background(if (isSelected) palette.elevated else Color.Transparent)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                ) {
                                    haptics.tick()
                                    onSelectSlice(slice.index)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(legendColor),
                                )
                                Text(
                                    text = slice.genre,
                                    style = TriackTypography.CardTitleCompact,
                                    color = if (isSelected) palette.textPrimary else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fh", hours),
                                    style = TriackTypography.NumericMeta.tabular,
                                    color = palette.textTertiary,
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "$pct%",
                                    style = TriackTypography.NumericMeta.tabular,
                                    color = if (isSelected) palette.accent else palette.textPrimary,
                                )
                            }
                        }

                        if (idx < slices.lastIndex && !isSelected) {
                            TriackHairlineDivider(color = palette.borderSubtle)
                        }
                    }
                }
            }
        }
    }
}

private fun resolveThemeSliceColor(
    slice: GenreSliceUi,
    isDark: Boolean,
    lightAccent: Color,
): Color {
    if (isDark) return Color(slice.colorArgb)
    return when (slice.index) {
        0 -> lightAccent
        1 -> Color(0xFF4B5563)
        2 -> Color(0xFF71717A)
        3 -> Color(0xFFA1A1AA)
        else -> Color(0xFFC4C4CC)
    }
}

