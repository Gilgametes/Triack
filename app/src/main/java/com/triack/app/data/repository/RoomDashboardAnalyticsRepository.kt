package com.triack.app.data.repository

import com.triack.app.core.di.DefaultDispatcher
import com.triack.app.data.local.DailyActivityRow
import com.triack.app.data.local.GenreStatRow
import com.triack.app.data.local.TrackingDao
import com.triack.app.domain.model.DashboardSnapshot
import com.triack.app.domain.model.GenreSliceUi
import com.triack.app.domain.model.HeatmapDayCell
import com.triack.app.domain.model.HeatmapIntensity
import com.triack.app.domain.model.WeeklyActivityPoint
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

@Singleton
class RoomDashboardAnalyticsRepository @Inject constructor(
    private val trackingDao: TrackingDao,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : DashboardAnalyticsRepository {

    override fun observeDashboardSnapshot(): Flow<DashboardSnapshot> =
        combine(
            trackingDao.observeCurrentStreakDays(),
            trackingDao.observeTotalConsumptionSummary(),
            trackingDao.observeActivityHeatmap(daysBack = 89),
            trackingDao.observeGenreDistribution(),
        ) { streakDays, summary, heatmapRows, genreRows ->
            val weekly = mapWeeklyPoints(heatmapRows.takeLast(7))
            val heatmap = mapHeatmapCells(heatmapRows)
            val genres = mapGenreSlices(genreRows)

            DashboardSnapshot(
                currentStreakDays = streakDays.coerceAtLeast(0),
                totalHoursConsumed = summary.totalMinutes.toFloat() / 60f,
                totalUnitsLogged = summary.totalUnitsLogged,
                completedTitlesCount = summary.completedTitles,
                weeklyActivity = weekly,
                heatmapCells = heatmap,
                genreSlices = genres,
            )
        }.flowOn(defaultDispatcher)

    private fun mapWeeklyPoints(rows: List<DailyActivityRow>): ImmutableList<WeeklyActivityPoint> =
        rows.map { row ->
            val label = runCatching {
                LocalDate.parse(row.dateString)
                    .dayOfWeek
                    .getDisplayName(TextStyle.SHORT, Locale.US)
                    .take(2)
            }.getOrDefault(row.dateString.takeLast(2))

            WeeklyActivityPoint(
                dateString = row.dateString,
                dayLabel = label,
                totalUnits = row.totalUnits,
                totalMinutes = row.totalMinutes,
                logCount = row.logCount,
            )
        }.toImmutableList()

    private fun mapHeatmapCells(rows: List<DailyActivityRow>): ImmutableList<HeatmapDayCell> {
        val maxUnits = rows.maxOfOrNull { it.totalUnits }?.coerceAtLeast(1) ?: 1
        return rows.mapIndexed { index, row ->
            val intensity = when {
                row.totalUnits <= 0 -> HeatmapIntensity.NONE
                row.totalUnits >= maxUnits && maxUnits >= 4 -> HeatmapIntensity.PEAK
                row.totalUnits >= (maxUnits * 0.66f) -> HeatmapIntensity.HIGH
                row.totalUnits >= (maxUnits * 0.33f) -> HeatmapIntensity.MEDIUM
                else -> HeatmapIntensity.LOW
            }
            HeatmapDayCell(
                dateString = row.dateString,
                weekColumn = index / 7,
                dayOfWeekRow = index % 7,
                totalUnits = row.totalUnits,
                totalMinutes = row.totalMinutes,
                intensity = intensity,
            )
        }.toImmutableList()
    }

    private fun mapGenreSlices(rows: List<GenreStatRow>): ImmutableList<GenreSliceUi> {
        if (rows.isEmpty()) return emptyList<GenreSliceUi>().toImmutableList()
        val topRows = rows.take(6)
        val totalMetric = topRows.sumOf { row ->
            if (row.totalMinutes > 0) row.totalMinutes else row.mediaCount * 10
        }.coerceAtLeast(1)

        return topRows.mapIndexed { idx, row ->
            val weight = if (row.totalMinutes > 0) row.totalMinutes else row.mediaCount * 10
            GenreSliceUi(
                index = idx,
                genre = row.genre,
                mediaCount = row.mediaCount,
                loggedUnits = row.loggedUnits,
                totalMinutes = row.totalMinutes,
                fraction = (weight.toFloat() / totalMetric.toFloat()).coerceIn(0f, 1f),
                colorArgb = GENRE_PALETTE_ARGB[idx % GENRE_PALETTE_ARGB.size],
            )
        }.toImmutableList()
    }

    private companion object {
        val GENRE_PALETTE_ARGB = longArrayOf(
            0xFFDEC078L, // Brushed Brass
            0xFFB3B9C4L, // Silver Mist
            0xFF54BE8DL, // Muted Emerald
            0xFF8B9AB3L, // Slate Blue
            0xFFC49E5AL, // Antique Ochre
            0xFFDF6B77L, // Rose Crimson
        )
    }
}
