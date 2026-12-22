package com.triack.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DashboardViewModel @Inject constructor(
    analyticsRepository: DashboardAnalyticsRepository,
    private val mediaTrackingRepository: MediaTrackingRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        analyticsRepository.observeDashboardSnapshot()
            .onEach { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        snapshot = snapshot,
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

            is DashboardIntent.LoadShowcaseData -> {
                viewModelScope.launch {
                    mediaTrackingRepository.seedShowcaseLibraryIfEmpty()
                }
            }
        }
    }
}
