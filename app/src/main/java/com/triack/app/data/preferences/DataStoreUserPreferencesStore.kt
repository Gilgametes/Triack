package com.triack.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.triack.app.core.designsystem.audio.SoundProfile
import com.triack.app.core.di.ApplicationScope
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.di.UserPreferencesDataStore
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.CardCornerStyle
import com.triack.app.domain.preferences.GlassIntensity
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.MotionPreference
import com.triack.app.domain.preferences.TriackStartTab
import com.triack.app.domain.preferences.UserPreferencesSnapshot
import com.triack.app.domain.preferences.UserPreferencesStore
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class DataStoreUserPreferencesStore @Inject constructor(
    @UserPreferencesDataStore private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UserPreferencesStore {

    private val initializedSignal = CompletableDeferred<Unit>()
    private val _preferencesFlow = MutableStateFlow(UserPreferencesSnapshot(isLoaded = false))
    override val preferencesFlow: StateFlow<UserPreferencesSnapshot> = _preferencesFlow.asStateFlow()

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
                    _preferencesFlow.value = decodeSnapshot(prefs)
                    if (!initializedSignal.isCompleted) {
                        initializedSignal.complete(Unit)
                    }
                }
        }
    }

    override suspend fun awaitInitialized() {
        initializedSignal.await()
    }

    override suspend fun setSelectedHomeCategory(category: HomeDiscoveryCategory) {
        updatePrefs { it[KEY_SELECTED_HOME_CATEGORY] = category.name }
    }

    override suspend fun setDefaultHomeCategory(category: HomeDiscoveryCategory) {
        updatePrefs { it[KEY_DEFAULT_HOME_CATEGORY] = category.name }
    }

    override suspend fun setLibraryLayoutMode(layoutMode: LibraryLayoutMode) {
        updatePrefs { it[KEY_LIBRARY_LAYOUT] = layoutMode.name }
    }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        updatePrefs { it[KEY_THEME_MODE] = themeMode.name }
    }

    override suspend fun setAccentPreset(preset: AccentPreset) {
        updatePrefs { it[KEY_ACCENT_PRESET] = preset.name }
    }

    override suspend fun setGlassIntensity(intensity: GlassIntensity) {
        updatePrefs { it[KEY_GLASS_INTENSITY] = intensity.name }
    }

    override suspend fun setCardCornerStyle(style: CardCornerStyle) {
        updatePrefs { it[KEY_CARD_CORNER_STYLE] = style.name }
    }

    override suspend fun setMotionPreference(preference: MotionPreference) {
        updatePrefs { it[KEY_MOTION_PREFERENCE] = preference.name }
    }

    override suspend fun setStartTab(startTab: TriackStartTab) {
        updatePrefs { it[KEY_START_TAB] = startTab.name }
    }

    override suspend fun setGridColumnCount(columns: Int) {
        updatePrefs { it[KEY_GRID_COLUMN_COUNT] = columns.coerceIn(2, 4) }
    }

    override suspend fun setShowDockLabels(show: Boolean) {
        updatePrefs { it[KEY_SHOW_DOCK_LABELS] = show }
    }

    override suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        updatePrefs { it[KEY_SOUND_ENABLED] = enabled }
    }

    override suspend fun setSoundProfile(profile: SoundProfile) {
        updatePrefs { it[KEY_SOUND_PROFILE] = profile.name }
    }

    override suspend fun setSoundVolume(volume: Float) {
        updatePrefs { it[KEY_SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        updatePrefs { it[KEY_HAPTICS_ENABLED] = enabled }
    }

    override suspend fun resetCustomizationDefaults() {
        updatePrefs { prefs ->
            prefs.remove(KEY_THEME_MODE)
            prefs.remove(KEY_ACCENT_PRESET)
            prefs.remove(KEY_GLASS_INTENSITY)
            prefs.remove(KEY_CARD_CORNER_STYLE)
            prefs.remove(KEY_MOTION_PREFERENCE)
            prefs.remove(KEY_START_TAB)
            prefs.remove(KEY_GRID_COLUMN_COUNT)
            prefs.remove(KEY_SHOW_DOCK_LABELS)
            prefs.remove(KEY_SOUND_ENABLED)
            prefs.remove(KEY_SOUND_PROFILE)
            prefs.remove(KEY_SOUND_VOLUME)
            prefs.remove(KEY_HAPTICS_ENABLED)
        }
    }

    override suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        avatarUrl: String?,
    ) {
        updatePrefs { prefs ->
            prefs[KEY_DISPLAY_NAME] = displayName.trim().ifEmpty { "Reader" }
            val normalizedHandle = handle.trim().let { h ->
                when {
                    h.isEmpty() -> "@triack"
                    h.startsWith("@") -> h
                    else -> "@$h"
                }
            }
            prefs[KEY_HANDLE] = normalizedHandle
            prefs[KEY_BIO] = bio.trim()
            val cleanedAvatar = avatarUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanedAvatar != null) {
                prefs[KEY_AVATAR_URL] = cleanedAvatar
            } else {
                prefs.remove(KEY_AVATAR_URL)
            }
        }
    }

    override suspend fun setFavoriteMediaIds(ids: List<String>) {
        val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
        updatePrefs { prefs ->
            prefs[KEY_FAVORITE_MEDIA_IDS] = cleaned.joinToString("|")
        }
    }

    override suspend fun setYearlyGoalTarget(target: Int) {
        updatePrefs { it[KEY_YEARLY_GOAL_TARGET] = target.coerceIn(1, 500) }
    }

    override suspend fun setIncludeKeysInCloudSync(enabled: Boolean) {
        updatePrefs { it[KEY_INCLUDE_KEYS_SYNC] = enabled }
    }

    override suspend fun updateGoogleSyncAccount(
        email: String?,
        displayName: String?,
        photoUrl: String?,
        lastSyncedAtEpochMillis: Long?,
    ) {
        updatePrefs { prefs ->
            if (!email.isNullOrBlank()) prefs[KEY_GOOGLE_EMAIL] = email else prefs.remove(KEY_GOOGLE_EMAIL)
            if (!displayName.isNullOrBlank()) prefs[KEY_GOOGLE_NAME] = displayName else prefs.remove(KEY_GOOGLE_NAME)
            if (!photoUrl.isNullOrBlank()) prefs[KEY_GOOGLE_PHOTO] = photoUrl else prefs.remove(KEY_GOOGLE_PHOTO)
            if (lastSyncedAtEpochMillis != null) {
                prefs[KEY_LAST_SYNCED_AT] = lastSyncedAtEpochMillis
            } else {
                prefs.remove(KEY_LAST_SYNCED_AT)
            }
        }
    }

    override suspend fun setLastSyncedAt(epochMillis: Long) {
        updatePrefs { it[KEY_LAST_SYNCED_AT] = epochMillis }
    }

    private suspend fun updatePrefs(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        withContext(ioDispatcher) {
            val updated = dataStore.edit(transform)
            _preferencesFlow.value = decodeSnapshot(updated)
        }
    }

    private fun decodeSnapshot(prefs: Preferences): UserPreferencesSnapshot {
        val defaultCategory = HomeDiscoveryCategory.fromNameOrDefault(prefs[KEY_DEFAULT_HOME_CATEGORY])
        val selectedCategory = prefs[KEY_SELECTED_HOME_CATEGORY]
            ?.let(HomeDiscoveryCategory::fromNameOrDefault)
            ?: defaultCategory

        val favorites = prefs[KEY_FAVORITE_MEDIA_IDS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.take(4)
            .orEmpty()
            .toImmutableList()

        return UserPreferencesSnapshot(
            selectedHomeCategory = selectedCategory,
            defaultHomeCategory = defaultCategory,
            libraryLayoutMode = LibraryLayoutMode.fromNameOrDefault(prefs[KEY_LIBRARY_LAYOUT]),
            themeMode = AppThemeMode.fromNameOrDefault(prefs[KEY_THEME_MODE]),
            accentPreset = AccentPreset.fromNameOrDefault(prefs[KEY_ACCENT_PRESET]),
            glassIntensity = GlassIntensity.fromNameOrDefault(prefs[KEY_GLASS_INTENSITY]),
            cardCornerStyle = CardCornerStyle.fromNameOrDefault(prefs[KEY_CARD_CORNER_STYLE]),
            motionPreference = MotionPreference.fromNameOrDefault(prefs[KEY_MOTION_PREFERENCE]),
            startTab = TriackStartTab.fromNameOrDefault(prefs[KEY_START_TAB]),
            gridColumnCount = (prefs[KEY_GRID_COLUMN_COUNT] ?: 3).coerceIn(2, 4),
            showDockLabels = prefs[KEY_SHOW_DOCK_LABELS] ?: true,
            soundEffectsEnabled = prefs[KEY_SOUND_ENABLED] ?: true,
            soundProfile = SoundProfile.fromNameOrDefault(prefs[KEY_SOUND_PROFILE]),
            soundVolume = (prefs[KEY_SOUND_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
            displayName = prefs[KEY_DISPLAY_NAME] ?: "Reader",
            handle = prefs[KEY_HANDLE] ?: "@triack",
            bio = prefs[KEY_BIO] ?: "Tracking cinema, anime, books, and comics.",
            avatarUrl = prefs[KEY_AVATAR_URL],
            favoriteMediaIds = favorites,
            yearlyGoalTarget = (prefs[KEY_YEARLY_GOAL_TARGET] ?: 50).coerceIn(1, 500),
            includeKeysInCloudSync = prefs[KEY_INCLUDE_KEYS_SYNC] ?: false,
            googleAccountEmail = prefs[KEY_GOOGLE_EMAIL],
            googleAccountName = prefs[KEY_GOOGLE_NAME],
            googleAccountPhotoUrl = prefs[KEY_GOOGLE_PHOTO],
            lastSyncedAtEpochMillis = prefs[KEY_LAST_SYNCED_AT],
            isLoaded = true,
        )
    }

    private companion object {
        val KEY_SELECTED_HOME_CATEGORY = stringPreferencesKey("pref_selected_home_category")
        val KEY_DEFAULT_HOME_CATEGORY = stringPreferencesKey("pref_default_home_category")
        val KEY_LIBRARY_LAYOUT = stringPreferencesKey("pref_library_layout")
        val KEY_THEME_MODE = stringPreferencesKey("pref_theme_mode")
        val KEY_ACCENT_PRESET = stringPreferencesKey("pref_accent_preset")
        val KEY_GLASS_INTENSITY = stringPreferencesKey("pref_glass_intensity")
        val KEY_CARD_CORNER_STYLE = stringPreferencesKey("pref_card_corner_style")
        val KEY_MOTION_PREFERENCE = stringPreferencesKey("pref_motion_preference")
        val KEY_START_TAB = stringPreferencesKey("pref_start_tab")
        val KEY_GRID_COLUMN_COUNT = intPreferencesKey("pref_grid_column_count")
        val KEY_SHOW_DOCK_LABELS = booleanPreferencesKey("pref_show_dock_labels")
        val KEY_SOUND_ENABLED = booleanPreferencesKey("pref_sound_enabled")
        val KEY_SOUND_PROFILE = stringPreferencesKey("pref_sound_profile")
        val KEY_SOUND_VOLUME = floatPreferencesKey("pref_sound_volume")
        val KEY_HAPTICS_ENABLED = booleanPreferencesKey("pref_haptics_enabled")
        val KEY_DISPLAY_NAME = stringPreferencesKey("pref_profile_display_name")
        val KEY_HANDLE = stringPreferencesKey("pref_profile_handle")
        val KEY_BIO = stringPreferencesKey("pref_profile_bio")
        val KEY_AVATAR_URL = stringPreferencesKey("pref_profile_avatar_url")
        val KEY_FAVORITE_MEDIA_IDS = stringPreferencesKey("pref_favorite_media_ids")
        val KEY_YEARLY_GOAL_TARGET = intPreferencesKey("pref_yearly_goal_target")
        val KEY_INCLUDE_KEYS_SYNC = booleanPreferencesKey("pref_include_keys_sync")
        val KEY_GOOGLE_EMAIL = stringPreferencesKey("pref_google_email")
        val KEY_GOOGLE_NAME = stringPreferencesKey("pref_google_name")
        val KEY_GOOGLE_PHOTO = stringPreferencesKey("pref_google_photo")
        val KEY_LAST_SYNCED_AT = longPreferencesKey("pref_last_synced_at")
    }
}
