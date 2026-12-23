package com.triack.app.presentation.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SettingsVaultUiState(
    val credentials: ApiCredentialsSnapshot = ApiCredentialsSnapshot(),
    val aniListAuthState: AniListAuthState = AniListAuthState.Disconnected,
)

sealed interface SettingsVaultIntent {
    data class SaveTmdbKey(val key: String) : SettingsVaultIntent
    data class SaveGoogleBooksKey(val key: String) : SettingsVaultIntent
    data class SaveMetronCredentials(val username: String, val password: String) : SettingsVaultIntent
    data class LaunchAniListOAuth(val clientId: String) : SettingsVaultIntent
    data class ValidateManualAniListToken(val token: String) : SettingsVaultIntent
    data object DisconnectAniList : SettingsVaultIntent
    data object ClearVaultKeys : SettingsVaultIntent
}

sealed interface SettingsVaultEffect {
    data class LaunchAniListCustomTabs(val clientId: String) : SettingsVaultEffect
    data class ShowMessage(val message: String, val isError: Boolean = false) : SettingsVaultEffect
}

@HiltViewModel
class SettingsVaultViewModel @Inject constructor(
    private val secureKeyStore: SecureKeyStore,
    private val aniListOAuthManager: AniListOAuthManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsVaultUiState())
    val uiState: StateFlow<SettingsVaultUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsVaultEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SettingsVaultEffect> = _effects.asSharedFlow()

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

    fun onIntent(intent: SettingsVaultIntent) {
        when (intent) {
            is SettingsVaultIntent.SaveTmdbKey ->
                saveCredential(VaultKey.TMDB_API_KEY, intent.key, "TMDB key saved")
            is SettingsVaultIntent.SaveGoogleBooksKey ->
                saveCredential(VaultKey.GOOGLE_BOOKS_API_KEY, intent.key, "Google Books key saved")
            is SettingsVaultIntent.SaveMetronCredentials -> handleSaveMetron(intent.username, intent.password)
            is SettingsVaultIntent.LaunchAniListOAuth -> handleLaunchAniListOAuth(intent.clientId)
            is SettingsVaultIntent.ValidateManualAniListToken -> handleValidateManualToken(intent.token)
            is SettingsVaultIntent.DisconnectAniList -> handleDisconnectAniList()
            is SettingsVaultIntent.ClearVaultKeys -> handleClearVault()
        }
    }

    private fun saveCredential(key: VaultKey, rawValue: String, confirmationMessage: String) {
        viewModelScope.launch {
            secureKeyStore.saveCredential(key, rawValue)
            _effects.emit(SettingsVaultEffect.ShowMessage(confirmationMessage))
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
            _uiState.update { it.copy(aniListAuthState = AniListAuthState.Disconnected) }
            _effects.emit(SettingsVaultEffect.ShowMessage("All stored Vault keys erased"))
        }
    }
}
