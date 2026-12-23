package com.triack.app.domain.security

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

enum class VaultKey(
    val storageKey: String,
    val label: String,
) {
    TMDB_API_KEY("vault_tmdb_api_key", "TMDB API Key"),
    ANILIST_ACCESS_TOKEN("vault_anilist_access_token", "AniList OAuth Token"),
    ANILIST_CLIENT_ID("vault_anilist_client_id", "AniList Client ID"),
    METRON_USERNAME("vault_metron_username", "Metron Username"),
    METRON_PASSWORD("vault_metron_password", "Metron Password"),
    GOOGLE_BOOKS_API_KEY("vault_google_books_api_key", "Google Books API Key"),
    ;
}

@Immutable
data class ApiCredentialsSnapshot(
    val tmdbApiKey: String? = null,
    val aniListAccessToken: String? = null,
    val aniListClientId: String? = null,
    val metronUsername: String? = null,
    val metronPassword: String? = null,
    val googleBooksApiKey: String? = null,
    val isLoaded: Boolean = false,
) {
    val hasTmdbKey: Boolean
        get() = !tmdbApiKey.isNullOrBlank()

    val hasAniListToken: Boolean
        get() = !aniListAccessToken.isNullOrBlank()

    val hasAniListClientId: Boolean
        get() = !aniListClientId.isNullOrBlank()

    val hasMetronCredentials: Boolean
        get() = !metronUsername.isNullOrBlank() && !metronPassword.isNullOrBlank()

    val hasGoogleBooksKey: Boolean
        get() = !googleBooksApiKey.isNullOrBlank()

    override fun toString(): String =
        "ApiCredentialsSnapshot(" +
            "hasTmdbKey=$hasTmdbKey, " +
            "hasAniListToken=$hasAniListToken, " +
            "hasAniListClientId=$hasAniListClientId, " +
            "hasMetronCredentials=$hasMetronCredentials, " +
            "hasGoogleBooksKey=$hasGoogleBooksKey, " +
            "isLoaded=$isLoaded)"
}

interface SecureKeyStore {
    val credentialsFlow: StateFlow<ApiCredentialsSnapshot>

    suspend fun awaitInitialized()

    suspend fun getCredential(key: VaultKey): String?

    suspend fun saveCredential(key: VaultKey, value: String)

    suspend fun removeCredential(key: VaultKey)

    suspend fun clearAll()
}
