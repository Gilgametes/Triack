package com.triack.app.data.remote.interceptor

import com.triack.app.BuildConfig
import com.triack.app.data.remote.ApiHosts
import com.triack.app.domain.security.SecureKeyStore
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.Response

@Singleton
class AuthInterceptor @Inject constructor(
    private val secureKeyStore: SecureKeyStore,
) : Interceptor {

    internal var enforceHttps: Boolean = true

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val url = original.url

        if (enforceHttps && !url.isHttps) {
            throw IOException("Refusing cleartext HTTP request to host: ${url.host}")
        }

        // O(1) non-blocking read from StateFlow cache; zero disk I/O on OkHttp threads.
        val snapshot = secureKeyStore.credentialsFlow.value
        val host = url.host.lowercase()
        val requestBuilder = original.newBuilder()

        when {
            host == ApiHosts.TMDB_API || host.endsWith(".${ApiHosts.TMDB_API}") -> {
                val tmdbKey = snapshot.tmdbApiKey?.takeIf { it.isNotBlank() }
                    ?: BuildConfig.TMDB_API_KEY.trim().takeIf { it.isNotBlank() }
                if (!tmdbKey.isNullOrBlank() && url.queryParameter("api_key").isNullOrBlank()) {
                    val authedUrl = url.newBuilder()
                        .addQueryParameter("api_key", tmdbKey)
                        .build()
                    requestBuilder.url(authedUrl)
                }
            }

            host == ApiHosts.ANILIST_GRAPHQL || host.endsWith(".${ApiHosts.ANILIST_GRAPHQL}") -> {
                val aniListToken = snapshot.aniListAccessToken
                if (!aniListToken.isNullOrBlank() && original.header("Authorization").isNullOrBlank()) {
                    requestBuilder.header("Authorization", "Bearer $aniListToken")
                }
            }

            host == ApiHosts.METRON_API || host.endsWith(".${ApiHosts.METRON_API}") -> {
                if (original.header("User-Agent").isNullOrBlank()) {
                    requestBuilder.header("User-Agent", METRON_USER_AGENT)
                }
                val username = snapshot.metronUsername
                val password = snapshot.metronPassword
                if (!username.isNullOrBlank() &&
                    !password.isNullOrBlank() &&
                    original.header("Authorization").isNullOrBlank()
                ) {
                    requestBuilder.header("Authorization", Credentials.basic(username, password))
                }
            }

            host == ApiHosts.GOOGLE_BOOKS_API && url.encodedPath.startsWith("/books/") -> {
                val booksKey = snapshot.googleBooksApiKey
                if (!booksKey.isNullOrBlank() && url.queryParameter("key").isNullOrBlank()) {
                    val authedUrl = url.newBuilder()
                        .addQueryParameter("key", booksKey)
                        .build()
                    requestBuilder.url(authedUrl)
                }
            }
        }

        return chain.proceed(requestBuilder.build())
    }

    private companion object {
        const val METRON_USER_AGENT = "Triack/1.0 (Android)"
    }
}
