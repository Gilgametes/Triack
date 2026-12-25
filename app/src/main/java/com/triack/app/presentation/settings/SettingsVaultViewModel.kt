package com.triack.app.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.designsystem.audio.SoundProfile
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.audio.TriackSoundEngine
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.data.auth.GlobalAuthCallbackCoordinator
import com.triack.app.data.auth.TmdbAuthState
import com.triack.app.data.auth.TmdbOAuthManager
import com.triack.app.data.auth.TmdbWebLoginLaunchResult
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.CardCornerStyle
import com.triack.app.domain.preferences.GlassIntensity
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.MotionPreference
import com.triack.app.domain.preferences.TriackStartTab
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
    val tmdbAuthState: TmdbAuthState = TmdbAuthState.Disconnected,
    val hasEffectiveTmdbKey: Boolean = false,
    val configuredAniListClientId: String = "",
    val preferences: UserPreferencesSnapshot = UserPreferencesSnapshot(),
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LocalOnly,
    val configuredGoogleClientId: String = "",
    val keyTestVerdicts: ImmutableMap<VaultKey, KeyVerificationState> = persistentMapOf(),
)

sealed interface SettingsVaultIntent {
    data class SetThemeMode(val themeMode: AppThemeMode) : SettingsVaultIntent
    data class SetAccentPreset(val preset: AccentPreset) : SettingsVaultIntent
    data class SetGlassIntensity(val intensity: GlassIntensity) : SettingsVaultIntent
    data class SetCardCornerStyle(val style: CardCornerStyle) : SettingsVaultIntent
    data class SetMotionPreference(val preference: MotionPreference) : SettingsVaultIntent
    data class SetStartTab(val startTab: TriackStartTab) : SettingsVaultIntent
    data class SetDefaultHomeCategory(val category: HomeDiscoveryCategory) : SettingsVaultIntent
    data class SetLibraryLayoutMode(val layoutMode: LibraryLayoutMode) : SettingsVaultIntent
    data class SetGridColumnCount(val columns: Int) : SettingsVaultIntent
    data class SetShowDockLabels(val show: Boolean) : SettingsVaultIntent
    data class SetSoundEffectsEnabled(val enabled: Boolean) : SettingsVaultIntent
    data class SetSoundProfile(val profile: SoundProfile) : SettingsVaultIntent
    data class SetSoundVolume(val volume: Float) : SettingsVaultIntent
    data class SetHapticsEnabled(val enabled: Boolean) : SettingsVaultIntent
    data object ResetCustomizationDefaults : SettingsVaultIntent

    data class SaveGoogleClientId(val clientId: String) : SettingsVaultIntent
    data object LaunchGoogleSignIn : SettingsVaultIntent
    data object SyncNow : SettingsVaultIntent
    data object SignOutGoogle : SettingsVaultIntent
    data class ToggleIncludeKeysInSync(val enabled: Boolean) : SettingsVaultIntent
    data object RequestExportJson : SettingsVaultIntent
    data object RequestImportJson : SettingsVaultIntent

    data class SaveTmdbKey(val key: String) : SettingsVaultIntent
    data class TestTmdbKey(val key: String) : SettingsVaultIntent
    data object LaunchTmdbWebsiteLogin : SettingsVaultIntent
    data object DisconnectTmdbSession : SettingsVaultIntent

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
    data object LaunchTmdbWebsiteFlow : SettingsVaultEffect
    data object LaunchGoogleSignInFlow : SettingsVaultEffect
    data object LaunchExportJsonDocument : SettingsVaultEffect
    data object LaunchImportJsonDocument : SettingsVaultEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : SettingsVaultEffect
}

