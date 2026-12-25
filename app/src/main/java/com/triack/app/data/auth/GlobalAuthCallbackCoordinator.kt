package com.triack.app.data.auth

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.triack.app.core.di.ApplicationScope
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.sync.CloudSyncRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class GlobalAuthFeedbackEvent(
    val message: String,
    val isError: Boolean = false,
)

/**
 * Collects all OAuth redirect deep links (`triack://auth/anilist`, `triack://auth/tmdb`,
 * `triack://auth/google`) at app lifetime so returning from Custom Tabs completes login
 * reliably regardless of which screen triggered the browser session.
 */
@Singleton
class GlobalAuthCallbackCoordinator @Inject constructor(
    private val aniListDeepLinkBus: AniListDeepLinkBus,
    private val aniListOAuthManager: AniListOAuthManager,
    private val tmdbDeepLinkBus: TmdbDeepLinkBus,
    private val tmdbOAuthManager: TmdbOAuthManager,
    private val googleOAuthDeepLinkBus: GoogleOAuthDeepLinkBus,
    private val cloudSyncRepository: CloudSyncRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {

    private val _aniListState = MutableStateFlow<AniListAuthState>(AniListAuthState.Disconnected)
    val aniListState: StateFlow<AniListAuthState> = _aniListState.asStateFlow()

    private val _tmdbState = MutableStateFlow<TmdbAuthState>(TmdbAuthState.Disconnected)
    val tmdbState: StateFlow<TmdbAuthState> = _tmdbState.asStateFlow()

    private val _events = MutableSharedFlow<GlobalAuthFeedbackEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GlobalAuthFeedbackEvent> = _events.asSharedFlow()

    private var started = false

    fun ensureStarted() {
        if (started) return
        started = true

        applicationScope.launch {
            aniListOAuthManager.observeAuthCallbacks().collect { state ->
                _aniListState.value = state
                when (state) {
                    is AniListAuthState.Connected -> {
                        val who = state.viewer?.username ?: "member"
                        _events.tryEmit(GlobalAuthFeedbackEvent("AniList connected as $who"))
                    }
                    is AniListAuthState.Error -> {
                        _events.tryEmit(GlobalAuthFeedbackEvent(state.message, isError = true))
                    }
                    else -> Unit
                }
            }
        }

        applicationScope.launch {
            tmdbOAuthManager.observeAuthCallbacks().collect { state ->
                _tmdbState.value = state
                when (state) {
                    is TmdbAuthState.Connected -> {
                        val label = state.username?.let { "TMDB connected as $it" } ?: "TMDB account connected"
                        _events.tryEmit(GlobalAuthFeedbackEvent(label))
                    }
                    is TmdbAuthState.Error -> {
                        _events.tryEmit(GlobalAuthFeedbackEvent(state.message, isError = true))
                    }
                    else -> Unit
                }
            }
        }

        applicationScope.launch {
            googleOAuthDeepLinkBus.authRedirectUris.collect { redirectUri ->
                cloudSyncRepository.handleGoogleAuthCallbackUri(redirectUri)
                    .onSuccess {
                        _events.tryEmit(GlobalAuthFeedbackEvent("Google account connected & synced"))
                    }
                    .onFailure { err ->
                        _events.tryEmit(
                            GlobalAuthFeedbackEvent(
                                err.message ?: "Google authorization failed",
                                isError = true,
                            ),
                        )
                    }
            }
        }
    }

    fun handleIncomingIntentUri(uri: Uri?) {
        if (uri == null) return
        aniListDeepLinkBus.dispatchIfAniListAuthUri(uri)
        tmdbDeepLinkBus.dispatchIfTmdbAuthUri(uri)
        googleOAuthDeepLinkBus.dispatchIfGoogleAuthUri(uri)
    }

    fun updateAniListState(state: AniListAuthState) {
        _aniListState.value = state
    }

    fun updateTmdbState(state: TmdbAuthState) {
        _tmdbState.value = state
    }
}
