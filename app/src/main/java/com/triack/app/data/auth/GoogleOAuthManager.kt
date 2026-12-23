package com.triack.app.data.auth

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.triack.app.BuildConfig
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.di.BaseOkHttpClient
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

data class GoogleUserInfo(
    val email: String,
    val displayName: String?,
    val photoUrl: String?,
)

@Singleton
class GoogleOAuthManager internal constructor(
    private val appContext: Context,
    private val okHttpClient: OkHttpClient,
    private val secureKeyStore: SecureKeyStore,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
    private val authEndpointBase: String,
    private val userInfoEndpointBase: String,
) {
    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        @BaseOkHttpClient okHttpClient: OkHttpClient,
        secureKeyStore: SecureKeyStore,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(
        appContext = appContext,
        okHttpClient = okHttpClient,
        secureKeyStore = secureKeyStore,
        json = json,
        ioDispatcher = ioDispatcher,
        authEndpointBase = DEFAULT_OAUTH_BASE,
        userInfoEndpointBase = DEFAULT_API_BASE,
    )
    private val tokenRefreshMutex = Mutex()

    @Volatile
    private var inMemoryPkce: PkcePendingSession? = null

    fun resolveClientId(): String {
        val buildConfigId = BuildConfig.GOOGLE_CLIENT_ID.trim()
        val vaultOverride = secureKeyStore.credentialsFlow.value.googleClientIdOverride?.trim().orEmpty()
        return vaultOverride.ifEmpty { buildConfigId }
    }

    fun resolveRedirectUri(clientId: String): String {
        val clean = clientId.trim()
        return if (clean.endsWith(".apps.googleusercontent.com")) {
            val prefix = clean.removeSuffix(".apps.googleusercontent.com")
            "com.googleusercontent.apps.$prefix:/oauth2redirect"
        } else {
            "triack://auth/google"
        }
    }

    suspend fun launchCustomTabsAuth(context: Context): GoogleAuthLaunchResult {
        secureKeyStore.awaitInitialized()
        val clientId = resolveClientId()
        if (clientId.isBlank()) {
            return GoogleAuthLaunchResult.MissingClientId
        }

        val redirectUri = resolveRedirectUri(clientId)
        val codeVerifier = generateUrlSafeRandom(64)
        val state = generateUrlSafeRandom(24)
        val codeChallenge = sha256Base64Url(codeVerifier)

        savePendingSession(
            PkcePendingSession(
                codeVerifier = codeVerifier,
                state = state,
                redirectUri = redirectUri,
                clientId = clientId,
            ),
        )

        val authUri = Uri.Builder()
            .scheme("https")
            .authority("accounts.google.com")
            .path("o/oauth2/v2/auth")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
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
            GoogleAuthLaunchResult.Launched
        }.getOrElse { err ->
            GoogleAuthLaunchResult.Failed(err.message ?: "Unable to open Google sign-in tab")
        }
    }

    suspend fun exchangeAuthorizationCode(uri: Uri): Result<GoogleUserInfo> =
        withContext(ioDispatcher) {
            runSuspendCatching {
                val error = uri.getQueryParameter("error")
                if (!error.isNullOrBlank()) {
                    throw IllegalStateException("Google sign-in declined: $error")
                }

                val code = uri.getQueryParameter("code")?.trim().orEmpty()
                if (code.isEmpty()) {
                    throw IllegalStateException("Missing OAuth authorization code")
                }

                val pending = loadAndClearPendingSession()
                    ?: throw IllegalStateException("OAuth session expired. Please try signing in again.")

                val incomingState = uri.getQueryParameter("state")?.trim()
                if (incomingState != pending.state) {
                    throw IllegalStateException("OAuth state validation failed")
                }

                val tokenResp = executeTokenRequest(
                    FormBody.Builder()
                        .add("client_id", pending.clientId)
                        .add("code", code)
                        .add("code_verifier", pending.codeVerifier)
                        .add("grant_type", "authorization_code")
                        .add("redirect_uri", pending.redirectUri)
                        .build(),
                )

                persistTokenResponse(tokenResp)
                fetchUserInfo(tokenResp.accessToken)
            }
        }

    suspend fun ensureValidAccessToken(): Result<String> =
        withContext(ioDispatcher) {
            tokenRefreshMutex.withLock {
                runSuspendCatching {
                    secureKeyStore.awaitInitialized()
                    val snapshot = secureKeyStore.credentialsFlow.value
                    val currentToken = snapshot.googleAccessToken
                    val expiresAt = snapshot.googleExpiresAtEpochMillis ?: 0L
                    val now = System.currentTimeMillis()
                    if (!currentToken.isNullOrBlank() && expiresAt > now + EXPIRY_BUFFER_MILLIS) {
                        return@runSuspendCatching currentToken
                    }

                    val refreshToken = snapshot.googleRefreshToken
                        ?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("Google session expired. Please sign in again.")
                    val clientId = resolveClientId()
                        .takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("Google Client ID is not configured.")

                    val refreshed = executeTokenRequest(
                        FormBody.Builder()
                            .add("client_id", clientId)
                            .add("refresh_token", refreshToken)
                            .add("grant_type", "refresh_token")
                            .build(),
                    )
                    persistTokenResponse(refreshed, existingRefreshToken = refreshToken)
                    refreshed.accessToken
                }
            }
        }

    suspend fun clearTokens() {
        clearPendingSession()
        secureKeyStore.removeCredential(VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN)
        secureKeyStore.removeCredential(VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN)
        secureKeyStore.removeCredential(VaultKey.GOOGLE_OAUTH_EXPIRES_AT)
    }

    internal fun seedPendingSessionForTest(
        codeVerifier: String,
        state: String,
        redirectUri: String,
        clientId: String,
    ) {
        inMemoryPkce = PkcePendingSession(
            codeVerifier = codeVerifier,
            state = state,
            redirectUri = redirectUri,
            clientId = clientId,
        )
    }

    private suspend fun persistTokenResponse(
        tokenResponse: GoogleTokenResponseDto,
        existingRefreshToken: String? = null,
    ) {
        val expiresAt = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(tokenResponse.expiresInSeconds.coerceAtLeast(60))
        secureKeyStore.saveCredential(VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN, tokenResponse.accessToken)
        secureKeyStore.saveCredential(VaultKey.GOOGLE_OAUTH_EXPIRES_AT, expiresAt.toString())
        val refreshToSave = tokenResponse.refreshToken?.takeIf { it.isNotBlank() } ?: existingRefreshToken
        if (!refreshToSave.isNullOrBlank()) {
            secureKeyStore.saveCredential(VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN, refreshToSave)
        }
    }

    private fun executeTokenRequest(formBody: FormBody): GoogleTokenResponseDto {
        val url = "${authEndpointBase.trimEnd('/')}/token"
        val request = Request.Builder()
            .url(url)
            .post(formBody)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Google OAuth token exchange failed (HTTP ${response.code})")
            }
            return json.decodeFromString(GoogleTokenResponseDto.serializer(), bodyText)
        }
    }

    private fun fetchUserInfo(accessToken: String): GoogleUserInfo {
        val url = "${userInfoEndpointBase.trimEnd('/')}/oauth2/v3/userinfo"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to fetch Google profile (HTTP ${response.code})")
            }
            val dto = json.decodeFromString(GoogleUserInfoDto.serializer(), bodyText)
            val email = dto.email?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Google profile missing email permission")
            return GoogleUserInfo(
                email = email,
                displayName = dto.name?.takeIf { it.isNotBlank() },
                photoUrl = dto.picture?.takeIf { it.isNotBlank() },
            )
        }
    }

    private fun savePendingSession(session: PkcePendingSession) {
        inMemoryPkce = session
        val prefs = appContext.getSharedPreferences(PKCE_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("v", session.codeVerifier)
            .putString("s", session.state)
            .putString("r", session.redirectUri)
            .putString("c", session.clientId)
            .apply()
    }

    private fun loadAndClearPendingSession(): PkcePendingSession? {
        val mem = inMemoryPkce
        inMemoryPkce = null
        val prefs = appContext.getSharedPreferences(PKCE_PREFS_NAME, Context.MODE_PRIVATE)
        val restored = mem ?: run {
            val v = prefs.getString("v", null)
            val s = prefs.getString("s", null)
            val r = prefs.getString("r", null)
            val c = prefs.getString("c", null)
            if (v != null && s != null && r != null && c != null) {
                PkcePendingSession(v, s, r, c)
            } else {
                null
            }
        }
        prefs.edit().clear().apply()
        return restored
    }

    private fun clearPendingSession() {
        inMemoryPkce = null
        appContext.getSharedPreferences(PKCE_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun generateUrlSafeRandom(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private data class PkcePendingSession(
        val codeVerifier: String,
        val state: String,
        val redirectUri: String,
        val clientId: String,
    )

    @Serializable
    private data class GoogleTokenResponseDto(
        @SerialName("access_token") val accessToken: String,
        @SerialName("expires_in") val expiresInSeconds: Long = 3600L,
        @SerialName("refresh_token") val refreshToken: String? = null,
    )

    @Serializable
    private data class GoogleUserInfoDto(
        @SerialName("sub") val sub: String? = null,
        @SerialName("email") val email: String? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("picture") val picture: String? = null,
    )

    companion object {
        private const val DEFAULT_OAUTH_BASE = "https://oauth2.googleapis.com"
        private const val DEFAULT_API_BASE = "https://www.googleapis.com"
        private const val PKCE_PREFS_NAME = "triack_google_oauth_pkce"
        private val EXPIRY_BUFFER_MILLIS = TimeUnit.SECONDS.toMillis(60)

        const val SCOPES =
            "openid profile email https://www.googleapis.com/auth/drive.appdata"
    }
}