@HiltViewModel
class SettingsVaultViewModel @Inject constructor(
    private val secureKeyStore: SecureKeyStore,
    private val aniListOAuthManager: AniListOAuthManager,
    private val tmdbOAuthManager: TmdbOAuthManager,
    private val globalAuthCallbackCoordinator: GlobalAuthCallbackCoordinator,
    private val userPreferencesStore: UserPreferencesStore,
    private val cloudSyncRepository: CloudSyncRepository,
    private val tmdbApiService: TmdbApiService,
    private val metronApiService: MetronApiService,
    private val googleBooksApiService: GoogleBooksApiService,
    private val soundEngine: TriackSoundEngine,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsVaultUiState())
    val uiState: StateFlow<SettingsVaultUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsVaultEffect>(extraBufferCapacity = 10)
    val effects: SharedFlow<SettingsVaultEffect> = _effects.asSharedFlow()

    init {
        globalAuthCallbackCoordinator.ensureStarted()
        viewModelScope.launch {
            userPreferencesStore.awaitInitialized()
            secureKeyStore.awaitInitialized()
        }

        combine(
            secureKeyStore.credentialsFlow,
            userPreferencesStore.preferencesFlow,
            cloudSyncRepository.syncStatusFlow,
            globalAuthCallbackCoordinator.aniListState,
            globalAuthCallbackCoordinator.tmdbState,
        ) { creds, prefs, sync, coordAniList, coordTmdb ->
            CombinedVaultSnapshot(creds, prefs, sync, coordAniList, coordTmdb)
        }
            .onEach { (creds, prefs, sync, coordAniList, coordTmdb) ->
                val resolvedGoogleClientId = cloudSyncRepository.resolveConfiguredGoogleClientId()
                val resolvedAniListClientId = aniListOAuthManager.resolveEffectiveClientId()
                val hasEffectiveTmdbKey = tmdbOAuthManager.resolveEffectiveApiKey().isNotEmpty()

                val resolvedAniList = when {
                    coordAniList is AniListAuthState.Connected && creds.hasAniListToken -> coordAniList
                    coordAniList is AniListAuthState.Error && !creds.hasAniListToken -> coordAniList
                    _uiState.value.aniListAuthState is AniListAuthState.Validating -> _uiState.value.aniListAuthState
                    _uiState.value.aniListAuthState is AniListAuthState.Connected && creds.hasAniListToken ->
                        _uiState.value.aniListAuthState
                    creds.hasAniListToken -> AniListAuthState.Connected(viewer = null)
                    else -> AniListAuthState.Disconnected
                }

                val resolvedTmdb = when {
                    coordTmdb is TmdbAuthState.Connected && creds.hasTmdbSession -> coordTmdb
                    coordTmdb is TmdbAuthState.Error && !creds.hasTmdbSession -> coordTmdb
                    _uiState.value.tmdbAuthState is TmdbAuthState.Authorizing -> _uiState.value.tmdbAuthState
                    creds.hasTmdbSession -> TmdbAuthState.Connected(creds.tmdbAccountUsername)
                    else -> TmdbAuthState.Disconnected
                }

                _uiState.update { state ->
                    state.copy(
                        credentials = creds,
                        aniListAuthState = resolvedAniList,
                        tmdbAuthState = resolvedTmdb,
                        hasEffectiveTmdbKey = hasEffectiveTmdbKey,
                        configuredAniListClientId = resolvedAniListClientId,
                        preferences = prefs,
                        syncStatus = sync,
                        configuredGoogleClientId = resolvedGoogleClientId,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private data class CombinedVaultSnapshot(
        val creds: ApiCredentialsSnapshot,
        val prefs: UserPreferencesSnapshot,
        val sync: CloudSyncStatus,
        val aniListState: AniListAuthState,
        val tmdbState: TmdbAuthState,
    )

    fun launchCustomTabsAuth(context: Context, clientId: String) {
        val resolvedId = clientId.trim().ifEmpty { aniListOAuthManager.resolveEffectiveClientId() }
        aniListOAuthManager.launchCustomTabsAuth(context, resolvedId)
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

    fun launchTmdbWebsiteLogin(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(tmdbAuthState = TmdbAuthState.Authorizing) }
            when (val res = tmdbOAuthManager.launchWebsiteLogin(context)) {
                is TmdbWebLoginLaunchResult.Launched -> Unit
                is TmdbWebLoginLaunchResult.MissingApiKey -> {
                    _uiState.update { it.copy(tmdbAuthState = TmdbAuthState.Disconnected) }
                    _effects.emit(
                        SettingsVaultEffect.ShowMessage(
                            "Add your free TMDB API Key first, then connect your TMDB account in one tap",
                            isError = true,
                        ),
                    )
                }
                is TmdbWebLoginLaunchResult.Failed -> {
                    _uiState.update { it.copy(tmdbAuthState = TmdbAuthState.Error(res.message)) }
                    _effects.emit(SettingsVaultEffect.ShowMessage(res.message, isError = true))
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
                soundEngine.play(TriackSoundEffect.COMPLETE)
                _effects.emit(SettingsVaultEffect.ShowMessage("Backup JSON exported cleanly"))
            }.onFailure { err ->
                soundEngine.play(TriackSoundEffect.REJECT)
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
                soundEngine.play(TriackSoundEffect.COMPLETE)
                _effects.emit(SettingsVaultEffect.ShowMessage("Merged $count titles from backup JSON"))
            }.onFailure { err ->
                soundEngine.play(TriackSoundEffect.REJECT)
                _effects.emit(SettingsVaultEffect.ShowMessage(err.message ?: "Invalid backup JSON", isError = true))
            }
        }
    }

    fun onIntent(intent: SettingsVaultIntent) {
        when (intent) {
            is SettingsVaultIntent.SetThemeMode -> {
                viewModelScope.launch { userPreferencesStore.setThemeMode(intent.themeMode) }
            }

            is SettingsVaultIntent.SetAccentPreset -> {
                viewModelScope.launch { userPreferencesStore.setAccentPreset(intent.preset) }
            }

            is SettingsVaultIntent.SetGlassIntensity -> {
                viewModelScope.launch { userPreferencesStore.setGlassIntensity(intent.intensity) }
            }

            is SettingsVaultIntent.SetCardCornerStyle -> {
                viewModelScope.launch { userPreferencesStore.setCardCornerStyle(intent.style) }
            }

            is SettingsVaultIntent.SetMotionPreference -> {
                viewModelScope.launch { userPreferencesStore.setMotionPreference(intent.preference) }
            }

            is SettingsVaultIntent.SetStartTab -> {
                viewModelScope.launch { userPreferencesStore.setStartTab(intent.startTab) }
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

            is SettingsVaultIntent.SetGridColumnCount -> {
                viewModelScope.launch { userPreferencesStore.setGridColumnCount(intent.columns) }
            }

            is SettingsVaultIntent.SetShowDockLabels -> {
                viewModelScope.launch { userPreferencesStore.setShowDockLabels(intent.show) }
            }

            is SettingsVaultIntent.SetSoundEffectsEnabled -> {
                viewModelScope.launch {
                    userPreferencesStore.setSoundEffectsEnabled(intent.enabled)
                    if (intent.enabled) {
                        val currentProfile = _uiState.value.preferences.soundProfile
                        val effectiveProfile = if (currentProfile == SoundProfile.SILENT) {
                            SoundProfile.CRYSTAL
                        } else {
                            currentProfile
                        }
                        if (effectiveProfile != currentProfile) {
                            userPreferencesStore.setSoundProfile(effectiveProfile)
                        }
                        soundEngine.preview(
                            effect = TriackSoundEffect.TOGGLE_ON,
                            profile = effectiveProfile,
                            volume = _uiState.value.preferences.soundVolume,
                        )
                    }
                }
            }

            is SettingsVaultIntent.SetSoundProfile -> {
                viewModelScope.launch {
                    userPreferencesStore.setSoundProfile(intent.profile)
                    val enabled = intent.profile != SoundProfile.SILENT
                    userPreferencesStore.setSoundEffectsEnabled(enabled)
                    if (enabled) {
                        soundEngine.preview(
                            effect = TriackSoundEffect.COMPLETE,
                            profile = intent.profile,
                            volume = _uiState.value.preferences.soundVolume,
                        )
                    }
                }
            }

            is SettingsVaultIntent.SetSoundVolume -> {
                viewModelScope.launch { userPreferencesStore.setSoundVolume(intent.volume) }
            }

            is SettingsVaultIntent.SetHapticsEnabled -> {
                viewModelScope.launch { userPreferencesStore.setHapticsEnabled(intent.enabled) }
            }

            is SettingsVaultIntent.ResetCustomizationDefaults -> {
                viewModelScope.launch {
                    userPreferencesStore.resetCustomizationDefaults()
                    soundEngine.preview(TriackSoundEffect.COMPLETE, SoundProfile.CRYSTAL, 0.65f)
                    _effects.emit(SettingsVaultEffect.ShowMessage("Appearance & tactile settings restored"))
                }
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
                            soundEngine.play(TriackSoundEffect.COMPLETE)
                            _effects.emit(SettingsVaultEffect.ShowMessage("Synced cleanly to Google Drive"))
                        }
                        .onFailure { err ->
                            soundEngine.play(TriackSoundEffect.REJECT)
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
            is SettingsVaultIntent.LaunchTmdbWebsiteLogin -> {
                viewModelScope.launch { _effects.emit(SettingsVaultEffect.LaunchTmdbWebsiteFlow) }
            }
            is SettingsVaultIntent.DisconnectTmdbSession -> {
                viewModelScope.launch {
                    tmdbOAuthManager.disconnectSession()
                    globalAuthCallbackCoordinator.updateTmdbState(TmdbAuthState.Disconnected)
                    _uiState.update { it.copy(tmdbAuthState = TmdbAuthState.Disconnected) }
                    _effects.emit(SettingsVaultEffect.ShowMessage("TMDB account disconnected"))
                }
            }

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
            soundEngine.play(TriackSoundEffect.COMPLETE)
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
        val clean = rawKey.trim().ifEmpty { tmdbOAuthManager.resolveEffectiveApiKey() }
        if (clean.isEmpty()) {
            setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Failed("Enter a TMDB key first"))
            soundEngine.play(TriackSoundEffect.REJECT)
            return
        }
        viewModelScope.launch {
            setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Testing)
            if (rawKey.trim().isNotEmpty()) {
                secureKeyStore.saveCredential(VaultKey.TMDB_API_KEY, rawKey.trim())
            }
            runSuspendCatching {
                withContext(ioDispatcher) {
                    tmdbApiService.getPopularMovies(page = 1)
                }
            }.onSuccess {
                soundEngine.play(TriackSoundEffect.COMPLETE)
                setKeyVerdict(VaultKey.TMDB_API_KEY, KeyVerificationState.Verified("TMDB connection verified"))
            }.onFailure { err ->
                soundEngine.play(TriackSoundEffect.REJECT)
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
            soundEngine.play(TriackSoundEffect.REJECT)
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
                soundEngine.play(TriackSoundEffect.COMPLETE)
                setKeyVerdict(VaultKey.METRON_USERNAME, KeyVerificationState.Verified("Metron connection verified"))
            }.onFailure { err ->
                soundEngine.play(TriackSoundEffect.REJECT)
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
            soundEngine.play(TriackSoundEffect.REJECT)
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
                soundEngine.play(TriackSoundEffect.COMPLETE)
                setKeyVerdict(
                    VaultKey.GOOGLE_BOOKS_API_KEY,
                    KeyVerificationState.Verified("Google Books connection verified"),
                )
            }.onFailure { err ->
                soundEngine.play(TriackSoundEffect.REJECT)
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
            soundEngine.play(TriackSoundEffect.COMPLETE)
            _effects.emit(SettingsVaultEffect.ShowMessage("Metron credentials saved"))
        }
    }

    private fun handleLaunchAniListOAuth(clientId: String) {
        val resolved = clientId.trim().ifEmpty { aniListOAuthManager.resolveEffectiveClientId() }
        if (resolved.isEmpty()) {
            viewModelScope.launch {
                soundEngine.play(TriackSoundEffect.REJECT)
                _effects.emit(SettingsVaultEffect.ShowMessage("Enter your AniList Client ID first", isError = true))
            }
            return
        }
        viewModelScope.launch {
            if (clientId.trim().isNotEmpty()) {
                secureKeyStore.saveCredential(VaultKey.ANILIST_CLIENT_ID, clientId.trim())
            }
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            _effects.emit(SettingsVaultEffect.LaunchAniListCustomTabs(resolved))
        }
    }

    private fun handleValidateManualToken(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Validating) }
            val resultState = aniListOAuthManager.validateAndPersistToken(token)
            _uiState.update { it.copy(aniListAuthState = resultState) }
            globalAuthCallbackCoordinator.updateAniListState(resultState)
            when (resultState) {
                is AniListAuthState.Connected -> {
                    soundEngine.play(TriackSoundEffect.COMPLETE)
                    _effects.emit(
                        SettingsVaultEffect.ShowMessage(
                            "AniList linked as ${resultState.viewer?.username ?: "member"}",
                        ),
                    )
                }
                is AniListAuthState.Error -> {
                    soundEngine.play(TriackSoundEffect.REJECT)
                    _effects.emit(SettingsVaultEffect.ShowMessage(resultState.message, isError = true))
                }
                else -> Unit
            }
        }
    }

    private fun handleDisconnectAniList() {
        viewModelScope.launch {
            secureKeyStore.removeCredential(VaultKey.ANILIST_ACCESS_TOKEN)
            globalAuthCallbackCoordinator.updateAniListState(AniListAuthState.Disconnected)
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Disconnected) }
            _effects.emit(SettingsVaultEffect.ShowMessage("AniList session removed"))
        }
    }

    private fun handleClearVault() {
        viewModelScope.launch {
            secureKeyStore.clearAll()
            globalAuthCallbackCoordinator.updateAniListState(AniListAuthState.Disconnected)
            globalAuthCallbackCoordinator.updateTmdbState(TmdbAuthState.Disconnected)
            _uiState.update {
                it.copy(
                    aniListAuthState = AniListAuthState.Disconnected,
                    tmdbAuthState = TmdbAuthState.Disconnected,
                    keyTestVerdicts = persistentMapOf(),
                )
            }
            _effects.emit(SettingsVaultEffect.ShowMessage("All stored Vault keys erased"))
        }
    }
}
