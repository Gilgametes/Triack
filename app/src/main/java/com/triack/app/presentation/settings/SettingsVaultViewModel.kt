package com.triack.app.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
sealed interface KeyVerificationState {
    data object Testing : KeyVerificationState
    data class Verified(val message: String) : KeyVerificationState
    data class Failed(val message: String) : KeyVerificationState
}

@Immutable
data class SettingsVaultUiState(
    val credentials: ApiCredentialsSnapshot = ApiCredentialsSnapshot(),
    val aniListAuthState: AniListAuthState = AniListAuthState.Disconnected,
    val preferences: UserPreferencesSnapshot = UserPreferencesSnapshot(),
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LocalOnly,
    val configuredGoogleClientId: String = "",
    val keyTestVerdicts: ImmutableMap<VaultKey, KeyVerificationState> = persistentMapOf(),
)

sealed interface SettingsVaultIntent {
    data class SetThemeMode(val themeMode: AppThemeMode) : SettingsVaultIntent
    data class SetDefaultHomeCategory(val category: HomeDiscoveryCategory) : SettingsVaultIntent
    data class SetLibraryLayoutMode(val layoutMode: LibraryLayoutMode) : SettingsVaultIntent

    data class SaveGoogleClientId(val clientId: String) : SettingsVaultIntent
    data object LaunchGoogleSignIn : SettingsVaultIntent
    data object SyncNow : SettingsVaultIntent
    data object SignOutGoogle : SettingsVaultIntent
    data class ToggleIncludeKeysInSync(val enabled: Boolean) : SettingsVaultIntent
    data object RequestExportJson : SettingsVaultIntent
    data object RequestImportJson : SettingsVaultIntent

    data class SaveTmdbKey(val key: String) : SettingsVaultIntent
    data class TestTmdbKey(val key: String) : SettingsVaultIntent
    data class SaveGoogleBooksKey(val key: String) : SettingsVaultIntent
    data class TestGoogleBooksKey(val key: String) : SettingsVaultIntent
    data class SaveMetronCredentials(val username: String, val password: String) : SettingsVaultIntent
    data class TestMetronCredentials(val username: String, val password: String) : SettingsVaultIntent
    data class LaunchAniListOAuth(val clientId: String) : SettingsVaultIntent
    data class ValidateManualAniListToken(val token: String) : SettingsVaultIntent
    data object DisconnectAniList : SettingsVaultIntent
    data object ClearVaultKeys : SettingsVaultIntent
}

sealed interface SettingsVaultEffect {
    data class LaunchAniListCustomTabs(val clientId: String) : SettingsVaultEffect
    data object LaunchGoogleSignInFlow : SettingsVaultEffect
    data object LaunchExportJsonDocument : SettingsVaultEffect
    data object LaunchImportJsonDocument : SettingsVaultEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : SettingsVaultEffect
}

