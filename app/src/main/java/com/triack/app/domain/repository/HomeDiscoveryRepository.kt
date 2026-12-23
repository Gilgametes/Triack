package com.triack.app.domain.repository

import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.HomeFeedBundle

interface HomeDiscoveryRepository {
    suspend fun loadDiscoveryFeed(
        category: HomeDiscoveryCategory,
        forceRefresh: Boolean = false,
    ): HomeFeedBundle
}
