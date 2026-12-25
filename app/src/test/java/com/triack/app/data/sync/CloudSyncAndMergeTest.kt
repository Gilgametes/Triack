package com.triack.app.data.sync

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.triack.app.data.auth.GoogleOAuthDeepLinkBus
import com.triack.app.data.auth.GoogleOAuthManager
import com.triack.app.data.local.TriackDatabase
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.SyncApiKeysPayload
import com.triack.app.domain.sync.SyncLogPayload
import com.triack.app.domain.sync.SyncMediaBundlePayload
import com.triack.app.domain.sync.SyncMediaPayload
import com.triack.app.domain.sync.SyncProfilePayload
import com.triack.app.domain.sync.SyncStatusPayload
import com.triack.app.domain.sync.TriackBackupPayload
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudSyncAndMergeTest {

    private lateinit var authServer: MockWebServer
    private lateinit var driveServer: MockWebServer
    private lateinit var db: TriackDatabase
    private lateinit var repoScope: CoroutineScope
    private lateinit var fakeVault: FakeVault
    private lateinit var fakePrefs: FakePrefsStore
    private lateinit var oauthManager: GoogleOAuthManager
    private lateinit var driveClient: GoogleDriveAppDataSyncClient
    private lateinit var syncRepo: LocalFirstCloudSyncRepository

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        authServer = MockWebServer().apply { start() }
        driveServer = MockWebServer().apply { start() }
        db = Room.inMemoryDatabaseBuilder(context, TriackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        fakeVault = FakeVault(
            ApiCredentialsSnapshot(
                tmdbApiKey = "secret_tmdb_123",
                googleClientIdOverride = "test-client-123.apps.googleusercontent.com",
                isLoaded = true,
            ),
        )
        fakePrefs = FakePrefsStore()

        val httpClient = OkHttpClient.Builder().build()
        oauthManager = GoogleOAuthManager(
            appContext = context,
            okHttpClient = httpClient,
            secureKeyStore = fakeVault,
            json = json,
            ioDispatcher = Dispatchers.Unconfined,
            authEndpointBase = authServer.url("/").toString(),
            userInfoEndpointBase = authServer.url("/").toString(),
        )
        driveClient = GoogleDriveAppDataSyncClient(
            okHttpClient = httpClient,
            json = json,
            ioDispatcher = Dispatchers.Unconfined,
            driveV3BaseUrl = driveServer.url("/drive/v3").toString(),
            driveUploadV3BaseUrl = driveServer.url("/upload/drive/v3").toString(),
        )
        syncRepo = LocalFirstCloudSyncRepository(
            database = db,
            trackingDao = db.trackingDao(),
            userPreferencesStore = fakePrefs,
            secureKeyStore = fakeVault,
            googleOAuthManager = oauthManager,
            driveSyncClient = driveClient,
            json = json,
            applicationScope = repoScope,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun tearDown() {
        repoScope.cancel()
        authServer.shutdown()
        driveServer.shutdown()
        db.close()
    }

    @Test
    fun `TriackSyncMerger merges by newest timestamp per title and omits API keys by default`() {
        val olderLocal = TriackBackupPayload(
            exportedAtEpochMillis = 1000L,
            profile = SyncProfilePayload(
                updatedAtEpochMillis = 1000L,
                displayName = "Reader",
                yearlyGoalTarget = 25,
            ),
            library = listOf(
                SyncMediaBundlePayload(
                    media = SyncMediaPayload("m1", "1", "TMDB", "TV", "Severance", totalUnits = 19),
                    status = SyncStatusPayload("m1", TrackingState.IN_PROGRESS.name, currentUnit = 4, lastInteractedAtEpochMillis = 1000L),
                    logs = listOf(SyncLogPayload("m1", 4, 1, 1, 50, 1000L)),
                ),
                SyncMediaBundlePayload(
                    media = SyncMediaPayload("m_local_only", "l1", "LOCAL", "BOOK", "Dune", totalUnits = 30),
                    status = SyncStatusPayload("m_local_only", TrackingState.IN_PROGRESS.name, currentUnit = 5, lastInteractedAtEpochMillis = 900L),
                ),
            ),
            apiKeys = SyncApiKeysPayload(tmdbApiKey = "secret_tmdb_123"),
        )

        val newerRemote = TriackBackupPayload(
            exportedAtEpochMillis = 2000L,
            profile = SyncProfilePayload(
                updatedAtEpochMillis = 2000L,
                displayName = "Alex",
                yearlyGoalTarget = 50,
                favoriteMediaIds = listOf("m1"),
            ),
            library = listOf(
                SyncMediaBundlePayload(
                    media = SyncMediaPayload("m1", "1", "TMDB", "TV", "Severance", totalUnits = 19),
                    status = SyncStatusPayload("m1", TrackingState.IN_PROGRESS.name, currentUnit = 8, notes = "Peak scifi", lastInteractedAtEpochMillis = 2000L),
                    logs = listOf(SyncLogPayload("m1", 8, 1, 1, 50, 2000L)),
                ),
            ),
        )

        val mergedDefault = TriackSyncMerger.merge(
            local = olderLocal,
            remote = newerRemote,
            includeApiKeys = false,
            nowEpochMillis = 3000L,
        )

        assertNull(mergedDefault.apiKeys)
        assertEquals(2, mergedDefault.library.size)
        val mergedSeverance = mergedDefault.library.first { it.media.id == "m1" }
        assertEquals(8, mergedSeverance.status.currentUnit)
        assertEquals("Peak scifi", mergedSeverance.status.notes)
        assertEquals(2, mergedSeverance.logs.size)
        assertTrue(mergedDefault.library.any { it.media.id == "m_local_only" })
        assertEquals("Alex", mergedDefault.profile.displayName)
        assertEquals(50, mergedDefault.profile.yearlyGoalTarget)

        val mergedWithKeys = TriackSyncMerger.merge(
            local = olderLocal,
            remote = newerRemote,
            includeApiKeys = true,
            nowEpochMillis = 3000L,
        )
        assertEquals("secret_tmdb_123", mergedWithKeys.apiKeys?.tmdbApiKey)
    }

    @Test
    fun `Google OAuth PKCE deep link exchanges token, syncs Drive appDataFolder, and signs out cleanly`() =
        runTest {
            // Seed a local title prior to sign-in to prove local-first merge preserves local data
            val dao = db.trackingDao()
            dao.upsertMedia(
                MediaEntity(
                    id = "ol_book_1",
                    externalId = "OL1",
                    source = MediaSource.OPEN_LIBRARY,
                    mediaType = MediaType.BOOK,
                    title = "Project Hail Mary",
                    totalUnits = 30,
                    totalPages = 496,
                    unitRuntimeMinutes = 2,
                    genres = listOf("Sci-Fi"),
                    createdAtEpochMillis = 1_700_000_000_000L,
                ),
            )
            dao.upsertTrackingStatus(
                TrackingStatusEntity(
                    mediaId = "ol_book_1",
                    state = TrackingState.IN_PROGRESS,
                    currentUnit = 100,
                    lastInteractedAtEpochMillis = 1_700_000_500_000L,
                ),
            )

            val deepLinkBus = GoogleOAuthDeepLinkBus()
            val callbackUri = Uri.parse("com.googleusercontent.apps.test-client-123:/oauth2redirect?code=auth_code_99&state=csrf_ok")
            assertTrue(deepLinkBus.dispatchIfGoogleAuthUri(callbackUri))
            oauthManager.seedPendingSessionForTest(
                codeVerifier = "pkce_verifier_sample",
                state = "csrf_ok",
                redirectUri = "com.googleusercontent.apps.test-client-123:/oauth2redirect",
                clientId = "test-client-123.apps.googleusercontent.com",
            )

            // 1. Token exchange + userinfo responses
            authServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"access_token":"goog_tok_1","expires_in":3600,"refresh_token":"goog_ref_1"}""",
                ),
            )
            authServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"sub":"123","email":"reader@gmail.com","name":"Ada Reader","picture":"https://img.example/ada.png"}""",
                ),
            )

            // 2. Drive lookup returns remote sync file, downloads it, then uploads merged payload
            val remoteCloudPayload = TriackBackupPayload(
                exportedAtEpochMillis = 1_700_000_900_000L,
                profile = SyncProfilePayload(
                    updatedAtEpochMillis = 1_700_000_900_000L,
                    displayName = "Ada Cloud",
                    yearlyGoalTarget = 40,
                ),
                library = listOf(
                    SyncMediaBundlePayload(
                        media = SyncMediaPayload("anilist_anime_1", "1", "ANILIST", "ANIME", "Frieren", totalUnits = 28),
                        status = SyncStatusPayload("anilist_anime_1", TrackingState.COMPLETED.name, currentUnit = 28, lastInteractedAtEpochMillis = 1_700_000_900_000L),
                        logs = listOf(SyncLogPayload("anilist_anime_1", 28, 1, 1, 24, 1_700_000_900_000L)),
                    ),
                ),
            )
            driveServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"files":[{"id":"drive_file_42","name":"media-tracker-sync.json"}]}""",
                ),
            )
            driveServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    json.encodeToString(TriackBackupPayload.serializer(), remoteCloudPayload),
                ),
            )
            driveServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"id":"drive_file_42","name":"media-tracker-sync.json"}""",
                ),
            )

            val result = syncRepo.handleGoogleAuthCallbackUri(callbackUri)
            assertTrue(result.isSuccess)
            assertTrue(syncRepo.syncStatusFlow.value is CloudSyncStatus.Synced)
            assertEquals("reader@gmail.com", fakePrefs.preferencesFlow.value.googleAccountEmail)
            assertEquals("goog_tok_1", fakeVault.getCredential(VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN))

            // Both local book AND cloud anime exist after local-first smart merge!
            val library = dao.observeTrackedLibrary().first()
            assertEquals(2, library.size)
            assertNotNull(dao.getMediaById("ol_book_1"))
            assertNotNull(dao.getMediaById("anilist_anime_1"))

            // Verify Drive PATCH payload excluded local API keys because includeKeysInCloudSync defaults to false
            driveServer.takeRequest() // list
            driveServer.takeRequest() // download
            val patchRequest = driveServer.takeRequest()
            val uploadedBody = patchRequest.body.readUtf8()
            assertFalse(uploadedBody.contains("secret_tmdb_123"))

            // Export JSON & re-import roundtrip keeps everything intact offline
            val jsonExport = syncRepo.exportBackupJson(includeApiKeys = false)
            assertFalse(jsonExport.contains("secret_tmdb_123"))
            assertTrue(jsonExport.contains("Project Hail Mary"))

            // Sign out clears Google tokens & status cleanly without deleting local titles
            syncRepo.signOutGoogle()
            assertEquals(CloudSyncStatus.LocalOnly, syncRepo.syncStatusFlow.value)
            assertNull(fakePrefs.preferencesFlow.value.googleAccountEmail)
            assertNull(fakeVault.getCredential(VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN))
            assertEquals(2, dao.getMediaCount())
        }

    private class FakeVault(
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
            val cleaned = value.trim().takeIf { it.isNotEmpty() }
            state.value = when (key) {
                VaultKey.TMDB_API_KEY -> state.value.copy(tmdbApiKey = cleaned)
                VaultKey.TMDB_SESSION_ID -> state.value.copy(tmdbSessionId = cleaned)
                VaultKey.TMDB_ACCOUNT_USERNAME -> state.value.copy(tmdbAccountUsername = cleaned)
                VaultKey.ANILIST_ACCESS_TOKEN -> state.value.copy(aniListAccessToken = cleaned)
                VaultKey.ANILIST_CLIENT_ID -> state.value.copy(aniListClientId = cleaned)
                VaultKey.METRON_USERNAME -> state.value.copy(metronUsername = cleaned)
                VaultKey.METRON_PASSWORD -> state.value.copy(metronPassword = cleaned)
                VaultKey.GOOGLE_BOOKS_API_KEY -> state.value.copy(googleBooksApiKey = cleaned)
                VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN -> state.value.copy(googleAccessToken = cleaned)
                VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN -> state.value.copy(googleRefreshToken = cleaned)
                VaultKey.GOOGLE_OAUTH_EXPIRES_AT -> state.value.copy(googleExpiresAtEpochMillis = cleaned?.toLongOrNull())
                VaultKey.GOOGLE_OAUTH_CLIENT_ID -> state.value.copy(googleClientIdOverride = cleaned)
            }
        }

        override suspend fun removeCredential(key: VaultKey) = saveCredential(key, "")

        override suspend fun clearAll() {
            state.value = ApiCredentialsSnapshot(isLoaded = true)
        }
    }

    private class FakePrefsStore : UserPreferencesStore {
        private val state = MutableStateFlow(UserPreferencesSnapshot(isLoaded = true))
        override val preferencesFlow: StateFlow<UserPreferencesSnapshot> = state

        override suspend fun awaitInitialized() = Unit

        override suspend fun setSelectedHomeCategory(category: HomeDiscoveryCategory) {
            state.value = state.value.copy(selectedHomeCategory = category)
        }

        override suspend fun setDefaultHomeCategory(category: HomeDiscoveryCategory) {
            state.value = state.value.copy(defaultHomeCategory = category)
        }

        override suspend fun setLibraryLayoutMode(layoutMode: LibraryLayoutMode) {
            state.value = state.value.copy(libraryLayoutMode = layoutMode)
        }

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun updateProfile(
            displayName: String,
            handle: String,
            bio: String,
            avatarUrl: String?,
        ) {
            state.value = state.value.copy(
                displayName = displayName,
                handle = handle,
                bio = bio,
                avatarUrl = avatarUrl,
            )
        }

        override suspend fun setFavoriteMediaIds(ids: List<String>) {
            state.value = state.value.copy(favoriteMediaIds = ids.take(4).toImmutableList())
        }

        override suspend fun setYearlyGoalTarget(target: Int) {
            state.value = state.value.copy(yearlyGoalTarget = target)
        }

        override suspend fun setIncludeKeysInCloudSync(enabled: Boolean) {
            state.value = state.value.copy(includeKeysInCloudSync = enabled)
        }

        override suspend fun updateGoogleSyncAccount(
            email: String?,
            displayName: String?,
            photoUrl: String?,
            lastSyncedAtEpochMillis: Long?,
        ) {
            state.value = state.value.copy(
                googleAccountEmail = email,
                googleAccountName = displayName,
                googleAccountPhotoUrl = photoUrl,
                lastSyncedAtEpochMillis = lastSyncedAtEpochMillis,
            )
        }

        override suspend fun setLastSyncedAt(epochMillis: Long) {
            state.value = state.value.copy(lastSyncedAtEpochMillis = epochMillis)
        }
    }
}
