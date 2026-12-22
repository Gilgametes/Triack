package com.triack.app.presentation.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.triack.app.core.designsystem.components.RollingFormattedMetric
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HeroStreakBentoCard(
    streakDays: Int,
    totalUnitsLogged: Long,
    modifier: Modifier = Modifier,
) {
    val isActive = streakDays > 0
    TonalPanel(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = TriackColors.ElevatedSurface,
        borderColor = TriackColors.Hairline,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) TriackColors.ChampagneAmber else TriackColors.SubtleGraphite,
                            ),
                    )
                    Text(
                        text = "CURRENT STREAK",
                        style = TriackTypography.NumericMeta.copy(letterSpacing = 0.8.sp),
                        color = TriackColors.MutedTitanium,
                    )
                }

                Text(
                    text = "$totalUnitsLogged logged",
                    style = TriackTypography.NumericMeta.tabular,
                    color = TriackColors.MutedTitanium,
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                RollingNumberText(
                    value = streakDays,
                    style = TriackTypography.BentoHeroMetric,
                    color = TriackColors.ObsidianPearl,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (streakDays == 1) "day" else "days",
                    style = TriackTypography.SectionTitle,
                    color = if (isActive) TriackColors.ChampagneAmber else TriackColors.MutedTitanium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            TriackHairlineDivider(color = TriackColors.HairlineSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isActive) "Consecutive daily cadence" else "Log any unit to begin a streak",
                    style = TriackTypography.BodyCompact,
                    color = TriackColors.MutedTitanium,
                )
                Text(
                    text = if (isActive) "Active" else "Idle",
                    style = TriackTypography.NumericMeta.tabular,
                    color = if (isActive) TriackColors.ChampagneAmber else TriackColors.SubtleGraphite,
                )
            }
        }
    }
}

@Composable
fun TotalHoursBentoCard(
    totalHoursConsumed: Float,
    modifier: Modifier = Modifier,
) {
    TonalPanel(
        modifier = modifier.defaultMinSize(minHeight = 124.dp),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = TriackColors.ElevatedSurface,
        borderColor = TriackColors.Hairline,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = TriackColors.SilverMist,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Time Logged",
                    style = TriackTypography.BodyCompact,
                    color = TriackColors.MutedTitanium,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val tenths = (totalHoursConsumed * 10f).roundToInt().toLong()
            RollingFormattedMetric(
                keyMetric = tenths,
                formattedText = String.format(Locale.US, "%.1fh", totalHoursConsumed),
                style = TriackTypography.BentoMetricMedium,
                color = TriackColors.ObsidianPearl,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Runtime sum",
                style = TriackTypography.NumericMeta,
                color = TriackColors.SubtleGraphite,
            )
        }
    }
}

@Composable
fun CompletedTitlesBentoCard(
    completedTitlesCount: Int,
    modifier: Modifier = Modifier,
) {
    TonalPanel(
        modifier = modifier.defaultMinSize(minHeight = 124.dp),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = TriackColors.ElevatedSurface,
        borderColor = TriackColors.Hairline,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = TriackColors.JadeMint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Completed",
                    style = TriackTypography.BodyCompact,
                    color = TriackColors.MutedTitanium,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            RollingNumberText(
                value = completedTitlesCount,
                style = TriackTypography.BentoMetricMedium,
                color = TriackColors.ObsidianPearl,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Finished titles",
                style = TriackTypography.NumericMeta,
                color = TriackColors.SubtleGraphite,
            )
        }
    }
}
