package com.triack.app.data.sync

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.triack.app.core.coroutines.runSuspendCatching
import com.triack.app.core.di.ApplicationScope
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.auth.GoogleOAuthManager
import com.triack.app.data.local.TrackingDao
import com.triack.app.data.local.TriackDatabase
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.mapper.toDomain
import com.triack.app.data.mapper.toEntity
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.security.SecureKeyStore
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.domain.sync.GoogleAuthLaunchResult
import com.triack.app.domain.sync.SyncApiKeysPayload
import com.triack.app.domain.sync.SyncLogPayload
import com.triack.app.domain.sync.SyncMediaBundlePayload
import com.triack.app.domain.sync.SyncMediaPayload
import com.triack.app.domain.sync.SyncProfilePayload
import com.triack.app.domain.sync.SyncStatusPayload
import com.triack.app.domain.sync.TriackBackupPayload
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Singleton
class LocalFirstCloudSyncRepository @Inject constructor(
    private val database: TriackDatabase,
    private val trackingDao: TrackingDao,
    private val userPreferencesStore: UserPreferencesStore,
    private val secureKeyStore: SecureKeyStore,
    private val googleOAuthManager: GoogleOAuthManager,
    private val driveSyncClient: GoogleDriveAppDataSyncClient,
    private val json: Json,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CloudSyncRepository {

    private val syncMutex = Mutex()
    private val _syncStatusFlow = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.LocalOnly)
    override val syncStatusFlow: StateFlow<CloudSyncStatus> = _syncStatusFlow.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) {
            userPreferencesStore.awaitInitialized()
            secureKeyStore.awaitInitialized()
            val prefs = userPreferencesStore.preferencesFlow.value
            val creds = secureKeyStore.credentialsFlow.value
            if (!prefs.googleAccountEmail.isNullOrBlank() && creds.hasGoogleDriveAuth) {
                val ts = prefs.lastSyncedAtEpochMillis ?: 0L
                _syncStatusFlow.value = CloudSyncStatus.Synced(ts)
            } else {
                _syncStatusFlow.value = CloudSyncStatus.LocalOnly
            }
        }
    }

    override fun resolveConfiguredGoogleClientId(): String =
        googleOAuthManager.resolveClientId()

    override suspend fun launchGoogleSignIn(context: Context): GoogleAuthLaunchResult =
        googleOAuthManager.launchCustomTabsAuth(context)

    override suspend fun handleGoogleAuthCallbackUri(uri: Uri): Result<CloudSyncStatus.Synced> =
        withContext(ioDispatcher) {
            _syncStatusFlow.value = CloudSyncStatus.Syncing
            val authResult = googleOAuthManager.exchangeAuthorizationCode(uri)
            val userInfo = authResult.getOrElse { err ->
                val message = err.message ?: "Google sign-in failed"
                _syncStatusFlow.value = CloudSyncStatus.Error(message)
                return@withContext Result.failure(err)
            }

            userPreferencesStore.awaitInitialized()
            val currentPrefs = userPreferencesStore.preferencesFlow.value
            userPreferencesStore.updateGoogleSyncAccount(
                email = userInfo.email,
                displayName = userInfo.displayName,
                photoUrl = userInfo.photoUrl,
                lastSyncedAtEpochMillis = currentPrefs.lastSyncedAtEpochMillis,
            )

            // Seed default Reader name & empty avatar from Google account on first connect
            val nextDisplayName = if (currentPrefs.displayName == "Reader" && !userInfo.displayName.isNullOrBlank()) {
                userInfo.displayName
            } else {
                currentPrefs.displayName
            }
            val nextAvatar = currentPrefs.avatarUrl?.takeIf { it.isNotBlank() } ?: userInfo.photoUrl
            if (nextDisplayName != currentPrefs.displayName || nextAvatar != currentPrefs.avatarUrl) {
                userPreferencesStore.updateProfile(
                    displayName = nextDisplayName,
                    handle = currentPrefs.handle,
                    bio = currentPrefs.bio,
                    avatarUrl = nextAvatar,
                )
            }

            syncNow()
        }

    override suspend fun syncNow(): Result<CloudSyncStatus.Synced> =
        withContext(ioDispatcher) {
            syncMutex.withLock {
                userPreferencesStore.awaitInitialized()
                secureKeyStore.awaitInitialized()
                _syncStatusFlow.value = CloudSyncStatus.Syncing

                val accessTokenResult = googleOAuthManager.ensureValidAccessToken()
                val accessToken = accessTokenResult.getOrElse { err ->
                    val msg = err.message ?: "Google sign-in required"
                    _syncStatusFlow.value = CloudSyncStatus.Error(msg)
                    return@withContext Result.failure(err)
                }

                runSuspendCatching {
                    val includeApiKeys = userPreferencesStore.preferencesFlow.value.includeKeysInCloudSync
                    val localPayload = buildLocalBackupPayload(includeApiKeys = includeApiKeys)

                    val existingFileId = driveSyncClient.findSyncFileId(accessToken)
                    val remoteJson = if (existingFileId != null) {
                        driveSyncClient.downloadSyncFile(accessToken, existingFileId)
                    } else {
                        null
                    }
                    val remotePayload = remoteJson?.let { raw ->
                        runCatching { json.decodeFromString(TriackBackupPayload.serializer(), raw) }.getOrNull()
                    }

                    val merged = if (remotePayload != null) {
                        TriackSyncMerger.merge(
                            local = localPayload,
                            remote = remotePayload,
                            includeApiKeys = includeApiKeys,
                        )
                    } else {
                        localPayload
                    }

                    applyBackupPayloadLocally(
                        payload = merged,
                        applyApiKeys = includeApiKeys && merged.apiKeys != null,
                    )

                    val uploadJson = json.encodeToString(TriackBackupPayload.serializer(), merged)
                    driveSyncClient.uploadSyncFile(
                        accessToken = accessToken,
                        existingFileId = existingFileId,
                        jsonContent = uploadJson,
                    )

                    val now = System.currentTimeMillis()
                    userPreferencesStore.setLastSyncedAt(now)
                    val synced = CloudSyncStatus.Synced(now)
                    _syncStatusFlow.value = synced
                    synced
                }.onFailure { err ->
                    _syncStatusFlow.value = CloudSyncStatus.Error(err.message ?: "Cloud sync failed")
                }
            }
        }

    override suspend fun signOutGoogle() {
        withContext(ioDispatcher) {
            googleOAuthManager.clearTokens()
            userPreferencesStore.updateGoogleSyncAccount(
                email = null,
                displayName = null,
                photoUrl = null,
                lastSyncedAtEpochMillis = null,
            )
            _syncStatusFlow.value = CloudSyncStatus.LocalOnly
        }
    }

    override suspend fun exportBackupJson(includeApiKeys: Boolean): String =
        withContext(ioDispatcher) {
            val payload = buildLocalBackupPayload(includeApiKeys = includeApiKeys)
            json.encodeToString(TriackBackupPayload.serializer(), payload)
        }

    override suspend fun importBackupJson(rawJson: String): Result<Int> =
        withContext(ioDispatcher) {
            syncMutex.withLock {
                runSuspendCatching {
                    val incoming = json.decodeFromString(TriackBackupPayload.serializer(), rawJson)
                    val includeKeys = userPreferencesStore.preferencesFlow.value.includeKeysInCloudSync ||
                        incoming.apiKeys != null
                    val currentLocal = buildLocalBackupPayload(includeApiKeys = includeKeys)
                    val merged = TriackSyncMerger.merge(
                        local = currentLocal,
                        remote = incoming,
                        includeApiKeys = includeKeys,
                    )
                    applyBackupPayloadLocally(
                        payload = merged,
                        applyApiKeys = merged.apiKeys != null,
                    )
                    merged.library.size
                }
            }
        }

    private suspend fun buildLocalBackupPayload(includeApiKeys: Boolean): TriackBackupPayload {
        userPreferencesStore.awaitInitialized()
        secureKeyStore.awaitInitialized()

        val prefs = userPreferencesStore.preferencesFlow.value
        val creds = secureKeyStore.credentialsFlow.value

        val mediaRows = trackingDao.getAllMediaOnce()
        val statusRows = trackingDao.getAllStatusesOnce().associateBy { it.mediaId }
        val logRowsByMedia = trackingDao.getAllLogsOnce().groupBy { it.mediaId }

        val bundles = mediaRows.map { mediaEntity ->
            val domainMedia = mediaEntity.toDomain()
            val domainStatus = statusRows[mediaEntity.id]?.toDomain()
            val logs = logRowsByMedia[mediaEntity.id].orEmpty()
                .map { SyncLogPayload.fromDomain(it.toDomain()) }
            SyncMediaBundlePayload(
                media = SyncMediaPayload.fromDomain(domainMedia),
                status = if (domainStatus != null) {
                    SyncStatusPayload.fromDomain(domainStatus)
                } else {
                    SyncStatusPayload(mediaId = domainMedia.id)
                },
                logs = logs,
            )
        }

        val apiKeysPayload = if (includeApiKeys) {
            SyncApiKeysPayload(
                tmdbApiKey = creds.tmdbApiKey,
                aniListAccessToken = creds.aniListAccessToken,
                aniListClientId = creds.aniListClientId,
                metronUsername = creds.metronUsername,
                metronPassword = creds.metronPassword,
                googleBooksApiKey = creds.googleBooksApiKey,
            )
        } else {
            null
        }

        return TriackBackupPayload(
            schemaVersion = TriackBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMillis = System.currentTimeMillis(),
            profile = SyncProfilePayload(
                updatedAtEpochMillis = prefs.lastSyncedAtEpochMillis ?: System.currentTimeMillis(),
                displayName = prefs.displayName,
                handle = prefs.handle,
                bio = prefs.bio,
                avatarUrl = prefs.avatarUrl,
                favoriteMediaIds = prefs.favoriteMediaIds,
                yearlyGoalTarget = prefs.yearlyGoalTarget,
                selectedHomeCategory = prefs.selectedHomeCategory.name,
                defaultHomeCategory = prefs.defaultHomeCategory.name,
                libraryLayoutMode = prefs.libraryLayoutMode.name,
                themeMode = prefs.themeMode.name,
            ),
            library = bundles,
            apiKeys = apiKeysPayload,
        )
    }

    private suspend fun applyBackupPayloadLocally(
        payload: TriackBackupPayload,
        applyApiKeys: Boolean,
    ) {
        database.withTransaction {
            val mediaEntities = payload.library.map { it.media.toDomain().toEntity() }
            val statusEntities = payload.library.map { it.status.toDomain().toEntity() }
            if (mediaEntities.isNotEmpty()) {
                trackingDao.upsertMediaList(mediaEntities)
                trackingDao.upsertTrackingStatusList(statusEntities)
            }

            payload.library.forEach { entry ->
                val existingKeys = trackingDao.getLogsForMediaOnce(entry.media.id)
                    .mapTo(HashSet()) { log ->
                        ExistingLogKey(
                            unitNumber = log.unitNumber,
                            seasonNumber = log.seasonNumber,
                            unitsDelta = log.unitsDelta,
                            loggedAtEpochMillis = log.loggedAtEpochMillis,
                        )
                    }
                val newLogs = entry.logs.mapNotNull { logPayload ->
                    val key = ExistingLogKey(
                        unitNumber = logPayload.unitNumber,
                        seasonNumber = logPayload.seasonNumber,
                        unitsDelta = logPayload.unitsDelta,
                        loggedAtEpochMillis = logPayload.loggedAtEpochMillis,
                    )
                    if (key in existingKeys) {
                        null
                    } else {
                        TrackingLogEntity(
                            mediaId = logPayload.mediaId,
                            unitNumber = logPayload.unitNumber,
                            seasonNumber = logPayload.seasonNumber,
                            unitsDelta = logPayload.unitsDelta,
                            runtimeMinutesSnapshot = logPayload.runtimeMinutesSnapshot,
                            loggedAtEpochMillis = logPayload.loggedAtEpochMillis,
                        )
                    }
                }
                if (newLogs.isNotEmpty()) {
                    trackingDao.insertLogs(newLogs)
                }
            }
        }

        val profile = payload.profile
        userPreferencesStore.updateProfile(
            displayName = profile.displayName,
            handle = profile.handle,
            bio = profile.bio,
            avatarUrl = profile.avatarUrl,
        )
        userPreferencesStore.setFavoriteMediaIds(profile.favoriteMediaIds)
        userPreferencesStore.setYearlyGoalTarget(profile.yearlyGoalTarget)
        userPreferencesStore.setDefaultHomeCategory(
            HomeDiscoveryCategory.fromNameOrDefault(profile.defaultHomeCategory),
        )
        userPreferencesStore.setSelectedHomeCategory(
            HomeDiscoveryCategory.fromNameOrDefault(profile.selectedHomeCategory),
        )
        userPreferencesStore.setLibraryLayoutMode(
            LibraryLayoutMode.fromNameOrDefault(profile.libraryLayoutMode),
        )
        userPreferencesStore.setThemeMode(
            AppThemeMode.fromNameOrDefault(profile.themeMode),
        )

        if (applyApiKeys && payload.apiKeys != null) {
            val keys = payload.apiKeys
            keys.tmdbApiKey?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.TMDB_API_KEY, it)
            }
            keys.aniListAccessToken?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.ANILIST_ACCESS_TOKEN, it)
            }
            keys.aniListClientId?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.ANILIST_CLIENT_ID, it)
            }
            keys.metronUsername?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.METRON_USERNAME, it)
            }
            keys.metronPassword?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.METRON_PASSWORD, it)
            }
            keys.googleBooksApiKey?.takeIf { it.isNotBlank() }?.let {
                secureKeyStore.saveCredential(VaultKey.GOOGLE_BOOKS_API_KEY, it)
            }
        }
    }

    private data class ExistingLogKey(
        val unitNumber: Int,
        val seasonNumber: Int,
        val unitsDelta: Int,
        val loggedAtEpochMillis: Long,
    )
}
