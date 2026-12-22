package com.triack.app.presentation.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.SourceSearchSection
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.domain.repository.MediaTrackingRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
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
    private val secureKeyStore: SecureKeyStore,
    private val aniListOAuthManager: AniListOAuthManager,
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
                _uiState.update { state ->
                    val resolvedAuth = when {
                        state.aniListAuthState is AniListAuthState.Validating -> state.aniListAuthState
                        state.aniListAuthState is AniListAuthState.Connected && creds.hasAniListToken ->
                            state.aniListAuthState
                        creds.hasAniListToken -> AniListAuthState.Connected(viewer = null)
                        else -> AniListAuthState.Disconnected
                    }
                    state.copy(
                        credentials = creds,
                        aniListAuthState = resolvedAuth,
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

        aniListOAuthManager.observeAuthCallbacks()
            .onEach { authState ->
                _uiState.update { it.copy(aniListAuthState = authState) }
                when (authState) {
                    is AniListAuthState.Connected -> {
                        val user = authState.viewer?.username ?: "AniList account"
                        _effects.emit(SearchEffect.ShowMessage("Connected $user"))
                    }
                    is AniListAuthState.Error -> {
                        _effects.emit(SearchEffect.ShowMessage(authState.message, isError = true))
                    }
                    else -> Unit
                }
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
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            sections = persistentListOf(),
                            visibleSections = persistentListOf(),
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
                    _uiState.update { current ->
                        current.copy(
                            isSearching = false,
                            sections = bundle.sections,
                            visibleSections = filterVisibleSections(
                                sections = bundle.sections,
                                filter = current.selectedSourceFilter,
                            ),
                        )
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    fun launchCustomTabsAuth(context: Context, clientId: String) {
        aniListOAuthManager.launchCustomTabsAuth(context, clientId)
            .onFailure { err ->
                viewModelScope.launch {
                    _effects.emit(
                        SearchEffect.ShowMessage(
                            err.message ?: "Unable to launch Custom Tabs",
                            isError = true,
                        ),
                    )
                }
            }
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
                _uiState.update {
                    it.copy(
                        query = "",
                        isSearching = false,
                        sections = persistentListOf(),
                        visibleSections = persistentListOf(),
                    )
                }
                queryTriggerChannel.trySend(SearchTrigger(query = "", immediate = true))
            }

            is SearchIntent.SelectSourceFilter -> {
                _uiState.update { current ->
                    val next = if (current.selectedSourceFilter == intent.source) null else intent.source
                    current.copy(
                        selectedSourceFilter = next,
                        visibleSections = filterVisibleSections(current.sections, next),
                    )
                }
            }

            is SearchIntent.ImportAndOpenMedia -> handleImportAndOpen(intent.result)
            is SearchIntent.OpenVaultSheet -> _uiState.update { it.copy(isVaultSheetOpen = true) }
            is SearchIntent.CloseVaultSheet -> _uiState.update { it.copy(isVaultSheetOpen = false) }
            is SearchIntent.SaveTmdbKey -> saveCredential(VaultKey.TMDB_API_KEY, intent.key, "TMDB key saved")
            is SearchIntent.SaveMetronCredentials -> handleSaveMetron(intent.username, intent.password)
            is SearchIntent.LaunchAniListOAuth -> handleLaunchAniListOAuth(intent.clientId)
            is SearchIntent.ValidateManualAniListToken -> handleValidateManualToken(intent.token)
            is SearchIntent.DisconnectAniList -> handleDisconnectAniList()
            is SearchIntent.ClearVaultKeys -> handleClearVault()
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

    private fun saveCredential(key: VaultKey, rawValue: String, confirmationMessage: String) {
        viewModelScope.launch {
            secureKeyStore.saveCredential(key, rawValue)
            _effects.emit(SearchEffect.ShowMessage(confirmationMessage))
            refreshActiveQueryIfAny()
        }
    }

    private fun handleSaveMetron(username: String, password: String) {
        viewModelScope.launch {
            secureKeyStore.saveCredential(VaultKey.METRON_USERNAME, username)
            secureKeyStore.saveCredential(VaultKey.METRON_PASSWORD, password)
            _effects.emit(SearchEffect.ShowMessage("Metron credentials saved to Vault"))
            refreshActiveQueryIfAny()
        }
    }

    private fun handleLaunchAniListOAuth(clientId: String) {
        val clean = clientId.trim()
        if (clean.isEmpty()) {
            viewModelScope.launch {
                _effects.emit(SearchEffect.ShowMessage("Enter your AniList Client ID first", isError = true))
            }
            return
        }
        viewModelScope.launch {
            secureKeyStore.saveCredential(VaultKey.ANILIST_CLIENT_ID, clean)
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            _effects.emit(SearchEffect.LaunchAniListCustomTabs(clean))
        }
    }

    private fun handleValidateManualToken(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            val resultState = aniListOAuthManager.validateAndPersistToken(token)
            _uiState.update { it.copy(aniListAuthState = resultState) }
            when (resultState) {
                is AniListAuthState.Connected -> {
                    _effects.emit(
                        SearchEffect.ShowMessage(
                            "AniList linked as ${resultState.viewer?.username ?: "member"}",
                        ),
                    )
                    refreshActiveQueryIfAny()
                }
                is AniListAuthState.Error -> {
                    _effects.emit(SearchEffect.ShowMessage(resultState.message, isError = true))
                }
                else -> Unit
            }
        }
    }

    private fun handleDisconnectAniList() {
        viewModelScope.launch {
            secureKeyStore.removeCredential(VaultKey.ANILIST_ACCESS_TOKEN)
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Disconnected) }
            _effects.emit(SearchEffect.ShowMessage("AniList session removed"))
        }
    }

    private fun handleClearVault() {
        viewModelScope.launch {
            secureKeyStore.clearAll()
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Disconnected) }
            _effects.emit(SearchEffect.ShowMessage("Cleared Crypto Vault keys"))
        }
    }

    private fun refreshActiveQueryIfAny() {
        val currentQuery = _uiState.value.query.trim()
        if (currentQuery.length >= 2) {
            queryTriggerChannel.trySend(
                SearchTrigger(query = currentQuery, immediate = true, forceRefresh = true),
            )
        }
    }

    private fun filterVisibleSections(
        sections: ImmutableList<SourceSearchSection>,
        filter: MediaSource?,
    ): ImmutableList<SourceSearchSection> =
        filter?.let { target ->
            sections.filter { it.source == target }.toImmutableList()
        } ?: sections
}
