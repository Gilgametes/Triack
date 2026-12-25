package com.triack.app.core.designsystem

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.apollographql.apollo.ApolloClient
import com.triack.app.core.designsystem.audio.SoundProfile
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.audio.TriackSoundSynthesizer
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.AniListOAuthManager
import com.triack.app.data.auth.GlobalAuthCallbackCoordinator
import com.triack.app.data.auth.GoogleOAuthDeepLinkBus
import com.triack.app.data.auth.TmdbAuthState
import com.triack.app.data.auth.TmdbDeepLinkBus
import com.triack.app.data.auth.TmdbOAuthManager
import com.triack.app.data.local.TriackDatabase
import com.triack.app.data.preferences.DataStoreUserPreferencesStore
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.CardCornerStyle
import com.triack.app.domain.preferences.GlassIntensity
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.MotionPreference
import com.triack.app.domain.preferences.TriackStartTab
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class TriackSoundAndCustomizationTest {

    private lateinit var tempDir: File
    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        tempDir = File(context.cacheDir, "prefs_test_${UUID.randomUUID()}").apply { mkdirs() }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        scope.cancel()
        tempDir.deleteRecursively()
    }

    @Test
    fun `TriackSoundSynthesizer emits valid PCM16 RIFF WAV across profiles and distinct timbres`() {
        val crystalClick = TriackSoundSynthesizer.generateWavBytes(
            TriackSoundEffect.CLICK,
            SoundProfile.CRYSTAL,
        )
        val mechClick = TriackSoundSynthesizer.generateWavBytes(
            TriackSoundEffect.CLICK,
            SoundProfile.MECHANICAL,
        )
        val completeChime = TriackSoundSynthesizer.generateWavBytes(
            TriackSoundEffect.COMPLETE,
            SoundProfile.AMBIENT,
        )
        val silentBytes = TriackSoundSynthesizer.generateWavBytes(
            TriackSoundEffect.COMPLETE,
            SoundProfile.SILENT,
        )

        // RIFF WAVE header validation
        assertEquals("RIFF", crystalClick.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals("WAVE", crystalClick.copyOfRange(8, 12).toString(Charsets.US_ASCII))
        assertEquals("fmt ", crystalClick.copyOfRange(12, 16).toString(Charsets.US_ASCII))
        assertEquals("data", crystalClick.copyOfRange(36, 40).toString(Charsets.US_ASCII))

        assertTrue(completeChime.size > crystalClick.size)
        assertTrue(silentBytes.size < crystalClick.size)
        assertFalse(crystalClick.contentEquals(mechClick))
    }

    @Test
    fun `DataStoreUserPreferencesStore persists deep customization options and restores defaults cleanly`() =
        runBlocking {
            withTimeout(5_000L) {
                val dataStore = PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempDir, "customization.preferences_pb") },
                )
                val store = DataStoreUserPreferencesStore(
                    dataStore = dataStore,
                    applicationScope = scope,
                    ioDispatcher = Dispatchers.IO,
                )
                store.awaitInitialized()

                store.setAccentPreset(AccentPreset.GLACIER)
                store.setGlassIntensity(GlassIntensity.FROSTED)
                store.setCardCornerStyle(CardCornerStyle.PILLOWY)
                store.setMotionPreference(MotionPreference.FULL)
                store.setStartTab(TriackStartTab.LIBRARY)
                store.setGridColumnCount(9) // Expect clamp to 4
                store.setShowDockLabels(false)
                store.setSoundProfile(SoundProfile.MECHANICAL)
                store.setSoundVolume(1.4f) // Expect clamp to 1.0
                store.setSoundEffectsEnabled(false)
                store.setHapticsEnabled(false)
                store.setThemeMode(AppThemeMode.LIGHT)
                store.setLibraryLayoutMode(LibraryLayoutMode.POSTER_GRID)
                store.setDefaultHomeCategory(HomeDiscoveryCategory.BOOKS)

                val updated = store.preferencesFlow.value
                assertTrue(updated.isLoaded)
                assertEquals(AccentPreset.GLACIER, updated.accentPreset)
                assertEquals(GlassIntensity.FROSTED, updated.glassIntensity)
                assertEquals(CardCornerStyle.PILLOWY, updated.cardCornerStyle)
                assertEquals(MotionPreference.FULL, updated.motionPreference)
                assertEquals(TriackStartTab.LIBRARY, updated.startTab)
                assertEquals(4, updated.gridColumnCount)
                assertFalse(updated.showDockLabels)
                assertEquals(SoundProfile.MECHANICAL, updated.soundProfile)
                assertEquals(1.0f, updated.soundVolume)
                assertFalse(updated.soundEffectsEnabled)
                assertFalse(updated.hapticsEnabled)
                assertEquals(AppThemeMode.LIGHT, updated.themeMode)

                store.resetCustomizationDefaults()
                val reset = store.preferencesFlow.value
                assertEquals(AppThemeMode.DARK, reset.themeMode)
                assertEquals(AccentPreset.VOLT, reset.accentPreset)
                assertEquals(GlassIntensity.LIQUID_CRYSTAL, reset.glassIntensity)
                assertEquals(CardCornerStyle.BALANCED, reset.cardCornerStyle)
                assertEquals(3, reset.gridColumnCount)
                assertTrue(reset.showDockLabels)
                assertEquals(SoundProfile.CRYSTAL, reset.soundProfile)
                assertTrue(reset.soundEffectsEnabled)
                assertTrue(reset.hapticsEnabled)
            }
        }

    @Test
    fun `GlobalAuthCallbackCoordinator coordinates AniList and TMDB website redirects into stored credentials`() =
        runBlocking {
            val aniServer = MockWebServer().apply { start() }
            val tmdbServer = MockWebServer().apply { start() }
            try {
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
                val apollo = ApolloClient.Builder()
                    .serverUrl(aniServer.url("/").toString())
                    .build()

                val vault = InMemoryVault()
                val aniBus = AniListDeepLinkBus()
                val tmdbBus = TmdbDeepLinkBus()
                val googleBus = GoogleOAuthDeepLinkBus()

                val coordinator = GlobalAuthCallbackCoordinator(
                    aniListDeepLinkBus = aniBus,
                    aniListOAuthManager = AniListOAuthManager(aniBus, apollo, vault),
                    tmdbDeepLinkBus = tmdbBus,
                    tmdbOAuthManager = TmdbOAuthManager(tmdbBus, tmdbService, vault, Dispatchers.IO),
                    googleOAuthDeepLinkBus = googleBus,
                    cloudSyncRepository = NoOpSyncRepo(),
                    applicationScope = scope,
                )
                coordinator.ensureStarted()

                aniServer.enqueue(
                    MockResponse().setResponseCode(200).setBody(
                        """{"data":{"Viewer":{"id":1,"name":"Cinephile","avatar":{"large":null,"medium":null}}}}""",
                    ),
                )
                tmdbServer.enqueue(
                    MockResponse().setResponseCode(200).setBody(
                        """{"success":true,"session_id":"sess_live_42"}""",
                    ),
                )
                tmdbServer.enqueue(
                    MockResponse().setResponseCode(200).setBody(
                        """{"id":77,"username":"film_buff","name":"Film Buff"}""",
                    ),
                )

                assertTrue(aniBus.dispatchIfAniListAuthUri(Uri.parse("triack://auth/anilist#access_token=ani_tok_77")))
                assertTrue(tmdbBus.dispatchIfTmdbAuthUri(Uri.parse("triack://auth/tmdb?request_token=req_1&approved=true")))

                val aniResult = withTimeout(5_000L) {
                    coordinator.aniListState.first {
                        it is AniListAuthState.Connected || it is AniListAuthState.Error
                    }
                }
                val tmdbResult = withTimeout(5_000L) {
                    coordinator.tmdbState.first {
                        it is TmdbAuthState.Connected || it is TmdbAuthState.Error
                    }
                }

                assertTrue("Expected Connected AniList state but was $aniResult", aniResult is AniListAuthState.Connected)
                assertTrue("Expected Connected TMDB state but was $tmdbResult", tmdbResult is TmdbAuthState.Connected)
                assertEquals("ani_tok_77", vault.getCredential(VaultKey.ANILIST_ACCESS_TOKEN))
                assertEquals("sess_live_42", vault.getCredential(VaultKey.TMDB_SESSION_ID))
                assertEquals("film_buff", vault.getCredential(VaultKey.TMDB_ACCOUNT_USERNAME))
                assertEquals("film_buff", (tmdbResult as TmdbAuthState.Connected).username)
            } finally {
                aniServer.shutdown()
                tmdbServer.shutdown()
            }
        }

    private class InMemoryVault : SecureKeyStore {
        private val flow = MutableStateFlow(ApiCredentialsSnapshot(tmdbApiKey = "tmdb_key", isLoaded = true))
        override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> = flow
        private val map = mutableMapOf<VaultKey, String>()

        override suspend fun awaitInitialized() = Unit
        override suspend fun getCredential(key: VaultKey): String? = map[key]
        override suspend fun saveCredential(key: VaultKey, value: String) {
            map[key] = value
            if (key == VaultKey.TMDB_SESSION_ID) flow.value = flow.value.copy(tmdbSessionId = value)
            if (key == VaultKey.ANILIST_ACCESS_TOKEN) flow.value = flow.value.copy(aniListAccessToken = value)
        }

        override suspend fun removeCredential(key: VaultKey) {
            map.remove(key)
        }

        override suspend fun clearAll() = map.clear()
    }

    private class NoOpSyncRepo : CloudSyncRepository {
        override val syncStatusFlow: StateFlow<CloudSyncStatus> = MutableStateFlow(CloudSyncStatus.LocalOnly)
        override fun resolveConfiguredGoogleClientId(): String = ""
        override suspend fun launchGoogleSignIn(context: Context): GoogleAuthLaunchResult =
            GoogleAuthLaunchResult.MissingClientId

        override suspend fun handleGoogleAuthCallbackUri(uri: Uri): Result<CloudSyncStatus.Synced> =
            Result.success(CloudSyncStatus.Synced(1L))

        override suspend fun syncNow(): Result<CloudSyncStatus.Synced> = Result.success(CloudSyncStatus.Synced(1L))
        override suspend fun signOutGoogle() = Unit
        override suspend fun exportBackupJson(includeApiKeys: Boolean): String = "{}"
        override suspend fun importBackupJson(rawJson: String): Result<Int> = Result.success(0)
    }
}
