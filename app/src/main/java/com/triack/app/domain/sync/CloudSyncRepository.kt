package com.triack.app.domain.sync

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.StateFlow

interface CloudSyncRepository {
    val syncStatusFlow: StateFlow<CloudSyncStatus>

    fun resolveConfiguredGoogleClientId(): String

    suspend fun launchGoogleSignIn(context: Context): GoogleAuthLaunchResult

    suspend fun handleGoogleAuthCallbackUri(uri: Uri): Result<CloudSyncStatus.Synced>

    suspend fun syncNow(): Result<CloudSyncStatus.Synced>

    suspend fun signOutGoogle()

    suspend fun exportBackupJson(includeApiKeys: Boolean): String

    suspend fun importBackupJson(rawJson: String): Result<Int>
}
