package com.triack.app.domain.preferences

import androidx.compose.runtime.Immutable
import com.triack.app.domain.model.HomeDiscoveryCategory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.StateFlow

@Immutable
enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DARK
    }
}

@Immutable
enum class LibraryLayoutMode(val label: String) {
    POSTER_GRID("Poster Grid"),
    COMPACT_LIST("Compact List"),
    DETAILED_LIST("Detailed List"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): LibraryLayoutMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DETAILED_LIST
    }
}

@Immutable
data class UserPreferencesSnapshot(
    val selectedHomeCategory: HomeDiscoveryCategory = HomeDiscoveryCategory.ANIME,
    val defaultHomeCategory: HomeDiscoveryCategory = HomeDiscoveryCategory.ANIME,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.DETAILED_LIST,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val displayName: String = "Reader",
    val handle: String = "@triack",
    val bio: String = "Tracking cinema, anime, books, and comics.",
    val avatarUrl: String? = null,
    val favoriteMediaIds: ImmutableList<String> = persistentListOf(),
    val yearlyGoalTarget: Int = 50,
    val includeKeysInCloudSync: Boolean = false,
    val googleAccountEmail: String? = null,
    val googleAccountName: String? = null,
    val googleAccountPhotoUrl: String? = null,
    val lastSyncedAtEpochMillis: Long? = null,
    val isLoaded: Boolean = false,
)

interface UserPreferencesStore {
    val preferencesFlow: StateFlow<UserPreferencesSnapshot>

    suspend fun awaitInitialized()

    suspend fun setSelectedHomeCategory(category: HomeDiscoveryCategory)

    suspend fun setDefaultHomeCategory(category: HomeDiscoveryCategory)

    suspend fun setLibraryLayoutMode(layoutMode: LibraryLayoutMode)

    suspend fun setThemeMode(themeMode: AppThemeMode)

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        avatarUrl: String?,
    )

    suspend fun setFavoriteMediaIds(ids: List<String>)

    suspend fun setYearlyGoalTarget(target: Int)

    suspend fun setIncludeKeysInCloudSync(enabled: Boolean)

    suspend fun updateGoogleSyncAccount(
        email: String?,
        displayName: String?,
        photoUrl: String?,
        lastSyncedAtEpochMillis: Long?,
    )

    suspend fun setLastSyncedAt(epochMillis: Long)
}
