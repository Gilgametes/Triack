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
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.books.OpenLibraryApiService
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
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
import org.junit.Assert.assertNull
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
    private lateinit var openLibraryServer: MockWebServer
    private lateinit var googleBooksServer: MockWebServer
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
        openLibraryServer = MockWebServer().apply { start() }
        googleBooksServer = MockWebServer().apply { start() }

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

        val openLibraryService = Retrofit.Builder()
            .baseUrl(openLibraryServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenLibraryApiService::class.java)

        val googleBooksService = Retrofit.Builder()
            .baseUrl(googleBooksServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GoogleBooksApiService::class.java)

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
            openLibraryApiService = openLibraryService,
            googleBooksApiService = googleBooksService,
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
        openLibraryServer.shutdown()
        googleBooksServer.shutdown()
        trackingDb.close()
        cacheDb.close()
    }

    @Test
    fun `search isolates per-source failures includes OpenLibrary Books without key and caches 24h`() = runTest {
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
        openLibraryServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "numFound": 1,
                  "docs": [
                    {
                      "key": "/works/OL24382373W",
                      "title": "Frieren Travelogue",
                      "author_name": ["Kanehito Yamada"],
                      "first_publish_year": 2021,
                      "cover_i": 1234567,
                      "number_of_pages_median": 288,
                      "subject": ["Fantasy"],
                      "ratings_average": 4.6,
                      "ratings_count": 120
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
        val openLibrarySection = firstBundle.sections.first { it.source == MediaSource.OPEN_LIBRARY }
        val googleBooksSection = firstBundle.sections.first { it.source == MediaSource.GOOGLE_BOOKS }

        assertEquals(SourceStatusState.READY, aniListSection.status)
        assertEquals(SourceStatusState.ERROR, tmdbSection.status)
        assertEquals(SourceStatusState.READY, metronSection.status)
        assertEquals(SourceStatusState.READY, openLibrarySection.status)
        assertEquals(SourceStatusState.MISSING_CREDENTIALS, googleBooksSection.status)

        val bookHit = openLibrarySection.results.single()
        assertEquals(MediaType.BOOK, bookHit.mediaType)
        assertEquals(288, bookHit.totalPages)
        assertEquals("https://covers.openlibrary.org/b/id/1234567-L.jpg", bookHit.posterUrl)
        assertEquals("Kanehito Yamada", bookHit.creatorOrStudio)
        assertTrue(firstBundle.unifiedResults.any { it.mediaType == MediaType.BOOK && it.title == "Frieren Travelogue" })
        assertNull(firstBundle.unifiedResults.firstOrNull { it.creatorOrStudio == "TMDB" || it.creatorOrStudio == "Metron" })

        // Second search for the same query hits 24h Room cache without network hits for AniList, Metron & OpenLibrary!
        tmdbServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"page":1,"results":[]}"""))
        val secondBundle = repository.searchAllSources("FRIEREN").first()

        assertEquals(1, aniListServer.requestCount)
        assertEquals(1, metronServer.requestCount)
        assertEquals(1, openLibraryServer.requestCount)
        assertEquals(SourceStatusState.FROM_CACHE, secondBundle.sections.first { it.source == MediaSource.ANILIST }.status)
        assertEquals(SourceStatusState.FROM_CACHE, secondBundle.sections.first { it.source == MediaSource.OPEN_LIBRARY }.status)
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

    @Test
    fun `RemoteHomeDiscoveryRepository loads OpenLibrary books, AniList Donghua, and gates Movies when TMDB key missing`() =
        runTest {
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
            val openLibraryService = Retrofit.Builder()
                .baseUrl(openLibraryServer.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(OpenLibraryApiService::class.java)
            val googleBooksService = Retrofit.Builder()
                .baseUrl(googleBooksServer.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(GoogleBooksApiService::class.java)
            val apolloClient = ApolloClient.Builder()
                .serverUrl(aniListServer.url("/").toString())
                .build()

            val noTmdbVault = FakeSecureKeyStore(ApiCredentialsSnapshot(isLoaded = true))
            val homeRepo = RemoteHomeDiscoveryRepository(
                tmdbApiService = tmdbService,
                metronApiService = metronService,
                openLibraryApiService = openLibraryService,
                googleBooksApiService = googleBooksService,
                apolloClient = apolloClient,
                searchCacheDao = cacheDb.searchCacheDao(),
                secureKeyStore = noTmdbVault,
                json = json,
                ioDispatcher = Dispatchers.Unconfined,
            )

            // Missing TMDB key returns friendly credential gate instead of throwing
            val gatedMovies = homeRepo.loadDiscoveryFeed(com.triack.app.domain.model.HomeDiscoveryCategory.MOVIES)
            assertEquals(
                com.triack.app.presentation.search.MissingCategoryCredential.TMDB,
                gatedMovies.missingCredential,
            )

            // Books work completely free via OpenLibrary without any API key
            openLibraryServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "works": [
                        {
                          "key": "/works/OL27448W",
                          "title": "Dune",
                          "author_name": ["Frank Herbert"],
                          "first_publish_year": 1965,
                          "cover_i": 8235089,
                          "subject": ["Science Fiction"]
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            openLibraryServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "numFound": 1,
                      "docs": [
                        {
                          "key": "/works/OL45804W",
                          "title": "Project Hail Mary",
                          "author_name": ["Andy Weir"],
                          "first_publish_year": 2021,
                          "cover_i": 14567210,
                          "number_of_pages_median": 496,
                          "subject": ["Sci-Fi"],
                          "ratings_average": 4.7
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val booksFeed = homeRepo.loadDiscoveryFeed(com.triack.app.domain.model.HomeDiscoveryCategory.BOOKS)
            assertNull(booksFeed.missingCredential)
            assertTrue(booksFeed.topTenHero.any { it.title == "Dune" && it.mediaType == MediaType.BOOK })
            assertTrue(booksFeed.popularGrid.any { it.title == "Project Hail Mary" && it.totalPages == 496 })

            // Donghua resolves CN anime from AniList Discover query cleanly
            val donghuaJson = """
                {
                  "data": {
                    "Page": {
                      "media": [
                        {
                          "id": 170001,
                          "type": "ANIME",
                          "countryOfOrigin": "CN",
                          "seasonYear": 2021,
                          "episodes": 12,
                          "chapters": null,
                          "averageScore": 86,
                          "genres": ["Action", "Fantasy"],
                          "description": "Link Click story",
                          "bannerImage": "https://img.example/banner.jpg",
                          "title": {
                            "userPreferred": "Shiguang Dailiren",
                            "english": "Link Click",
                            "romaji": "Shiguang Dailiren",
                            "native": "时光代理人"
                          },
                          "coverImage": {
                            "extraLarge": "https://img.example/cover.jpg",
                            "large": null
                          },
                          "studios": {
                            "nodes": [{"name": "LAN Studio"}]
                          }
                        }
                      ]
                    }
                  }
                }
            """.trimIndent()
            aniListServer.enqueue(MockResponse().setResponseCode(200).setBody(donghuaJson))
            aniListServer.enqueue(MockResponse().setResponseCode(200).setBody(donghuaJson))
            aniListServer.enqueue(MockResponse().setResponseCode(200).setBody(donghuaJson))

            val donghuaFeed = homeRepo.loadDiscoveryFeed(com.triack.app.domain.model.HomeDiscoveryCategory.DONGHUA)
            assertTrue(donghuaFeed.topTenHero.any { it.title == "Link Click" && it.mediaType == MediaType.DONGHUA })
            assertEquals(3, aniListServer.requestCount)

            // 6h Room cache serves repeat load without issuing more HTTP calls
            val cachedDonghuaFeed = homeRepo.loadDiscoveryFeed(com.triack.app.domain.model.HomeDiscoveryCategory.DONGHUA)
            assertEquals(3, aniListServer.requestCount)
            assertTrue(cachedDonghuaFeed.topTenHero.any { it.title == "Link Click" })

            // Infinite browsing: page 2 Books returns next page without error
            openLibraryServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "numFound": 240,
                      "docs": [
                        {
                          "key": "/works/OL99001W",
                          "title": "Hyperion",
                          "author_name": ["Dan Simmons"],
                          "first_publish_year": 1989,
                          "cover_i": 8234121,
                          "number_of_pages_median": 482,
                          "subject": ["Sci-Fi"],
                          "ratings_average": 4.5
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            val page2 = homeRepo.loadCatalogPage(
                category = com.triack.app.domain.model.HomeDiscoveryCategory.BOOKS,
                page = 2,
            ).getOrThrow()
            assertEquals(2, page2.page)
            assertTrue(page2.items.any { it.title == "Hyperion" && it.mediaType == MediaType.BOOK })
            assertTrue(page2.hasMore)
        }

    @Test
    fun `TmdbOAuthManager exchanges approved website request_token for session and username`() = runTest {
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
        val tmdbBus = com.triack.app.data.auth.TmdbDeepLinkBus()
        val tmdbManager = com.triack.app.data.auth.TmdbOAuthManager(
            deepLinkBus = tmdbBus,
            tmdbApiService = tmdbService,
            secureKeyStore = fakeVault,
            ioDispatcher = Dispatchers.Unconfined,
        )

        tmdbServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"success":true,"session_id":"sess_xyz_789"}""",
            ),
        )
        tmdbServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":42,"username":"kino_watcher","name":"Kino"}""",
            ),
        )

        val callback = Uri.parse("triack://auth/tmdb?request_token=req_ok&approved=true")
        assertTrue(tmdbBus.dispatchIfTmdbAuthUri(callback))
        val connected = tmdbManager.handleCallbackUri(callback)
        assertTrue(connected is com.triack.app.data.auth.TmdbAuthState.Connected)
        assertEquals("kino_watcher", (connected as com.triack.app.data.auth.TmdbAuthState.Connected).username)
        assertEquals("sess_xyz_789", fakeVault.getCredential(VaultKey.TMDB_SESSION_ID))
        assertEquals("kino_watcher", fakeVault.getCredential(VaultKey.TMDB_ACCOUNT_USERNAME))

        val denied = tmdbManager.handleCallbackUri(
            Uri.parse("triack://auth/tmdb?request_token=req_bad&approved=false"),
        )
        assertTrue(denied is com.triack.app.data.auth.TmdbAuthState.Error)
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
                VaultKey.TMDB_SESSION_ID -> state.value.tmdbSessionId
                VaultKey.TMDB_ACCOUNT_USERNAME -> state.value.tmdbAccountUsername
                VaultKey.ANILIST_ACCESS_TOKEN -> state.value.aniListAccessToken
                VaultKey.ANILIST_CLIENT_ID -> state.value.aniListClientId
                VaultKey.METRON_USERNAME -> state.value.metronUsername
                VaultKey.METRON_PASSWORD -> state.value.metronPassword
                VaultKey.GOOGLE_BOOKS_API_KEY -> state.value.googleBooksApiKey
                VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN -> state.value.googleAccessToken
                VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN -> state.value.googleRefreshToken
                VaultKey.GOOGLE_OAUTH_EXPIRES_AT -> state.value.googleExpiresAtEpochMillis?.toString()
                VaultKey.GOOGLE_OAUTH_CLIENT_ID -> state.value.googleClientIdOverride
            }

        override suspend fun saveCredential(key: VaultKey, value: String) {
            state.value = when (key) {
                VaultKey.TMDB_API_KEY -> state.value.copy(tmdbApiKey = value)
                VaultKey.TMDB_SESSION_ID -> state.value.copy(tmdbSessionId = value)
                VaultKey.TMDB_ACCOUNT_USERNAME -> state.value.copy(tmdbAccountUsername = value)
                VaultKey.ANILIST_ACCESS_TOKEN -> state.value.copy(aniListAccessToken = value)
                VaultKey.ANILIST_CLIENT_ID -> state.value.copy(aniListClientId = value)
                VaultKey.METRON_USERNAME -> state.value.copy(metronUsername = value)
                VaultKey.METRON_PASSWORD -> state.value.copy(metronPassword = value)
                VaultKey.GOOGLE_BOOKS_API_KEY -> state.value.copy(googleBooksApiKey = value)
                VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN -> state.value.copy(googleAccessToken = value)
                VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN -> state.value.copy(googleRefreshToken = value)
                VaultKey.GOOGLE_OAUTH_EXPIRES_AT -> state.value.copy(googleExpiresAtEpochMillis = value.toLongOrNull())
                VaultKey.GOOGLE_OAUTH_CLIENT_ID -> state.value.copy(googleClientIdOverride = value)
            }
        }

        override suspend fun removeCredential(key: VaultKey) = saveCredential(key, "")

        override suspend fun clearAll() {
            state.value = ApiCredentialsSnapshot(isLoaded = true)
        }
    }
}