@HiltViewModel
class SettingsVaultViewModel @Inject constructor(
    private val secureKeyStore: SecureKeyStore,
    private val aniListOAuthManager: AniListOAuthManager,
    private val userPreferencesStore: UserPreferencesStore,
    private val cloudSyncRepository: CloudSyncRepository,
    private val tmdbApiService: TmdbApiService,
    private val metronApiService: MetronApiService,
    private val googleBooksApiService: GoogleBooksApiService,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsVaultUiState())
    val uiState: StateFlow<SettingsVaultUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsVaultEffect>(extraBufferCapacity = 10)
    val effects: SharedFlow<SettingsVaultEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            userPreferencesStore.awaitInitialized()
            secureKeyStore.awaitInitialized()
        }

        combine(
            secureKeyStore.credentialsFlow,
            userPreferencesStore.preferencesFlow,
            cloudSyncRepository.syncStatusFlow,
        ) { creds, prefs, sync ->
            Triple(creds, prefs, sync)
        }
            .onEach { (creds, prefs, sync) ->
                val resolvedClientId = cloudSyncRepository.resolveConfiguredGoogleClientId()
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
                        preferences = prefs,
                        syncStatus = sync,
                        configuredGoogleClientId = resolvedClientId,
                    )
                }
            }
            .launchIn(viewModelScope)

        aniListOAuthManager.observeAuthCallbacks()
            .onEach { authState ->
                _uiState.update { it.copy(aniListAuthState = authState) }
                when (authState) {
                    is AniListAuthState.Connected -> {
                        val user = authState.viewer?.username ?: "member"
                        _effects.emit(SettingsVaultEffect.ShowMessage("Connected as $user"))
                    }
                    is AniListAuthState.Error -> {
                        _effects.emit(SettingsVaultEffect.ShowMessage(authState.message, isError = true))
                    }
                    else -> Unit
                }
            }
            .launchIn(viewModelScope)
    }

    fun launchCustomTabsAuth(context: Context, clientId: String) {
        aniListOAuthManager.launchCustomTabsAuth(context, clientId)
            .onFailure { err ->
                viewModelScope.launch {
                    _effects.emit(
                        SettingsVaultEffect.ShowMessage(
                            err.message ?: "Unable to open browser login",
                            isError = true,
                        ),
                    )
                }
            }
    }

    fun launchGoogleSignIn(context: Context) {
        viewModelScope.launch {
            when (val res = cloudSyncRepository.launchGoogleSignIn(context)) {
                is GoogleAuthLaunchResult.Launched -> Unit
                is GoogleAuthLaunchResult.MissingClientId -> {
                    _effects.emit(
                        SettingsVaultEffect.ShowMessage(
                            "Paste a Google OAuth Client ID below or configure GOOGLE_CLIENT_ID (see SYNC_SETUP.md)",
                            isError = true,
                        ),
                    )
                }
                is GoogleAuthLaunchResult.Failed -> {
                    _effects.emit(SettingsVaultEffect.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    fun writeExportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runSuspendCatching {
                val includeKeys = _uiState.value.preferences.includeKeysInCloudSync
                val payload = cloudSyncRepository.exportBackupJson(includeApiKeys = includeKeys)
                withContext(ioDispatcher) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file")
                }
            }.onSuccess {
                _effects.emit(SettingsVaultEffect.ShowMessage("Backup JSON exported cleanly"))
            }.onFailure { err ->
                _effects.emit(SettingsVaultEffect.ShowMessage(err.message ?: "Export failed", isError = true))
            }
        }
    }

    fun importBackupJsonFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runSuspendCatching {
                val raw = withContext(ioDispatcher) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read backup file")
                }
                cloudSyncRepository.importBackupJson(raw).getOrThrow()
            }.onSuccess { count ->
                _effects.emit(SettingsVaultEffect.ShowMessage("Merged $count titles from backup JSON"))
            }.onFailure { err ->
                _effects.emit(SettingsVaultEffect.ShowMessage(err.message ?: "Invalid backup JSON", isError = true))
            }
        }
    }

    fun onIntent(intent: SettingsVaultIntent) {
        when (intent) {
            is SettingsVaultIntent.SetThemeMode -> {
                viewModelScope.launch { userPreferencesStore.setThemeMode(intent.themeMode) }
            }

            is SettingsVaultIntent.SetDefaultHomeCategory -> {
                viewModelScope.launch {
                    userPreferencesStore.setDefaultHomeCategory(intent.category)
                    userPreferencesStore.setSelectedHomeCategory(intent.category)
                }
            }

            is SettingsVaultIntent.SetLibraryLayoutMode -> {
                viewModelScope.launch { userPreferencesStore.setLibraryLayoutMode(intent.layoutMode) }
            }

            is SettingsVaultIntent.SaveGoogleClientId -> {
                saveCredential(VaultKey.GOOGLE_OAUTH_CLIENT_ID, intent.clientId, "Google OAuth Client ID updated")
            }

            is SettingsVaultIntent.LaunchGoogleSignIn -> {
                viewModelScope.launch { _effects.emit(SettingsVaultEffect.LaunchGoogleSignInFlow) }
            }

            is SettingsVaultIntent.SyncNow -> {
                viewModelScope.launch {
                    cloudSyncRepository.syncNow()
                        .onSuccess {
                            _effects.emit(SettingsVaultEffect.ShowMessage("Synced cleanly to Google Drive"))
                        }
                        .onFailure { err ->
                            _effects.emit(SettingsVaultEffect.ShowMessage(err.message ?: "Cloud sync failed", isError = true))
                        }
                }
            }

            is SettingsVaultIntent.SignOutGoogle -> {
                viewModelScope.launch {
                    cloudSyncRepository.signOutGoogle()
                    _effects.emit(SettingsVaultEffect.ShowMessage("Signed out of Google (local library preserved)"))
                }
            }

            is SettingsVaultIntent.ToggleIncludeKeysInSync -> {
                viewModelScope.launch { userPreferencesStore.setIncludeKeysInCloudSync(intent.enabled) }
            }

            is SettingsVaultIntent.RequestExportJson -> {
                viewModelScope.launch { _effects.emit(SettingsVaultEffect.LaunchExportJsonDocument) }
            }

            is SettingsVaultIntent.RequestImportJson -> {
                viewModelScope.launch { _effects.emit(SettingsVaultEffect.LaunchImportJsonDocument) }
            }

            is SettingsVaultIntent.SaveTmdbKey ->
                saveCredential(VaultKey.TMDB_API_KEY, intent.key, "TMDB key saved")
            is SettingsVaultIntent.TestTmdbKey ->
                handleTestTmdb(intent.key)
            is SettingsVaultIntent.SaveGoogleBooksKey ->
                saveCredential(VaultKey.GOOGLE_BOOKS_API_KEY, intent.key, "Google Books key saved")
            is SettingsVaultIntent.TestGoogleBooksKey ->
                handleTestGoogleBooks(intent.key)
            is SettingsVaultIntent.SaveMetronCredentials ->
                handleSaveMetron(intent.username, intent.password)
            is SettingsVaultIntent.TestMetronCredentials ->
                handleTestMetron(intent.username, intent.password)
            is SettingsVaultIntent.LaunchAniListOAuth ->
                handleLaunchAniListOAuth(intent.clientId)
            is SettingsVaultIntent.ValidateManualAniListToken ->
                handleValidateManualToken(intent.token)
            is SettingsVaultIntent.DisconnectAniList ->
                handleDisconnectAniList()
            is SettingsVaultIntent.ClearVaultKeys ->
                handleClearVault()
        }
    }

    private fun saveCredential(key: VaultKey, rawValue: String, confirmationMessage: String) {
        viewModelScope.launch {
            secureKeyStore.saveCredential(key, rawValue)
            _effects.emit(SettingsVaultEffect.ShowMessage(confirmationMessage))
        }
    }

    private fun setKeyVerdict(key: VaultKey, verdict: KeyVerificationState) {
        _uiState.update { state ->
            state.copy(
                keyTestVerdicts = state.keyTestVerdicts.toMutableMap().apply {
                    put(key, verdict)
                }.toPersistentMap(),
            )
        }
    }

    private fun handleTestTmdb(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Failed("Enter a TMDB key first"))
            return
        }
        viewModelScope.launch {
            setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Testing)
            secureKeyStore.saveCredential(VaultKey.TMDB_API_KEY, clean)
            runSuspendCatching {
                withContext(ioDispatcher) {
                    tmdbApiService.getPopularMovies(page = 1)
                }
            }.onSuccess {
                setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Verified("TMDB connection verified"))
            }.onFailure { err ->
                setKeyVerdict(
                    VaultKey.TMDB_API_KEY,
                    KeyVerificationState.Failed(err.message ?: "TMDB verification failed"),
                )
            }
        }
    }

    private fun handleTestMetron(username: String, password: String) {
        val userClean = username.trim()
        val passClean = password.trim()
        if (userClean.isEmpty() || passClean.isEmpty()) {
            setKeyVerdict(VaultKey.METRON_USERNAME, KeyVerificationState.Failed("Enter username and password"))
            return
        }
        viewModelScope.launch {
            setKeyVerdict(VaultKey.METRON_USERNAME, KeyVerificationState.Testing)
            secureKeyStore.saveCredential(VaultKey.METRON_USERNAME, userClean)
            secureKeyStore.saveCredential(VaultKey.METRON_PASSWORD, passClean)
            runSuspendCatching {
                withContext(ioDispatcher) {
                    metronApiService.listPopularSeries(page = 1)
                }
            }.onSuccess {
                setKeyVerdict(VaultKey.METRON_USERNAME, KeyVerificationState.Verified("Metron connection verified"))
            }.onFailure { err ->
                setKeyVerdict(
                    VaultKey.METRON_USERNAME,
                    KeyVerificationState.Failed(err.message ?: "Metron verification failed"),
                )
            }
        }
    }

    private fun handleTestGoogleBooks(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            setKeyVerdict(VaultKey.GOOGLE_BOOKS_API_KEY, KeyVerificationState.Failed("Enter a Google Books key first"))
            return
        }
        viewModelScope.launch {
            setKeyVerdict(VaultKey.GOOGLE_BOOKS_API_KEY, KeyVerificationState.Testing)
            secureKeyStore.saveCredential(VaultKey.GOOGLE_BOOKS_API_KEY, clean)
            runSuspendCatching {
                withContext(ioDispatcher) {
                    googleBooksApiService.searchVolumes(query = "dune", maxResults = 1)
                }
            }.onSuccess {
                setKeyVerdict(
                    VaultKey.GOOGLE_BOOKS_API_KEY,
                    KeyVerificationState.Verified("Google Books connection verified"),
                )
            }.onFailure { err ->
                setKeyVerdict(
                    VaultKey.GOOGLE_BOOKS_API_KEY,
                    KeyVerificationState.Failed(err.message ?: "Google Books check failed"),
                )
            }
        }
    }

    private fun handleSaveMetron(username: String, password: String) {
        viewModelScope.launch {
            secureKeyStore.saveCredential(VaultKey.METRON_USERNAME, username)
            secureKeyStore.saveCredential(VaultKey.METRON_PASSWORD, password)
            _effects.emit(SettingsVaultEffect.ShowMessage("Metron credentials saved"))
        }
    }

    private fun handleLaunchAniListOAuth(clientId: String) {
        val clean = clientId.trim()
        if (clean.isEmpty()) {
            viewModelScope.launch {
                _effects.emit(SettingsVaultEffect.ShowMessage("Enter your AniList Client ID first", isError = true))
            }
            return
        }
        viewModelScope.launch {
            secureKeyStore.saveCredential(VaultKey.ANILIST_CLIENT_ID, clean)
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            _effects.emit(SettingsVaultEffect.LaunchAniListCustomTabs(clean))
        }
    }

    private fun handleValidateManualToken(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            val resultState = aniListOAuthManager.validateAndPersistToken(token)
            _uiState.update { it.copy(aniListAuthState = resultState) }
            when (resultState) {
                is AniListAuthState.Connected ->
                    _effects.emit(
                        SettingsVaultEffect.ShowMessage(
                            "AniList linked as ${resultState.viewer?.username ?: "member"}",
                        ),
                    )
                is AniListAuthState.Error ->
                    _effects.emit(SettingsVaultEffect.ShowMessage(resultState.message, isError = true))
                else -> Unit
            }
        }
    }

    private fun handleDisconnectAniList() {
        viewModelScope.launch {
            secureKeyStore.removeCredential(VaultKey.ANILIST_ACCESS_TOKEN)
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Disconnected) }
            _effects.emit(SettingsVaultEffect.ShowMessage("AniList session removed"))
        }
    }

    private fun handleClearVault() {
        viewModelScope.launch {
            secureKeyStore.clearAll()
            _uiState.update {
                it.copy(
                    aniListAuthState = AniListAuthState.Disconnected,
                    keyTestVerdicts = persistentMapOf(),
                )
            }
            _effects.emit(SettingsVaultEffect.ShowMessage("All stored Vault keys erased"))
        }
    }
}
