package com.triack.app.domain.repository

import com.triack.app.domain.model.DashboardSnapshot
import kotlinx.coroutines.flow.Flow

interface DashboardAnalyticsRepository {
    fun observeDashboardSnapshot(): Flow<DashboardSnapshot>
}
