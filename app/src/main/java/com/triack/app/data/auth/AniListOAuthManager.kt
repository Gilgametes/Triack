package com.triack.app.data.auth

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.apollographql.apollo.ApolloClient
import com.triack.app.BuildConfig
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.data.remote.anilist.graphql.ViewerIdentityQuery
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.AniListViewerProfile
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class AniListOAuthManager @Inject constructor(
    private val deepLinkBus: AniListDeepLinkBus,
    private val apolloClient: ApolloClient,
    private val secureKeyStore: SecureKeyStore,
) {
    fun observeAuthCallbacks(): Flow<AniListAuthState> =
        deepLinkBus.authRedirectUris.map { callbackUri ->
            handleCallbackUri(callbackUri)
        }

    fun resolveEffectiveClientId(): String {
        val stored = secureKeyStore.credentialsFlow.value.aniListClientId?.trim().orEmpty()
        return stored.ifEmpty { BuildConfig.ANILIST_CLIENT_ID.trim() }
    }

    fun launchCustomTabsAuth(context: Context, clientId: String = resolveEffectiveClientId()): Result<Unit> {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) {
            return Result.failure(IllegalArgumentException("AniList Client ID is required"))
        }

        val authUri = Uri.Builder()
            .scheme("https")
            .authority("anilist.co")
            .path("api/v2/oauth/authorize")
            .appendQueryParameter("client_id", cleanClientId)
            .appendQueryParameter("redirect_uri", AniListDeepLinkBus.REDIRECT_URI)
            .appendQueryParameter("response_type", "token")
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
        }
    }

    suspend fun handleCallbackUri(uri: Uri): AniListAuthState {
        val token = extractAccessTokenFromUri(uri)
        if (token.isNullOrBlank()) {
            val errorMsg = uri.getQueryParameter("error_description")
                ?: uri.getQueryParameter("error")
                ?: "Authorization cancelled or access_token missing in callback."
            return AniListAuthState.Error(errorMsg)
        }
        return validateAndPersistToken(token)
    }

    suspend fun validateAndPersistToken(rawToken: String): AniListAuthState {
        val token = rawToken.trim()
        if (token.isEmpty()) {
            return AniListAuthState.Error("Token cannot be empty.")
        }

        return runSuspendCatching {
            val response = apolloClient.query(ViewerIdentityQuery())
                .addHttpHeader("Authorization", "Bearer $token")
                .execute()

            val viewer = response.data?.Viewer
                ?: throw IllegalStateException(
                    response.errors?.firstOrNull()?.message ?: "AniList rejected OAuth token.",
                )

            secureKeyStore.saveCredential(VaultKey.ANILIST_ACCESS_TOKEN, token)

            AniListAuthState.Connected(
                viewer = AniListViewerProfile(
                    id = viewer.id,
                    username = viewer.name,
                    avatarUrl = viewer.avatar?.large ?: viewer.avatar?.medium,
                ),
            )
        }.getOrElse { err ->
            AniListAuthState.Error(err.message ?: "Unable to verify AniList session.")
        }
    }

    internal fun extractAccessTokenFromUri(uri: Uri): String? {
        val fragment = uri.fragment
        if (!fragment.isNullOrBlank()) {
            val parsedFragmentUri = Uri.parse("triack://fragment?$fragment")
            parsedFragmentUri.getQueryParameter("access_token")?.takeIf { it.isNotBlank() }?.let {
                return it
            }
        }
        return uri.getQueryParameter("access_token")?.takeIf { it.isNotBlank() }
    }
}
