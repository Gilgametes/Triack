package com.triack.app.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.triack.app.core.di.ApplicationScope
import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.preferences.DataStoreUserPreferencesStore
import com.triack.app.data.repository.RemoteHomeDiscoveryRepository
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.repository.HomeDiscoveryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UserPreferencesDataStore

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesModule {

    @Binds
    @Singleton
    abstract fun bindUserPreferencesStore(
        impl: DataStoreUserPreferencesStore,
    ): UserPreferencesStore

    @Binds
    @Singleton
    abstract fun bindHomeDiscoveryRepository(
        impl: RemoteHomeDiscoveryRepository,
    ): HomeDiscoveryRepository

    companion object {
        private const val USER_PREFERENCES_FILE = "triack_user_preferences.preferences_pb"

        @Provides
        @Singleton
        @UserPreferencesDataStore
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
            @ApplicationScope applicationScope: CoroutineScope,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(applicationScope.coroutineContext + SupervisorJob() + ioDispatcher),
                produceFile = { context.preferencesDataStoreFile(USER_PREFERENCES_FILE) },
            )
    }
}
