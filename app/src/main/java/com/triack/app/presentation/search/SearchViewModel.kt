package com.triack.app.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.UnifiedSearchBundle
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: UnifiedSearchRepository,
    private val mediaTrackingRepository: MediaTrackingRepository,
    secureKeyStore: SecureKeyStore,
) : ViewModel() {

    private data class SearchTrigger(
        val query: String,
        val immediate: Boolean = false,
        val forceRefresh: Boolean = false,
    )

    private val queryTriggerChannel = Channel<SearchTrigger>(capacity = Channel.BUFFERED)

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SearchEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SearchEffect> = _effects.asSharedFlow()

    init {
        secureKeyStore.credentialsFlow
            .onEach { creds ->
                _uiState.update { current ->
                    current.copy(
                        credentials = creds,
                        missingCategoryPrompt = resolveMissingCredentialPrompt(
                            category = current.selectedCategory,
                            credentials = creds,
                            filteredResults = current.visibleResults,
                        ),
                    )
                }
            }
            .launchIn(viewModelScope)

        mediaTrackingRepository.observeTrackedLibrary()
            .map { items -> items.map { it.media.id }.toImmutableSet() }
            .onEach { ids ->
                _uiState.update { it.copy(importedMediaIds = ids) }
            }
            .launchIn(viewModelScope)

        queryTriggerChannel
            .receiveAsFlow()
            .debounce { trigger -> if (trigger.immediate) 0L else 360L }
            .map { trigger -> trigger.copy(query = trigger.query.trim()) }
            .distinctUntilChanged { old, new ->
                !new.forceRefresh && old.query == new.query
            }
            .flatMapLatest { trigger ->
                if (trigger.query.length < 2) {
                    _uiState.update { current ->
                        current.copy(
                            isSearching = false,
                            allResults = persistentListOf(),
                            visibleResults = persistentListOf(),
                            missingCategoryPrompt = resolveMissingCredentialPrompt(
                                category = current.selectedCategory,
                                credentials = current.credentials,
                                filteredResults = emptyList(),
                            ),
                        )
                    }
                    flowOf(null)
                } else {
                    _uiState.update { it.copy(isSearching = true) }
                    searchRepository.searchAllSources(trigger.query)
                }
            }
            .onEach { bundle ->
                if (bundle != null) {
                    val unified = extractUnifiedResults(bundle)
                    _uiState.update { current ->
                        val filtered = filterByCategory(unified, current.selectedCategory)
                        current.copy(
                            isSearching = false,
                            allResults = unified,
                            visibleResults = filtered,
                            missingCategoryPrompt = resolveMissingCredentialPrompt(
                                category = current.selectedCategory,
                                credentials = current.credentials,
                                filteredResults = filtered,
                            ),
                        )
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.QueryChanged -> {
                _uiState.update { it.copy(query = intent.query) }
                queryTriggerChannel.trySend(SearchTrigger(query = intent.query))
            }

            is SearchIntent.SubmitSearch -> {
                val trimmed = _uiState.value.query.trim()
                if (trimmed.length >= 2) {
                    queryTriggerChannel.trySend(
                        SearchTrigger(query = trimmed, immediate = true, forceRefresh = true),
                    )
                }
            }

            is SearchIntent.ClearQuery -> {
                _uiState.update { current ->
                    current.copy(
                        query = "",
                        isSearching = false,
                        allResults = persistentListOf(),
                        visibleResults = persistentListOf(),
                        missingCategoryPrompt = resolveMissingCredentialPrompt(
                            category = current.selectedCategory,
                            credentials = current.credentials,
                            filteredResults = emptyList(),
                        ),
                    )
                }
                queryTriggerChannel.trySend(SearchTrigger(query = "", immediate = true))
            }

            is SearchIntent.SelectCategory -> {
                _uiState.update { current ->
                    val next = if (current.selectedCategory == intent.category && intent.category != SearchMediaCategory.ALL) {
                        SearchMediaCategory.ALL
                    } else {
                        intent.category
                    }
                    val filtered = filterByCategory(current.allResults, next)
                    current.copy(
                        selectedCategory = next,
                        visibleResults = filtered,
                        missingCategoryPrompt = resolveMissingCredentialPrompt(
                            category = next,
                            credentials = current.credentials,
                            filteredResults = filtered,
                        ),
                    )
                }
            }

            is SearchIntent.ImportAndOpenMedia -> handleImportAndOpen(intent.result)
            is SearchIntent.OpenVaultSettings -> {
                viewModelScope.launch {
                    _effects.emit(SearchEffect.NavigateToVaultSettings)
                }
            }
        }
    }

    private fun handleImportAndOpen(result: UnifiedSearchResult) {
        viewModelScope.launch {
            runSuspendCatching {
                searchRepository.importSearchResult(result)
            }.onSuccess { imported ->
                _effects.emit(SearchEffect.NavigateToMediaDetail(imported.id))
            }.onFailure { err ->
                _effects.emit(
                    SearchEffect.ShowMessage(
                        err.message ?: "Unable to add title to library",
                        isError = true,
                    ),
                )
            }
        }
    }

    private fun extractUnifiedResults(bundle: UnifiedSearchBundle): ImmutableList<UnifiedSearchResult> =
        if (bundle.unifiedResults.isNotEmpty() || bundle.sections.isEmpty()) {
            bundle.unifiedResults
        } else {
            MediaNormalizer.deduplicateAndRank(
                query = bundle.query,
                candidates = bundle.sections.flatMap { it.results },
            )
        }

    private fun filterByCategory(
        results: ImmutableList<UnifiedSearchResult>,
        category: SearchMediaCategory,
    ): ImmutableList<UnifiedSearchResult> =
        if (category == SearchMediaCategory.ALL) {
            results
        } else {
            results.filter { category.matches(it.mediaType) }.toImmutableList()
        }

    private fun resolveMissingCredentialPrompt(
        category: SearchMediaCategory,
        credentials: ApiCredentialsSnapshot,
        filteredResults: List<UnifiedSearchResult>,
    ): MissingCategoryCredential? {
        if (category == SearchMediaCategory.ALL || filteredResults.isNotEmpty()) return null
        return when (category) {
            SearchMediaCategory.MOVIES, SearchMediaCategory.TV ->
                if (!credentials.hasTmdbKey) MissingCategoryCredential.TMDB else null
            SearchMediaCategory.COMICS ->
                if (!credentials.hasMetronCredentials) MissingCategoryCredential.METRON else null
            else -> null
        }
    }
}
