package com.triack.app.data.di

import android.content.Context
import androidx.room.Room
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import com.triack.app.data.local.TriackSearchCacheDatabase
import com.triack.app.data.local.dao.SearchCacheDao
import com.triack.app.data.remote.ApiHosts
import com.triack.app.data.remote.books.GoogleBooksApiService
import com.triack.app.data.remote.books.OpenLibraryApiService
import com.triack.app.data.remote.interceptor.NetworkCacheControlInterceptor
import com.triack.app.data.remote.interceptor.OfflineCacheInterceptor
import com.triack.app.data.remote.metron.MetronApiService
import com.triack.app.data.remote.tmdb.TmdbApiService
import com.triack.app.data.repository.MultiSourceSearchRepository
import com.triack.app.domain.repository.UnifiedSearchRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CachedSearchOkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object SearchNetworkModule {

    private const val HTTP_CACHE_DIR = "triack_http_cache"
    private const val HTTP_CACHE_BYTES = 20L * 1024L * 1024L
    private const val SEARCH_CACHE_DB = "triack_search_cache.db"

    @Provides
    @Singleton
    @CachedSearchOkHttpClient
    fun provideCachedSearchOkHttpClient(
        @ApplicationContext context: Context,
        @BaseOkHttpClient baseClient: OkHttpClient,
        offlineCacheInterceptor: OfflineCacheInterceptor,
        networkCacheControlInterceptor: NetworkCacheControlInterceptor,
    ): OkHttpClient {
        val cacheDir = File(context.cacheDir, HTTP_CACHE_DIR)
        return baseClient.newBuilder()
            .cache(Cache(cacheDir, HTTP_CACHE_BYTES))
            .addInterceptor(offlineCacheInterceptor)
            .addNetworkInterceptor(networkCacheControlInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideTmdbApiService(
        @CachedSearchOkHttpClient okHttpClient: OkHttpClient,
        json: Json,
    ): TmdbApiService =
        Retrofit.Builder()
            .baseUrl("https://${ApiHosts.TMDB_API}/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApiService::class.java)

    @Provides
    @Singleton
    fun provideMetronApiService(
        @CachedSearchOkHttpClient okHttpClient: OkHttpClient,
        json: Json,
    ): MetronApiService =
        Retrofit.Builder()
            .baseUrl("https://${ApiHosts.METRON_API}/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(MetronApiService::class.java)

    @Provides
    @Singleton
    fun provideOpenLibraryApiService(
        @CachedSearchOkHttpClient okHttpClient: OkHttpClient,
        json: Json,
    ): OpenLibraryApiService =
        Retrofit.Builder()
            .baseUrl("https://${ApiHosts.OPEN_LIBRARY_API}/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenLibraryApiService::class.java)

    @Provides
    @Singleton
    fun provideGoogleBooksApiService(
        @CachedSearchOkHttpClient okHttpClient: OkHttpClient,
        json: Json,
    ): GoogleBooksApiService =
        Retrofit.Builder()
            .baseUrl("https://${ApiHosts.GOOGLE_BOOKS_API}/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GoogleBooksApiService::class.java)

    @Provides
    @Singleton
    fun provideAniListApolloClient(
        @CachedSearchOkHttpClient okHttpClient: OkHttpClient,
    ): ApolloClient =
        ApolloClient.Builder()
            .serverUrl("https://${ApiHosts.ANILIST_GRAPHQL}")
            .okHttpClient(okHttpClient)
            .build()

    @Provides
    @Singleton
    fun provideSearchCacheDatabase(
        @ApplicationContext context: Context,
    ): TriackSearchCacheDatabase =
        Room.databaseBuilder(
            context,
            TriackSearchCacheDatabase::class.java,
            SEARCH_CACHE_DB,
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideSearchCacheDao(db: TriackSearchCacheDatabase): SearchCacheDao = db.searchCacheDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchDataModule {

    @Binds
    @Singleton
    abstract fun bindUnifiedSearchRepository(
        impl: MultiSourceSearchRepository,
    ): UnifiedSearchRepository
}
