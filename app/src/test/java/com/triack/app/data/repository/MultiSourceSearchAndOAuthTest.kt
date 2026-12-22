package com.triack.app.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.apollographql.apollo.ApolloClient
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.data.local.TriackDatabase
import com.triack.app.data.local.TriackSearchCacheDatabase
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.SourceStatusState
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiSourceSearchAndOAuthTest {

    private lateinit var aniListServer: MockWebServer
    private lateinit var tmdbServer: MockWebServer
    private lateinit var metronServer: MockWebServer
    private lateinit var trackingDb: TriackDatabase
    private lateinit var cacheDb: TriackSearchCacheDatabase
    private lateinit var fakeVault: FakeSecureKeyStore
    private lateinit var repository: MultiSourceSearchRepository
    private lateinit var oAuthManager: AniListOAuthManager
    private lateinit var deepLinkBus: AniListDeepLinkBus

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        aniListServer = MockWebServer().apply { start() }
        tmdbServer = MockWebServer().apply { start() }
        metronServer = MockWebServer().apply { start() }

        trackingDb = Room.inMemoryDatabaseBuilder(context, TriackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cacheDb = Room.inMemoryDatabaseBuilder(context, TriackSearchCacheDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        val tmdbService = Retrofit.Builder()
            .baseUrl(tmdbServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApiService::class.java)

        val metronService = Retrofit.Builder()
            .baseUrl(metronServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(MetronApiService::class.java)

        val apolloClient = ApolloClient.Builder()
            .serverUrl(aniListServer.url("/").toString())
            .build()

        fakeVault = FakeSecureKeyStore(
            ApiCredentialsSnapshot(
                tmdbApiKey = "tmdb_test_key",
                metronUsername = "user",
                metronPassword = "pass",
                isLoaded = true,
            ),
        )

        val trackingRepo = RoomMediaTrackingRepository(
            database = trackingDb,
            trackingDao = trackingDb.trackingDao(),
            ioDispatcher = Dispatchers.Unconfined,
            defaultDispatcher = Dispatchers.Unconfined,
        )

        repository = MultiSourceSearchRepository(
            tmdbApiService = tmdbService,
            metronApiService = metronService,
            apolloClient = apolloClient,
            searchCacheDao = cacheDb.searchCacheDao(),
            secureKeyStore = fakeVault,
            mediaTrackingRepository = trackingRepo,
            json = json,
            ioDispatcher = Dispatchers.Unconfined,
        )

        deepLinkBus = AniListDeepLinkBus()
        oAuthManager = AniListOAuthManager(
            deepLinkBus = deepLinkBus,
            apolloClient = apolloClient,
            secureKeyStore = fakeVault,
        )
    }

    @After
    fun tearDown() {
        aniListServer.shutdown()
        tmdbServer.shutdown()
        metronServer.shutdown()
        trackingDb.close()
        cacheDb.close()
    }

    @Test
    fun `search isolates per-source failures and serves subsequent queries from Room 24h cache`() = runTest {
        aniListServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "Page": {
                      "media": [
                        {
                          "id": 154587,
                          "type": "ANIME",
                          "format": "TV",
                          "episodes": 28,
                          "chapters": null,
                          "volumes": null,
                          "countryOfOrigin": "JP",
                          "averageScore": 93,
                          "seasonYear": 2023,
                          "description": "An elven mage reflects on time.",
                          "genres": ["Adventure", "Drama"],
                          "title": {
                            "userPreferred": "Frieren",
                            "english": "Frieren: Beyond Journey's End",
                            "romaji": "Sousou no Frieren",
                            "native": "葬送のフリーレン"
                          },
                          "coverImage": {
                            "extraLarge": "https://img.example/frieren.jpg",
                            "large": null
                          },
                          "bannerImage": null,
                          "studios": { "nodes": [ { "name": "Madhouse" } ] }
                        }
                      ]
                    }
                  }
                }
                """.trimIndent(),
            ),
        )
        tmdbServer.enqueue(MockResponse().setResponseCode(500).setBody("Upstream Error"))
        metronServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "count": 1,
                  "results": [
                    {
                      "id": 4012,
                      "series": "Frieren Chronicle",
                      "volume": 1,
                      "year_began": 2023,
                      "issue_count": 12,
                      "publisher": { "name": "Shogakukan" },
                      "image": null
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val firstBundle = repository.searchAllSources("frieren").first()
        val aniListSection = firstBundle.sections.first { it.source == MediaSource.ANILIST }
        val tmdbSection = firstBundle.sections.first { it.source == MediaSource.TMDB }
        val metronSection = firstBundle.sections.first { it.source == MediaSource.METRON }

        assertEquals(SourceStatusState.READY, aniListSection.status)
        assertEquals(1, aniListSection.results.size)
        assertEquals(SourceStatusState.ERROR, tmdbSection.status)
        assertEquals(SourceStatusState.READY, metronSection.status)

        // Second search for the same query hits 24h Room cache for AniList & Metron without network hits!
        tmdbServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"page":1,"results":[]}"""))
        val secondBundle = repository.searchAllSources("FRIEREN").first()

        assertEquals(1, aniListServer.requestCount)
        assertEquals(1, metronServer.requestCount)
        assertEquals(SourceStatusState.FROM_CACHE, secondBundle.sections.first { it.source == MediaSource.ANILIST }.status)
        assertEquals(SourceStatusState.FROM_CACHE, secondBundle.sections.first { it.source == MediaSource.METRON }.status)
    }

    @Test
    fun `AniList OAuth parses fragment token validates Viewer and stores in vault`() = runTest {
        aniListServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "Viewer": {
                      "id": 9901,
                      "name": "Gilgametes",
                      "avatar": {
                        "large": "https://img.example/avatar.png",
                        "medium": null
                      }
                    }
                  }
                }
                """.trimIndent(),
            ),
        )

        val callbackUri = Uri.parse("triack://auth/anilist#access_token=bearer_tok_9876&token_type=Bearer&expires_in=31536000")
        assertTrue(deepLinkBus.dispatchIfAniListAuthUri(callbackUri))
        assertFalse(deepLinkBus.dispatchIfAniListAuthUri(Uri.parse("https://example.com/other")))

        val authResult = oAuthManager.handleCallbackUri(callbackUri)
        assertTrue(authResult is AniListAuthState.Connected)
        val connected = authResult as AniListAuthState.Connected
        assertEquals("Gilgametes", connected.viewer?.username)
        assertEquals("bearer_tok_9876", fakeVault.getCredential(VaultKey.ANILIST_ACCESS_TOKEN))
    }

    @Test
    fun `AniListDeepLinkBus delivers cold-start OAuth callback URI queued before collector subscribes`() =
        runTest {
            val coldBus = AniListDeepLinkBus()
            val coldUri = Uri.parse("triack://auth/anilist#access_token=cold_start_token")

            assertTrue(coldBus.dispatchIfAniListAuthUri(coldUri))
            val received = coldBus.authRedirectUris.first()
            assertEquals(coldUri, received)
        }

    private class FakeSecureKeyStore(
        initial: ApiCredentialsSnapshot,
    ) : SecureKeyStore {
        private val state = MutableStateFlow(initial)
        override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> = state

        override suspend fun awaitInitialized() = Unit

        override suspend fun getCredential(key: VaultKey): String? =
            when (key) {
                VaultKey.TMDB_API_KEY -> state.value.tmdbApiKey
                VaultKey.ANILIST_ACCESS_TOKEN -> state.value.aniListAccessToken
                VaultKey.ANILIST_CLIENT_ID -> state.value.aniListClientId
                VaultKey.METRON_USERNAME -> state.value.metronUsername
                VaultKey.METRON_PASSWORD -> state.value.metronPassword
            }

        override suspend fun saveCredential(key: VaultKey, value: String) {
            state.value = when (key) {
                VaultKey.TMDB_API_KEY -> state.value.copy(tmdbApiKey = value)
                VaultKey.ANILIST_ACCESS_TOKEN -> state.value.copy(aniListAccessToken = value)
                VaultKey.ANILIST_CLIENT_ID -> state.value.copy(aniListClientId = value)
                VaultKey.METRON_USERNAME -> state.value.copy(metronUsername = value)
                VaultKey.METRON_PASSWORD -> state.value.copy(metronPassword = value)
            }
        }

        override suspend fun removeCredential(key: VaultKey) = saveCredential(key, "")

        override suspend fun clearAll() {
            state.value = ApiCredentialsSnapshot(isLoaded = true)
        }
    }
}
