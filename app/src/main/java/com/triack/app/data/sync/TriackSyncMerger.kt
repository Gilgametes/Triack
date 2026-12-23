package com.triack.app.data.sync

import com.triack.app.domain.sync.SyncApiKeysPayload
import com.triack.app.domain.sync.SyncLogPayload
import com.triack.app.domain.sync.SyncMediaBundlePayload
import com.triack.app.domain.sync.SyncProfilePayload
import com.triack.app.domain.sync.TriackBackupPayload

object TriackSyncMerger {

    fun merge(
        local: TriackBackupPayload,
        remote: TriackBackupPayload,
        includeApiKeys: Boolean,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): TriackBackupPayload {
        val localMap = local.library.associateBy { it.media.id }
        val remoteMap = remote.library.associateBy { it.media.id }
        val allIds = (localMap.keys + remoteMap.keys).distinct()

        val mergedLibrary = allIds.mapNotNull { id ->
            val l = localMap[id]
            val r = remoteMap[id]
            when {
                l != null && r == null -> l
                l == null && r != null -> r
                l != null && r != null -> mergeSingleBundle(l, r)
                else -> null
            }
        }.sortedByDescending { it.status.lastInteractedAtEpochMillis }

        val mergedProfile = mergeProfile(local.profile, remote.profile)
        val mergedKeys = if (includeApiKeys) {
            mergeApiKeys(local.apiKeys, remote.apiKeys)
        } else {
            null
        }

        return TriackBackupPayload(
            schemaVersion = TriackBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMillis = nowEpochMillis,
            profile = mergedProfile,
            library = mergedLibrary,
            apiKeys = mergedKeys,
        )
    }

    private fun mergeSingleBundle(
        local: SyncMediaBundlePayload,
        remote: SyncMediaBundlePayload,
    ): SyncMediaBundlePayload {
        val localWins = local.status.lastInteractedAtEpochMillis >= remote.status.lastInteractedAtEpochMillis
        val winner = if (localWins) local else remote
        val loser = if (localWins) remote else local

        val mergedNotes = winner.status.notes.ifBlank { loser.status.notes }
        val mergedPoster = winner.media.posterUrl?.takeIf { it.isNotBlank() } ?: loser.media.posterUrl
        val mergedBackdrop = winner.media.backdropUrl?.takeIf { it.isNotBlank() } ?: loser.media.backdropUrl

        val mergedLogs = (local.logs + remote.logs)
            .distinctBy { log ->
                LogDedupeKey(
                    mediaId = log.mediaId,
                    unitNumber = log.unitNumber,
                    seasonNumber = log.seasonNumber,
                    unitsDelta = log.unitsDelta,
                    loggedAtEpochMillis = log.loggedAtEpochMillis,
                )
            }
            .sortedBy { it.loggedAtEpochMillis }

        return SyncMediaBundlePayload(
            media = winner.media.copy(
                posterUrl = mergedPoster,
                backdropUrl = mergedBackdrop,
            ),
            status = winner.status.copy(
                notes = mergedNotes,
                rewatchCount = maxOf(local.status.rewatchCount, remote.status.rewatchCount),
            ),
            logs = mergedLogs,
        )
    }

    private fun mergeProfile(
        local: SyncProfilePayload,
        remote: SyncProfilePayload,
    ): SyncProfilePayload {
        val useRemotePrimary = remote.updatedAtEpochMillis > local.updatedAtEpochMillis
        val primary = if (useRemotePrimary) remote else local
        val secondary = if (useRemotePrimary) local else remote

        val resolvedFavorites = primary.favoriteMediaIds
            .ifEmpty { secondary.favoriteMediaIds }
            .distinct()
            .take(4)

        val resolvedName = if (primary.displayName == "Reader" && secondary.displayName != "Reader") {
            secondary.displayName
        } else {
            primary.displayName
        }

        val resolvedAvatar = primary.avatarUrl?.takeIf { it.isNotBlank() } ?: secondary.avatarUrl

        return primary.copy(
            updatedAtEpochMillis = maxOf(local.updatedAtEpochMillis, remote.updatedAtEpochMillis),
            displayName = resolvedName,
            avatarUrl = resolvedAvatar,
            favoriteMediaIds = resolvedFavorites,
        )
    }

    private fun mergeApiKeys(
        local: SyncApiKeysPayload?,
        remote: SyncApiKeysPayload?,
    ): SyncApiKeysPayload? {
        if (local == null && remote == null) return null
        return SyncApiKeysPayload(
            tmdbApiKey = local?.tmdbApiKey?.takeIf { it.isNotBlank() } ?: remote?.tmdbApiKey,
            aniListAccessToken = local?.aniListAccessToken?.takeIf { it.isNotBlank() } ?: remote?.aniListAccessToken,
            aniListClientId = local?.aniListClientId?.takeIf { it.isNotBlank() } ?: remote?.aniListClientId,
            metronUsername = local?.metronUsername?.takeIf { it.isNotBlank() } ?: remote?.metronUsername,
            metronPassword = local?.metronPassword?.takeIf { it.isNotBlank() } ?: remote?.metronPassword,
            googleBooksApiKey = local?.googleBooksApiKey?.takeIf { it.isNotBlank() } ?: remote?.googleBooksApiKey,
        )
    }

    private data class LogDedupeKey(
        val mediaId: String,
        val unitNumber: Int,
        val seasonNumber: Int,
        val unitsDelta: Int,
        val loggedAtEpochMillis: Long,
    )
}
