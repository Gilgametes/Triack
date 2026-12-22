package com.triack.app.data.di

import com.triack.app.data.repository.RoomMediaTrackingRepository
import com.triack.app.domain.repository.MediaTrackingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMediaTrackingRepository(
        impl: RoomMediaTrackingRepository,
    ): MediaTrackingRepository
}
