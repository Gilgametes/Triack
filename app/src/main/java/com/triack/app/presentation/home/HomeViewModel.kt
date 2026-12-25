package com.triack.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.repository.HomeDiscoveryRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.security.SecureKeyStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeDiscoveryRepository: HomeDiscoveryRepository,
    private val mediaTrackingRepository: MediaTrackingRepository,
    private val userPreferencesStore: UserPreferencesStore,
    private val secureKeyStore: SecureKeyStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<HomeEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<HomeEffect> = _effects.asSharedFlow()

    private var activeLoadJob: Job? = null
    private var loadMoreJob: Job? = null

    init {
        viewModelScope.launch {
            userPreferencesStore.awaitInitialized()
            secureKeyStore.awaitInitialized()
            val savedCategory = userPreferencesStore.preferencesFlow.value.selectedHomeCategory
            _uiState.update { it.copy(selectedCategory = savedCategory) }
            loadCategory(savedCategory, forceRefresh = false)
        }

        mediaTrackingRepository.observeTrackedLibrary()
            .map { bundles -> bundles.map { it.media.id }.toImmutableSet() }
            .onEach { ids ->
                _uiState.update { it.copy(importedMediaIds = ids) }
            }
            .launchIn(viewModelScope)

        secureKeyStore.credentialsFlow
            .drop(1)
            .distinctUntilChanged()
            .onEach {
                val category = _uiState.value.selectedCategory
                if (_uiState.value.missingCredential != null) {
                    loadCategory(category, forceRefresh = true)
                }
            }
            .launchIn(viewModelScope)
    }

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.SelectCategory -> {
                if (intent.category == _uiState.value.selectedCategory && !_uiState.value.isLoading) return
                _uiState.update {
                    it.copy(
                        selectedCategory = intent.category,
                        isLoading = true,
                        catalogPage = 1,
                        isLoadingMore = false,
                        hasMoreCatalog = true,
                        loadMoreError = null,
                        errorMessage = null,
                        missingCredential = null,
                    )
                }
                viewModelScope.launch {
                    userPreferencesStore.setSelectedHomeCategory(intent.category)
                }
                loadCategory(intent.category, forceRefresh = false)
            }

            is HomeIntent.RefreshFeed -> {
                loadCategory(_uiState.value.selectedCategory, forceRefresh = true)
            }

            is HomeIntent.LoadNextPage -> handleLoadNextPage()
            is HomeIntent.QuickTrackItem -> handleQuickTrack(intent.item)
            is HomeIntent.OpenItemDetail -> handleOpenDetail(intent.item)
            is HomeIntent.OpenVaultSettings -> {
                viewModelScope.launch {
                    _effects.emit(HomeEffect.NavigateToVaultSettings)
                }
            }
        }
    }

    private fun loadCategory(category: HomeDiscoveryCategory, forceRefresh: Boolean) {
        activeLoadJob?.cancel()
        loadMoreJob?.cancel()
        activeLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    catalogPage = 1,
                    isLoadingMore = false,
                    hasMoreCatalog = true,
                    loadMoreError = null,
                    errorMessage = null,
                    missingCredential = null,
                )
            }
            runSuspendCatching {
                homeDiscoveryRepository.loadDiscoveryFeed(
                    category = category,
                    forceRefresh = forceRefresh,
                )
            }.onSuccess { feed ->
                if (_uiState.value.selectedCategory != category) return@onSuccess
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        topTenHero = feed.topTenHero,
                        trendingNow = feed.trendingNow,
                        popularGrid = feed.popularGrid,
                        catalogPage = 1,
                        isLoadingMore = false,
                        hasMoreCatalog = feed.hasMoreCatalog,
                        loadMoreError = null,
                        missingCredential = feed.missingCredential,
                        errorMessage = feed.errorMessage,
                    )
                }
            }.onFailure { err ->
                if (_uiState.value.selectedCategory != category) return@onFailure
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        topTenHero = persistentListOf(),
                        trendingNow = persistentListOf(),
                        popularGrid = persistentListOf(),
                        hasMoreCatalog = false,
                        errorMessage = err.message ?: "Unable to load discovery feed",
                    )
                }
            }
        }
    }

    private fun handleLoadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMoreCatalog || current.missingCredential != null) {
            return
        }
        val activeCategory = current.selectedCategory
        val nextPage = current.catalogPage + 1
        loadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            homeDiscoveryRepository.loadCatalogPage(
                category = activeCategory,
                page = nextPage,
            ).onSuccess { resultPage ->
                val snapshot = _uiState.value
                if (snapshot.selectedCategory != activeCategory) return@onSuccess
                val seenIds = snapshot.popularGrid.mapTo(HashSet()) { it.id }
                val seenTitleKeys = snapshot.popularGrid.mapTo(HashSet()) {
                    "${it.mediaType.name}:${MediaNormalizer.normalizeTitleKey(it.title)}"
                }
                val newItems = resultPage.items.filter { candidate ->
                    val titleKey = "${candidate.mediaType.name}:${MediaNormalizer.normalizeTitleKey(candidate.title)}"
                    candidate.id !in seenIds && titleKey !in seenTitleKeys
                }
                val combined = (snapshot.popularGrid + newItems).toImmutableList()
                _uiState.update {
                    it.copy(
                        popularGrid = combined,
                        catalogPage = nextPage,
                        isLoadingMore = false,
                        hasMoreCatalog = resultPage.hasMore && resultPage.items.isNotEmpty(),
                        loadMoreError = null,
                    )
                }
            }.onFailure { err ->
                if (_uiState.value.selectedCategory != activeCategory) return@onFailure
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        loadMoreError = err.message ?: "Could not load more titles",
                    )
                }
            }
        }
    }

    private fun handleQuickTrack(item: UnifiedSearchResult) {
        val alreadyTracked = item.id in _uiState.value.importedMediaIds
        if (alreadyTracked) {
            handleOpenDetail(item)
            return
        }
        viewModelScope.launch {
            runSuspendCatching {
                mediaTrackingRepository.saveOrImportMedia(
                    media = item.toMediaItem(),
                    initialState = TrackingState.PLANNING,
                )
            }.onSuccess {
                _effects.emit(HomeEffect.ShowMessage("Added ${item.title} to Library"))
            }.onFailure { err ->
                _effects.emit(HomeEffect.ShowMessage(err.message ?: "Unable to add title", isError = true))
            }
        }
    }

    private fun handleOpenDetail(item: UnifiedSearchResult) {
        viewModelScope.launch {
            runSuspendCatching {
                mediaTrackingRepository.saveOrImportMedia(
                    media = item.toMediaItem(),
                    initialState = TrackingState.PLANNING,
                )
            }.onSuccess { saved ->
                _effects.emit(HomeEffect.NavigateToMediaDetail(saved.id))
            }.onFailure { err ->
                _effects.emit(HomeEffect.ShowMessage(err.message ?: "Unable to open title", isError = true))
            }
        }
    }
}
