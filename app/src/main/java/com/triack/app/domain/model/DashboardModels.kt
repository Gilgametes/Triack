package com.triack.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
enum class HeatmapIntensity {
    NONE,
    LOW,
    MEDIUM,
    HIGH,
    PEAK,
}

@Immutable
data class WeeklyActivityPoint(
    val dateString: String,
    val dayLabel: String,
    val totalUnits: Int,
    val totalMinutes: Int,
    val logCount: Int,
)

@Immutable
data class HeatmapDayCell(
    val dateString: String,
    val weekColumn: Int,
    val dayOfWeekRow: Int,
    val totalUnits: Int,
    val totalMinutes: Int,
    val intensity: HeatmapIntensity,
)

@Immutable
data class GenreSliceUi(
    val index: Int,
    val genre: String,
    val mediaCount: Int,
    val loggedUnits: Int,
    val totalMinutes: Int,
    val fraction: Float,
    val colorArgb: Long,
)

@Immutable
data class DashboardSnapshot(
    val currentStreakDays: Int = 0,
    val totalHoursConsumed: Float = 0f,
    val totalUnitsLogged: Long = 0L,
    val completedTitlesCount: Int = 0,
    val weeklyActivity: ImmutableList<WeeklyActivityPoint> = persistentListOf(),
    val heatmapCells: ImmutableList<HeatmapDayCell> = persistentListOf(),
    val genreSlices: ImmutableList<GenreSliceUi> = persistentListOf(),
)
