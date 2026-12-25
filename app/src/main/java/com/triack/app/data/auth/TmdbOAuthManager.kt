package com.triack.app.data.auth

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Immutable
import com.triack.app.BuildConfig
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.data.remote.tmdb.TmdbCreateSessionRequestDto
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Immutable
sealed interface TmdbAuthState {
    data object Disconnected : TmdbAuthState
    data object Authorizing : TmdbAuthState
    data class Connected(val username: String?) : TmdbAuthState
    data class Error(val message: String) : TmdbAuthState
}

@Immutable
sealed interface TmdbWebLoginLaunchResult {
    data object Launched : TmdbWebLoginLaunchResult
    data object MissingApiKey : TmdbWebLoginLaunchResult
    data class Failed(val message: String) : TmdbWebLoginLaunchResult
}

@Singleton
class TmdbOAuthManager @Inject constructor(
    private val deepLinkBus: TmdbDeepLinkBus,
    private val tmdbApiService: TmdbApiService,
    private val secureKeyStore: SecureKeyStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    fun observeAuthCallbacks(): Flow<TmdbAuthState> =
        deepLinkBus.authRedirectUris.map { callbackUri ->
            handleCallbackUri(callbackUri)
        }

    fun resolveEffectiveApiKey(): String {
        val stored = secureKeyStore.credentialsFlow.value.tmdbApiKey?.trim().orEmpty()
        return stored.ifEmpty { BuildConfig.TMDB_API_KEY.trim() }
    }

    suspend fun launchWebsiteLogin(context: Context): TmdbWebLoginLaunchResult {
        secureKeyStore.awaitInitialized()
        val effectiveKey = resolveEffectiveApiKey()
        if (effectiveKey.isEmpty()) {
            return TmdbWebLoginLaunchResult.MissingApiKey
        }

        val tokenResult = withContext(ioDispatcher) {
            runSuspendCatching {
                tmdbApiService.createRequestToken()
            }
        }
        val response = tokenResult.getOrElse { err ->
            return TmdbWebLoginLaunchResult.Failed(
                err.message ?: "Unable to request TMDB authorization token",
            )
        }
        val requestToken = response.requestToken?.takeIf { response.success && it.isNotBlank() }
            ?: return TmdbWebLoginLaunchResult.Failed("TMDB did not issue an authorization token")

        val authUri = Uri.Builder()
            .scheme("https")
            .authority("www.themoviedb.org")
            .path("authenticate/$requestToken")
            .appendQueryParameter("redirect_to", TmdbDeepLinkBus.REDIRECT_URI)
            .build()

        val colorParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(0xFF0A0A0A.toInt())
            .setNavigationBarColor(0xFF0A0A0A.toInt())
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorParams)
            .setShowTitle(true)
            .build()

        return runCatching {
            customTabsIntent.launchUrl(context, authUri)
            TmdbWebLoginLaunchResult.Launched
        }.getOrElse { err ->
            TmdbWebLoginLaunchResult.Failed(err.message ?: "Unable to open browser login")
        }
    }

    suspend fun handleCallbackUri(uri: Uri): TmdbAuthState {
        val approved = uri.getQueryParameter("approved")
        val requestToken = uri.getQueryParameter("request_token")?.trim().orEmpty()
        if (approved.equals("false", ignoreCase = true) || requestToken.isEmpty()) {
            return TmdbAuthState.Error("TMDB authorization cancelled or denied.")
        }

        return withContext(ioDispatcher) {
            runSuspendCatching {
                val sessionResp = tmdbApiService.createSession(
                    TmdbCreateSessionRequestDto(requestToken = requestToken),
                )
                val sessionId = sessionResp.sessionId?.takeIf { sessionResp.success && it.isNotBlank() }
                    ?: throw IllegalStateException("TMDB rejected the authorized request token.")

                val account = runSuspendCatching {
                    tmdbApiService.getAccountDetails(sessionId = sessionId)
                }.getOrNull()

                val username = account?.username?.takeIf { it.isNotBlank() }
                    ?: account?.name?.takeIf { it.isNotBlank() }

                secureKeyStore.saveCredential(VaultKey.TMDB_SESSION_ID, sessionId)
                if (!username.isNullOrBlank()) {
                    secureKeyStore.saveCredential(VaultKey.TMDB_ACCOUNT_USERNAME, username)
                }

                TmdbAuthState.Connected(username = username)
            }.getOrElse { err ->
                TmdbAuthState.Error(err.message ?: "Unable to complete TMDB sign-in.")
            }
        }
    }

    suspend fun disconnectSession() {
        secureKeyStore.removeCredential(VaultKey.TMDB_SESSION_ID)
        secureKeyStore.removeCredential(VaultKey.TMDB_ACCOUNT_USERNAME)
    }
}
