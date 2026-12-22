package com.triack.app.data.di

import com.triack.app.data.repository.RoomDashboardAnalyticsRepository
import com.triack.app.domain.repository.DashboardAnalyticsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DashboardDataModule {

    @Binds
    @Singleton
    abstract fun bindDashboardAnalyticsRepository(
        impl: RoomDashboardAnalyticsRepository,
    ): DashboardAnalyticsRepository
}
