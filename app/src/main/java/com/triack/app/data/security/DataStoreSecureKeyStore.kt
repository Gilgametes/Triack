package com.triack.app.data.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.triack.app.core.di.ApplicationScope
import com.triack.app.core.di.IoDispatcher
import com.triack.app.domain.security.ApiCredentialsSnapshot
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class DataStoreSecureKeyStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cryptoManager: CryptoManager,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SecureKeyStore {

    private val writeMutex = Mutex()
    private val initializedSignal = CompletableDeferred<Unit>()
    private val _credentialsFlow = MutableStateFlow(ApiCredentialsSnapshot(isLoaded = false))
    override val credentialsFlow: StateFlow<ApiCredentialsSnapshot> = _credentialsFlow.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) {
            dataStore.data
                .catch { throwable ->
                    if (throwable is IOException) {
                        emit(emptyPreferences())
                    } else {
                        throw throwable
                    }
                }
                .collect { prefs ->
                    val snapshot = decodePreferencesSnapshot(prefs)
                    _credentialsFlow.value = snapshot
                    if (!initializedSignal.isCompleted) {
                        initializedSignal.complete(Unit)
                    }
                }
        }
    }

    override suspend fun awaitInitialized() {
        initializedSignal.await()
    }

    override suspend fun getCredential(key: VaultKey): String? {
        awaitInitialized()
        return valueFromSnapshot(_credentialsFlow.value, key)
    }

    override suspend fun saveCredential(key: VaultKey, value: String) {
        val normalized = value.trim()
        if (normalized.isEmpty()) {
            removeCredential(key)
            return
        }
        withContext(ioDispatcher) {
            writeMutex.withLock {
                val encrypted = cryptoManager.encrypt(
                    plaintext = normalized,
                    associatedData = key.storageKey,
                )
                val prefKey = stringPreferencesKey(key.storageKey)
                val updatedPrefs = dataStore.edit { prefs ->
                    prefs[prefKey] = encrypted
                }
                _credentialsFlow.value = decodePreferencesSnapshot(updatedPrefs)
            }
        }
    }

    override suspend fun removeCredential(key: VaultKey) {
        withContext(ioDispatcher) {
            writeMutex.withLock {
                val prefKey = stringPreferencesKey(key.storageKey)
                val updatedPrefs = dataStore.edit { prefs ->
                    prefs.remove(prefKey)
                }
                _credentialsFlow.value = decodePreferencesSnapshot(updatedPrefs)
            }
        }
    }

    override suspend fun clearAll() {
        withContext(ioDispatcher) {
            writeMutex.withLock {
                val updatedPrefs = dataStore.edit { prefs ->
                    prefs.clear()
                }
                _credentialsFlow.value = decodePreferencesSnapshot(updatedPrefs)
            }
        }
    }

    private fun decodePreferencesSnapshot(prefs: Preferences): ApiCredentialsSnapshot {
        fun decryptKey(key: VaultKey): String? {
            val encoded = prefs[stringPreferencesKey(key.storageKey)] ?: return null
            return try {
                cryptoManager.decrypt(
                    encodedPayload = encoded,
                    associatedData = key.storageKey,
                ).takeIf { it.isNotBlank() }
            } catch (_: GeneralSecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        return ApiCredentialsSnapshot(
            tmdbApiKey = decryptKey(VaultKey.TMDB_API_KEY),
            tmdbSessionId = decryptKey(VaultKey.TMDB_SESSION_ID),
            tmdbAccountUsername = decryptKey(VaultKey.TMDB_ACCOUNT_USERNAME),
            aniListAccessToken = decryptKey(VaultKey.ANILIST_ACCESS_TOKEN),
            aniListClientId = decryptKey(VaultKey.ANILIST_CLIENT_ID),
            metronUsername = decryptKey(VaultKey.METRON_USERNAME),
            metronPassword = decryptKey(VaultKey.METRON_PASSWORD),
            googleBooksApiKey = decryptKey(VaultKey.GOOGLE_BOOKS_API_KEY),
            googleAccessToken = decryptKey(VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN),
            googleRefreshToken = decryptKey(VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN),
            googleExpiresAtEpochMillis = decryptKey(VaultKey.GOOGLE_OAUTH_EXPIRES_AT)?.toLongOrNull(),
            googleClientIdOverride = decryptKey(VaultKey.GOOGLE_OAUTH_CLIENT_ID),
            isLoaded = true,
        )
    }

    private fun valueFromSnapshot(snapshot: ApiCredentialsSnapshot, key: VaultKey): String? =
        when (key) {
            VaultKey.TMDB_API_KEY -> snapshot.tmdbApiKey
            VaultKey.TMDB_SESSION_ID -> snapshot.tmdbSessionId
            VaultKey.TMDB_ACCOUNT_USERNAME -> snapshot.tmdbAccountUsername
            VaultKey.ANILIST_ACCESS_TOKEN -> snapshot.aniListAccessToken
            VaultKey.ANILIST_CLIENT_ID -> snapshot.aniListClientId
            VaultKey.METRON_USERNAME -> snapshot.metronUsername
            VaultKey.METRON_PASSWORD -> snapshot.metronPassword
            VaultKey.GOOGLE_BOOKS_API_KEY -> snapshot.googleBooksApiKey
            VaultKey.GOOGLE_OAUTH_ACCESS_TOKEN -> snapshot.googleAccessToken
            VaultKey.GOOGLE_OAUTH_REFRESH_TOKEN -> snapshot.googleRefreshToken
            VaultKey.GOOGLE_OAUTH_EXPIRES_AT -> snapshot.googleExpiresAtEpochMillis?.toString()
            VaultKey.GOOGLE_OAUTH_CLIENT_ID -> snapshot.googleClientIdOverride
        }
}
