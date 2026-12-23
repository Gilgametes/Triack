package com.triack.app.presentation.dashboard

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.DashboardSnapshot
import com.triack.app.domain.model.GenreSliceUi
import com.triack.app.domain.model.HeatmapDayCell
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import com.triack.app.domain.sync.CloudSyncStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val snapshot: DashboardSnapshot = DashboardSnapshot(),
    val preferences: UserPreferencesSnapshot = UserPreferencesSnapshot(),
    val favoriteBundles: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val libraryCandidates: ImmutableList<MediaDetailBundle> = persistentListOf(),
    val completedThisYear: Int = 0,
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LocalOnly,
    val isEditProfileOpen: Boolean = false,
    val isFavoritePickerOpen: Boolean = false,
    val isGoalDialogOpen: Boolean = false,
    val selectedGenreIndex: Int? = null,
    val selectedHeatmapCell: HeatmapDayCell? = null,
    val selectedWeeklyDayIndex: Int? = null,
) {
    val activeGenreSlice: GenreSliceUi?
        get() = selectedGenreIndex?.let { idx ->
            snapshot.genreSlices.firstOrNull { it.index == idx }
        } ?: snapshot.genreSlices.firstOrNull()
}

sealed interface DashboardIntent {
    data class SelectGenreSlice(val index: Int?) : DashboardIntent
    data class SelectHeatmapCell(val cell: HeatmapDayCell?) : DashboardIntent
    data class SelectWeeklyDay(val index: Int?) : DashboardIntent
    data object LoadShowcaseData : DashboardIntent
    data object OpenEditProfile : DashboardIntent
    data object CloseEditProfile : DashboardIntent
    data class SaveProfile(
        val displayName: String,
        val handle: String,
        val bio: String,
        val avatarUrl: String?,
    ) : DashboardIntent

    data object OpenFavoritePicker : DashboardIntent
    data object CloseFavoritePicker : DashboardIntent
    data class ToggleFavoriteMedia(val mediaId: String) : DashboardIntent
    data object OpenGoalDialog : DashboardIntent
    data object CloseGoalDialog : DashboardIntent
    data class SaveYearlyGoal(val target: Int) : DashboardIntent
    data object RequestGoogleSignIn : DashboardIntent
    data object SyncNow : DashboardIntent
}

sealed interface DashboardEffect {
    data object LaunchGoogleSignIn : DashboardEffect
    data object NavigateToSyncSettings : DashboardEffect
    data class ShowMessage(val message: String) : DashboardEffect
}
