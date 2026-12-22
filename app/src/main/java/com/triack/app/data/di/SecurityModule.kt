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
import com.triack.app.data.security.AndroidKeyStoreSecretKeyProvider
import com.triack.app.data.security.DataStoreSecureKeyStore
import com.triack.app.data.security.SecretKeyProvider
import com.triack.app.domain.security.SecureKeyStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    @Binds
    @Singleton
    abstract fun bindSecretKeyProvider(
        impl: AndroidKeyStoreSecretKeyProvider,
    ): SecretKeyProvider

    @Binds
    @Singleton
    abstract fun bindSecureKeyStore(
        impl: DataStoreSecureKeyStore,
    ): SecureKeyStore

    companion object {
        private const val VAULT_DATASTORE_FILE = "triack_secure_vault.preferences_pb"

        @Provides
        @Singleton
        fun provideVaultPreferencesDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
            @ApplicationScope applicationScope: CoroutineScope,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(applicationScope.coroutineContext + SupervisorJob() + ioDispatcher),
                produceFile = { context.preferencesDataStoreFile(VAULT_DATASTORE_FILE) },
            )
    }
}
