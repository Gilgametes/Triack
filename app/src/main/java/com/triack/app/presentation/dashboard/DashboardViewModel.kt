package com.triack.app.presentation.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.di.DefaultDispatcher
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.Year
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DashboardViewModel @Inject constructor(
    analyticsRepository: DashboardAnalyticsRepository,
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val userPreferencesStore: UserPreferencesStore,
    private val cloudSyncRepository: CloudSyncRepository,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<DashboardEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<DashboardEffect> = _effects.asSharedFlow()

    private data class ProfileDerivedBundle(
        val snapshot: com.triack.app.domain.model.DashboardSnapshot,
        val prefs: com.triack.app.domain.preferences.UserPreferencesSnapshot,
        val favorites: ImmutableList<com.triack.app.domain.model.MediaDetailBundle>,
        val candidates: ImmutableList<com.triack.app.domain.model.MediaDetailBundle>,
        val completedThisYear: Int,
        val syncStatus: CloudSyncStatus,
    )

    init {
        viewModelScope.launch {
            userPreferencesStore.awaitInitialized()
        }

        val currentYear = Year.now().value
        val zone = ZoneId.systemDefault()

        combine(
            analyticsRepository.observeDashboardSnapshot(),
            mediaTrackingRepository.observeTrackedLibrary(),
            userPreferencesStore.preferencesFlow,
            cloudSyncRepository.syncStatusFlow,
        ) { snapshot, library, prefs, syncStatus ->
            val byId = library.associateBy { it.media.id }
            val favorites = prefs.favoriteMediaIds
                .mapNotNull { byId[it] }
                .take(4)
                .toImmutableList()

            val completedThisYear = library.count { bundle ->
                val isCompleted = bundle.status.state == TrackingState.COMPLETED || bundle.status.rewatchCount > 0
                if (!isCompleted) {
                    false
                } else {
                    val ts = bundle.status.completedAtEpochMillis ?: bundle.status.lastInteractedAtEpochMillis
                    if (ts <= 0L) {
                        true
                    } else {
                        Instant.ofEpochMilli(ts).atZone(zone).year == currentYear
                    }
                }
            }

            ProfileDerivedBundle(
                snapshot = snapshot,
                prefs = prefs,
                favorites = favorites,
                candidates = library,
                completedThisYear = completedThisYear,
                syncStatus = syncStatus,
            )
        }
            .flowOn(defaultDispatcher)
            .onEach { derived ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        snapshot = derived.snapshot,
                        preferences = derived.prefs,
                        favoriteBundles = derived.favorites,
                        libraryCandidates = derived.candidates,
                        completedThisYear = derived.completedThisYear,
                        syncStatus = derived.syncStatus,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun onIntent(intent: DashboardIntent) {
        when (intent) {
            is DashboardIntent.SelectGenreSlice -> {
                _uiState.update { current ->
                    val next = if (current.selectedGenreIndex == intent.index) null else intent.index
                    current.copy(selectedGenreIndex = next)
                }
            }

            is DashboardIntent.SelectHeatmapCell -> {
                _uiState.update { current ->
                    val next = if (current.selectedHeatmapCell?.dateString == intent.cell?.dateString) {
                        null
                    } else {
                        intent.cell
                    }
                    current.copy(selectedHeatmapCell = next)
                }
            }

            is DashboardIntent.SelectWeeklyDay -> {
                _uiState.update { current ->
                    val next = if (current.selectedWeeklyDayIndex == intent.index) null else intent.index
                    current.copy(selectedWeeklyDayIndex = next)
                }
            }

            is DashboardIntent.LoadShowcaseData -> {
                viewModelScope.launch {
                    mediaTrackingRepository.seedShowcaseLibraryIfEmpty()
                }
            }

            is DashboardIntent.OpenEditProfile -> _uiState.update { it.copy(isEditProfileOpen = true) }
            is DashboardIntent.CloseEditProfile -> _uiState.update { it.copy(isEditProfileOpen = false) }
            is DashboardIntent.SaveProfile -> {
                viewModelScope.launch {
                    val normalizedName = intent.displayName.trim().ifEmpty { "Reader" }
                    val normalizedHandle = intent.handle.trim().let { h ->
                        when {
                            h.isEmpty() -> "@triack"
                            h.startsWith("@") -> h
                            else -> "@$h"
                        }
                    }
                    userPreferencesStore.updateProfile(
                        displayName = normalizedName,
                        handle = normalizedHandle,
                        bio = intent.bio.trim(),
                        avatarUrl = intent.avatarUrl?.trim()?.takeIf { it.isNotEmpty() },
                    )
                    _uiState.update { it.copy(isEditProfileOpen = false) }
                    _effects.emit(DashboardEffect.ShowMessage("Profile updated"))
                }
            }

            is DashboardIntent.OpenFavoritePicker -> _uiState.update { it.copy(isFavoritePickerOpen = true) }
            is DashboardIntent.CloseFavoritePicker -> _uiState.update { it.copy(isFavoritePickerOpen = false) }
            is DashboardIntent.ToggleFavoriteMedia -> {
                viewModelScope.launch {
                    val current = _uiState.value.preferences.favoriteMediaIds.toMutableList()
                    if (intent.mediaId in current) {
                        current.remove(intent.mediaId)
                    } else {
                        if (current.size >= 4) {
                            _effects.emit(DashboardEffect.ShowMessage("Remove one favorite before pinning a 5th"))
                            return@launch
                        }
                        current.add(intent.mediaId)
                    }
                    userPreferencesStore.setFavoriteMediaIds(current)
                }
            }

            is DashboardIntent.OpenGoalDialog -> _uiState.update { it.copy(isGoalDialogOpen = true) }
            is DashboardIntent.CloseGoalDialog -> _uiState.update { it.copy(isGoalDialogOpen = false) }
            is DashboardIntent.SaveYearlyGoal -> {
                viewModelScope.launch {
                    userPreferencesStore.setYearlyGoalTarget(intent.target)
                    _uiState.update { it.copy(isGoalDialogOpen = false) }
                    _effects.emit(DashboardEffect.ShowMessage("Yearly goal updated to ${intent.target}"))
                }
            }

            is DashboardIntent.RequestGoogleSignIn -> {
                viewModelScope.launch {
                    _effects.emit(DashboardEffect.LaunchGoogleSignIn)
                }
            }

            is DashboardIntent.SyncNow -> {
                viewModelScope.launch {
                    cloudSyncRepository.syncNow()
                        .onSuccess {
                            _effects.emit(DashboardEffect.ShowMessage("Synced to Google Drive"))
                        }
                        .onFailure { err ->
                            _effects.emit(DashboardEffect.ShowMessage(err.message ?: "Sync failed"))
                        }
                }
            }
        }
    }

    fun launchGoogleSignIn(context: Context) {
        viewModelScope.launch {
            when (val res = cloudSyncRepository.launchGoogleSignIn(context)) {
                is GoogleAuthLaunchResult.Launched -> Unit
                is GoogleAuthLaunchResult.MissingClientId -> {
                    _effects.emit(
                        DashboardEffect.ShowMessage("Add GOOGLE_CLIENT_ID in Settings → Account & Sync (see SYNC_SETUP.md)"),
                    )
                    _effects.emit(DashboardEffect.NavigateToSyncSettings)
                }
                is GoogleAuthLaunchResult.Failed -> {
                    _effects.emit(DashboardEffect.ShowMessage(res.message))
                }
            }
        }
    }
}
