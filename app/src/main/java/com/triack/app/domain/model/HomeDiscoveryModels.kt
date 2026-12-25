package com.triack.app.domain.model

import androidx.compose.runtime.Immutable
import com.triack.app.presentation.search.MissingCategoryCredential
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
enum class HomeDiscoveryCategory(
    val label: String,
    val mediaTypes: Set<MediaType>,
) {
    MOVIES("Movies", setOf(MediaType.MOVIE)),
    TV("TV", setOf(MediaType.TV)),
    ANIME("Anime", setOf(MediaType.ANIME)),
    MANGA("Manga", setOf(MediaType.MANGA, MediaType.MANHWA)),
    COMICS("Comics", setOf(MediaType.COMIC)),
    BOOKS("Books", setOf(MediaType.BOOK)),
    DONGHUA("Donghua", setOf(MediaType.DONGHUA)),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): HomeDiscoveryCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ANIME
    }
}

@Immutable
data class HomeFeedBundle(
    val category: HomeDiscoveryCategory,
    val topTenHero: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val trendingNow: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val popularGrid: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val hasMoreCatalog: Boolean = true,
    val missingCredential: MissingCategoryCredential? = null,
    val errorMessage: String? = null,
)

@Immutable
data class HomeCatalogPage(
    val items: ImmutableList<UnifiedSearchResult> = persistentListOf(),
    val page: Int = 1,
    val hasMore: Boolean = false,
)
