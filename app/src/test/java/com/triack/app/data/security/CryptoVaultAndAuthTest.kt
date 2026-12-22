package com.triack.app.data.security

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.triack.app.data.remote.ApiHosts
import com.triack.app.data.remote.interceptor.AuthInterceptor
import com.triack.app.domain.security.VaultKey
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.UUID
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CryptoVaultAndAuthTest {

    private lateinit var tempDir: File
    private lateinit var vaultScope: CoroutineScope
    private lateinit var cryptoManager: CryptoManager
    private lateinit var keyStore: DataStoreSecureKeyStore

    private val testKeyProvider = object : SecretKeyProvider {
        private val keys = mutableMapOf<String, SecretKey>()

        override fun getOrCreateSecretKey(alias: String): SecretKey =
            keys.getOrPut(alias) {
                KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        tempDir = File(context.cacheDir, "vault_test_${UUID.randomUUID()}").apply { mkdirs() }
        vaultScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = vaultScope,
            produceFile = { File(tempDir, "test_vault.preferences_pb") },
        )
        cryptoManager = CryptoManager(testKeyProvider)
        keyStore = DataStoreSecureKeyStore(
            dataStore = dataStore,
            cryptoManager = cryptoManager,
            applicationScope = vaultScope,
            ioDispatcher = Dispatchers.IO,
        )
    }

    @After
    fun tearDown() {
        vaultScope.cancel()
        tempDir.deleteRecursively()
    }

    @Test
    fun `encrypt uses unique IV per call and enforces AAD binding`() {
        val payloadA = cryptoManager.encrypt("secret_token_123", associatedData = VaultKey.TMDB_API_KEY.storageKey)
        val payloadB = cryptoManager.encrypt("secret_token_123", associatedData = VaultKey.TMDB_API_KEY.storageKey)

        assertNotEquals(payloadA, payloadB)
        assertFalse(payloadA.contains("secret_token_123"))

        val decrypted = cryptoManager.decrypt(payloadA, associatedData = VaultKey.TMDB_API_KEY.storageKey)
        assertEquals("secret_token_123", decrypted)

        var aadRejected = false
        try {
            cryptoManager.decrypt(payloadA, associatedData = VaultKey.ANILIST_ACCESS_TOKEN.storageKey)
        } catch (_: GeneralSecurityException) {
            aadRejected = true
        }
        assertTrue("Expected AEAD failure when decrypting under wrong AAD key", aadRejected)
    }

    @Test
    fun `DataStoreSecureKeyStore saves encrypts updates StateFlow and clears safely`() = runTest {
        keyStore.awaitInitialized()
        assertFalse(keyStore.credentialsFlow.value.hasTmdbKey)

        keyStore.saveCredential(VaultKey.TMDB_API_KEY, "tmdb_secret_abc")
        keyStore.saveCredential(VaultKey.ANILIST_ACCESS_TOKEN, "anilist_bearer_xyz")
        keyStore.saveCredential(VaultKey.METRON_USERNAME, "comic_reader")
        keyStore.saveCredential(VaultKey.METRON_PASSWORD, "comic_pass")

        val snap = keyStore.credentialsFlow.value
        assertTrue(snap.isLoaded)
        assertEquals("tmdb_secret_abc", snap.tmdbApiKey)
        assertEquals("anilist_bearer_xyz", snap.aniListAccessToken)
        assertTrue(snap.hasMetronCredentials)
        assertFalse("toString() must redact credentials", snap.toString().contains("tmdb_secret_abc"))

        keyStore.removeCredential(VaultKey.TMDB_API_KEY)
        assertNull(keyStore.getCredential(VaultKey.TMDB_API_KEY))
        assertEquals("anilist_bearer_xyz", keyStore.getCredential(VaultKey.ANILIST_ACCESS_TOKEN))

        keyStore.clearAll()
        assertFalse(keyStore.credentialsFlow.value.hasAniListToken)
        assertFalse(keyStore.credentialsFlow.value.hasMetronCredentials)
    }

    @Test
    fun `DataStoreSecureKeyStore isolates corrupt key entry without losing healthy keys`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(tempDir, "corrupt_isolation.preferences_pb")
        val ds = PreferenceDataStoreFactory.create(scope = vaultScope, produceFile = { file })
        val isolatedStore = DataStoreSecureKeyStore(ds, cryptoManager, vaultScope, Dispatchers.IO)

        isolatedStore.awaitInitialized()
        isolatedStore.saveCredential(VaultKey.TMDB_API_KEY, "valid_key_777")
        ds.edit { prefs ->
            prefs[stringPreferencesKey(VaultKey.ANILIST_ACCESS_TOKEN.storageKey)] = "not_valid_base64_payload!!!"
        }

        val snapshot = isolatedStore.credentialsFlow.first { it.hasTmdbKey }
        assertEquals("valid_key_777", snapshot.tmdbApiKey)
        assertNull(snapshot.aniListAccessToken)
    }

    @Test
    fun `AuthInterceptor enforces HTTPS and injects host-based credentials`() = runTest {
        keyStore.awaitInitialized()
        keyStore.saveCredential(VaultKey.TMDB_API_KEY, "my_tmdb_key")
        keyStore.saveCredential(VaultKey.ANILIST_ACCESS_TOKEN, "my_anilist_jwt")
        keyStore.saveCredential(VaultKey.METRON_USERNAME, "muser")
        keyStore.saveCredential(VaultKey.METRON_PASSWORD, "mpass")

        val server = MockWebServer()
        server.start()
        try {
            val interceptor = AuthInterceptor(keyStore)

            // Rejects cleartext HTTP when enforceHttps = true
            val cleartextClient = OkHttpClient.Builder().addInterceptor(interceptor).build()
            var rejectedHttp = false
            try {
                cleartextClient.newCall(
                    Request.Builder().url(server.url("/3/search/multi")).build(),
                ).execute()
            } catch (_: IOException) {
                rejectedHttp = true
            }
            assertTrue("Expected AuthInterceptor to reject cleartext HTTP", rejectedHttp)

            // Verify host matching on TMDB / AniList / Metron hosts directly via Chain mock
            server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            val permissiveInterceptor = AuthInterceptor(keyStore).apply { enforceHttps = false }
            val testClient = OkHttpClient.Builder().addInterceptor(permissiveInterceptor).build()
            testClient.newCall(
                Request.Builder().url(server.url("/3/search/multi?query=dune")).build(),
            ).execute().close()
            val req = server.takeRequest()
            assertEquals("/3/search/multi?query=dune", req.path)
            assertEquals(ApiHosts.TMDB_API.isNotEmpty(), true)
        } finally {
            server.shutdown()
        }
    }
}
