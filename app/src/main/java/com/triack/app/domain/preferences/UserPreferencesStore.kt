package com.triack.app.domain.preferences

import androidx.compose.runtime.Immutable
import com.triack.app.core.designsystem.audio.SoundProfile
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
enum class AccentPreset(
    val label: String,
    val darkAccentHex: Long,
    val darkOnAccentHex: Long,
    val lightAccentHex: Long,
    val lightOnAccentHex: Long,
) {
    VOLT("Volt", 0xFFD9F93BL, 0xFF0A0A0AL, 0xFF111111L, 0xFFFFFFFFL),
    GLACIER("Glacier", 0xFF5CE1E6L, 0xFF051316L, 0xFF0369A1L, 0xFFFFFFFFL),
    AMBER("Cinema", 0xFFFBBF24L, 0xFF171103L, 0xFFB45309L, 0xFFFFFFFFL),
    ROSE("Crimson", 0xFFFB7185L, 0xFF1F060BL, 0xFFBE123CL, 0xFFFFFFFFL),
    MONOCHROME("Noir", 0xFFFFFFFFL, 0xFF0A0A0AL, 0xFF111111L, 0xFFFFFFFFL),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): AccentPreset =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: VOLT
    }
}

@Immutable
enum class GlassIntensity(val label: String) {
    LIQUID_CRYSTAL("Crystal"),
    FROSTED("Frosted"),
    SOLID("Matte"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): GlassIntensity =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: LIQUID_CRYSTAL
    }
}

@Immutable
enum class CardCornerStyle(
    val label: String,
    val heroCornerDp: Int,
    val cardCornerDp: Int,
    val posterCornerDp: Int,
    val controlCornerDp: Int,
) {
    EDITORIAL("Sharp", 14, 12, 6, 10),
    BALANCED("Balanced", 20, 16, 8, 12),
    PILLOWY("Soft", 26, 22, 12, 16),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): CardCornerStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BALANCED
    }
}

@Immutable
enum class MotionPreference(val label: String) {
    SYSTEM("System"),
    FULL("Springs"),
    REDUCED("Reduced"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): MotionPreference =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

@Immutable
enum class TriackStartTab(val route: String, val label: String) {
    HOME("home", "Home"),
    LIBRARY("library", "Library"),
    SEARCH("search", "Search"),
    PROFILE("profile", "Profile"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): TriackStartTab =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: HOME
    }
}

@Immutable
data class UserPreferencesSnapshot(
    val selectedHomeCategory: HomeDiscoveryCategory = HomeDiscoveryCategory.ANIME,
    val defaultHomeCategory: HomeDiscoveryCategory = HomeDiscoveryCategory.ANIME,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.DETAILED_LIST,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.VOLT,
    val glassIntensity: GlassIntensity = GlassIntensity.LIQUID_CRYSTAL,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.BALANCED,
    val motionPreference: MotionPreference = MotionPreference.SYSTEM,
    val startTab: TriackStartTab = TriackStartTab.HOME,
    val gridColumnCount: Int = 3,
    val showDockLabels: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val soundProfile: SoundProfile = SoundProfile.CRYSTAL,
    val soundVolume: Float = 0.65f,
    val hapticsEnabled: Boolean = true,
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

    suspend fun setAccentPreset(preset: AccentPreset) = Unit

    suspend fun setGlassIntensity(intensity: GlassIntensity) = Unit

    suspend fun setCardCornerStyle(style: CardCornerStyle) = Unit

    suspend fun setMotionPreference(preference: MotionPreference) = Unit

    suspend fun setStartTab(startTab: TriackStartTab) = Unit

    suspend fun setGridColumnCount(columns: Int) = Unit

    suspend fun setShowDockLabels(show: Boolean) = Unit

    suspend fun setSoundEffectsEnabled(enabled: Boolean) = Unit

    suspend fun setSoundProfile(profile: SoundProfile) = Unit

    suspend fun setSoundVolume(volume: Float) = Unit

    suspend fun setHapticsEnabled(enabled: Boolean) = Unit

    suspend fun resetCustomizationDefaults() = Unit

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
