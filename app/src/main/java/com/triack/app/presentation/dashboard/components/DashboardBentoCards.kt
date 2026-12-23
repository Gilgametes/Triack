package com.triack.app.presentation.dashboard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.RollingFormattedMetric
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StreakMetricBentoCard(
    streakDays: Int,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    BentoStatTile(
        label = "Current Streak",
        icon = Icons.Rounded.LocalFireDepartment,
        iconTint = if (streakDays > 0) palette.accent else palette.textTertiary,
        subLabel = if (streakDays > 0) "Active daily streak" else "Log today to begin",
        modifier = modifier,
    ) {
        RollingFormattedMetric(
            keyMetric = streakDays.toLong(),
            formattedText = "${streakDays}d",
            style = TriackTypography.BentoMetricMedium,
            color = palette.textPrimary,
        )
    }
}

@Composable
fun TotalHoursBentoCard(
    totalHoursConsumed: Float,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    BentoStatTile(
        label = "Hours Watched",
        icon = Icons.Rounded.Schedule,
        iconTint = palette.textSecondary,
        subLabel = "Total time logged",
        modifier = modifier,
    ) {
        val tenths = (totalHoursConsumed * 10f).roundToInt().toLong()
        RollingFormattedMetric(
            keyMetric = tenths,
            formattedText = String.format(Locale.US, "%.1fh", totalHoursConsumed),
            style = TriackTypography.BentoMetricMedium,
            color = palette.textPrimary,
        )
    }
}

@Composable
fun UnitsLoggedBentoCard(
    totalUnitsLogged: Long,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    BentoStatTile(
        label = "Pages & Chapters",
        icon = Icons.Rounded.AutoStories,
        iconTint = palette.textSecondary,
        subLabel = "Episodes, chapters & pages",
        modifier = modifier,
    ) {
        RollingNumberText(
            value = totalUnitsLogged.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            style = TriackTypography.BentoMetricMedium,
            color = palette.textPrimary,
        )
    }
}

@Composable
fun CompletedTitlesBentoCard(
    completedTitlesCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    BentoStatTile(
        label = "Completed",
        icon = Icons.Rounded.CheckCircle,
        iconTint = palette.success,
        subLabel = "Finished titles",
        modifier = modifier,
    ) {
        RollingNumberText(
            value = completedTitlesCount,
            style = TriackTypography.BentoMetricMedium,
            color = palette.textPrimary,
        )
    }
}

@Composable
private fun BentoStatTile(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    subLabel: String,
    modifier: Modifier = Modifier,
    metricContent: @Composable () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    TonalPanel(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 122.dp),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = palette.card,
        borderColor = palette.border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = TriackTypography.BodyCompact,
                    color = palette.textSecondary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            metricContent()
            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subLabel,
                style = TriackTypography.NumericMeta,
                color = palette.textTertiary,
            )
        }
    }
}
