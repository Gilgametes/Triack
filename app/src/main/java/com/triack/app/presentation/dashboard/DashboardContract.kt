package com.triack.app.presentation.dashboard

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.DashboardSnapshot
import com.triack.app.domain.model.GenreSliceUi
import com.triack.app.domain.model.HeatmapDayCell

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val snapshot: DashboardSnapshot = DashboardSnapshot(),
    val selectedGenreIndex: Int? = null,
    val selectedHeatmapCell: HeatmapDayCell? = null,
) {
    val activeGenreSlice: GenreSliceUi?
        get() = selectedGenreIndex?.let { idx ->
            snapshot.genreSlices.firstOrNull { it.index == idx }
        } ?: snapshot.genreSlices.firstOrNull()
}

sealed interface DashboardIntent {
    data class SelectGenreSlice(val index: Int?) : DashboardIntent
    data class SelectHeatmapCell(val cell: HeatmapDayCell?) : DashboardIntent
    data object LoadShowcaseData : DashboardIntent
}
