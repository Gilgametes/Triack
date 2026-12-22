package com.triack.app.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.triack.app.data.local.TrackingDao
import com.triack.app.data.local.TriackDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DATABASE_NAME = "triack_core.db"

    @Provides
    @Singleton
    fun provideTriackDatabase(
        @ApplicationContext context: Context,
    ): TriackDatabase =
        Room.databaseBuilder(
            context,
            TriackDatabase::class.java,
            DATABASE_NAME,
        )
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideTrackingDao(database: TriackDatabase): TrackingDao = database.trackingDao()
}
