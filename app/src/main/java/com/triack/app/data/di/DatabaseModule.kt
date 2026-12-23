package com.triack.app.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE media ADD COLUMN total_pages INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE tracking_status ADD COLUMN book_unit_mode TEXT NOT NULL DEFAULT 'PAGES'")
        }
    }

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
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideTrackingDao(database: TriackDatabase): TrackingDao = database.trackingDao()
}
