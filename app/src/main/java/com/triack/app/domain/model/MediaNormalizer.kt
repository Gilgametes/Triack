package com.triack.app.domain.model

import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

object MediaNormalizer {

    private val NON_ALPHANUM_REGEX = Regex("[^a-z0-9 ]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val BANNED_CREATORS = setOf(
        "tmdb",
        "anilist",
        "metron",
        "openlibrary",
        "open library",
        "googlebooks",
        "google books",
        "triack",
        "unknown",
        "n/a",
    )

    fun sanitizeCreator(raw: String?): String? {
        val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return cleaned.takeUnless { it.lowercase(Locale.US) in BANNED_CREATORS }
    }

    fun formatRuntime(totalMinutes: Int): String {
        if (totalMinutes <= 0) return ""
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatUnitCount(
        count: Int,
        singular: String,
        plural: String,
    ): String = "$count ${if (count == 1) singular else plural}"

    fun formatSearchUnitSummary(result: UnifiedSearchResult): String? {
        return when (result.mediaType) {
            MediaType.MOVIE -> formatRuntime(result.unitRuntimeMinutes).takeIf { it.isNotEmpty() }
            MediaType.BOOK -> {
                val pages = result.totalPages ?: result.totalUnits
                pages?.takeIf { it > 0 }?.let { formatUnitCount(it, "Page", "Pages") }
            }
            else -> result.totalUnits?.takeIf { it > 0 }?.let {
                formatUnitCount(it, result.mediaType.unitSingular, result.mediaType.unitPlural)
            }
        }
    }

    fun formatSearchSubtitle(result: UnifiedSearchResult): String =
        listOfNotNull(
            result.mediaType.displayName,
            result.releaseYear?.toString(),
            formatSearchUnitSummary(result),
        ).joinToString(" · ")

    fun formatLibrarySubtitle(bundle: MediaDetailBundle): String {
        val media = bundle.media
        val detailSuffix = when (media.mediaType) {
            MediaType.MOVIE -> formatRuntime(media.unitRuntimeMinutes).takeIf { it.isNotEmpty() }
            else -> sanitizeCreator(media.creatorOrStudio)
        }
        return listOfNotNull(
            media.mediaType.displayName,
            media.releaseYear?.toString(),
            detailSuffix,
        ).joinToString(" · ")
    }

    fun formatProgressLine(bundle: MediaDetailBundle): String {
        val media = bundle.media
        if (media.mediaType == MediaType.MOVIE) {
            return when {
                bundle.status.state == TrackingState.COMPLETED && bundle.status.rewatchCount > 1 ->
                    "Watched ${bundle.status.rewatchCount}×"
                bundle.status.state == TrackingState.COMPLETED -> "Watched"
                else -> formatRuntime(media.unitRuntimeMinutes).ifEmpty { "Not watched yet" }
            }
        }
        val singular = bundle.activeUnitSingular
        val plural = bundle.activeUnitPlural
        val total = bundle.effectiveTotalUnits
        val current = bundle.status.currentUnit
        return if (total != null && total > 0) {
            "$current of ${formatUnitCount(total, singular, plural)}"
        } else {
            formatUnitCount(current, singular, plural)
        }
    }

    fun normalizeTitleKey(title: String): String =
        NON_ALPHANUM_REGEX.replace(title.lowercase(Locale.US), " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    fun deduplicateAndRank(
        query: String,
        candidates: List<UnifiedSearchResult>,
    ): ImmutableList<UnifiedSearchResult> {
        if (candidates.isEmpty()) return kotlinx.collections.immutable.persistentListOf()

        val normalizedQuery = normalizeTitleKey(query)
        val queryTokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }

        val deduped = LinkedHashMap<String, UnifiedSearchResult>(candidates.size)
        for (raw in candidates) {
            val cleaned = raw.copy(creatorOrStudio = sanitizeCreator(raw.creatorOrStudio))
            val titleKey = normalizeTitleKey(cleaned.title)
            val bucket = mediaDedupeBucket(cleaned.mediaType)
            val key = if (cleaned.releaseYear != null) {
                "$bucket|$titleKey|${cleaned.releaseYear}"
            } else {
                "$bucket|$titleKey|${cleaned.mediaType.name}"
            }
            val existing = deduped[key]
            deduped[key] = if (existing == null) cleaned else mergePreferredCandidate(existing, cleaned)
        }

        return deduped.values
            .sortedByDescending { item -> scoreResult(item, normalizedQuery, queryTokens) }
            .toImmutableList()
    }

    private fun mediaDedupeBucket(type: MediaType): String =
        when (type) {
            MediaType.MOVIE, MediaType.TV, MediaType.ANIME, MediaType.DONGHUA -> "AV"
            MediaType.BOOK -> "BOOK"
            MediaType.MANGA, MediaType.MANHWA -> "MANGA"
            MediaType.COMIC -> "COMIC"
            MediaType.OTHER -> "OTHER"
        }

    private fun mergePreferredCandidate(
        a: UnifiedSearchResult,
        b: UnifiedSearchResult,
    ): UnifiedSearchResult {
        val primary = if (sourceAuthorityScore(b) > sourceAuthorityScore(a)) b else a
        val secondary = if (primary === b) a else b
        return primary.copy(
            posterUrl = primary.posterUrl ?: secondary.posterUrl,
            backdropUrl = primary.backdropUrl ?: secondary.backdropUrl,
            synopsis = primary.synopsis.ifBlank { secondary.synopsis },
            releaseYear = primary.releaseYear ?: secondary.releaseYear,
            totalUnits = primary.totalUnits ?: secondary.totalUnits,
            totalPages = primary.totalPages ?: secondary.totalPages,
            genres = if (primary.genres.isNotEmpty()) primary.genres else secondary.genres,
            averageRating = primary.averageRating ?: secondary.averageRating,
            creatorOrStudio = sanitizeCreator(primary.creatorOrStudio)
                ?: sanitizeCreator(secondary.creatorOrStudio),
            popularityScore = maxOf(primary.popularityScore ?: 0.0, secondary.popularityScore ?: 0.0),
            fromCache = primary.fromCache && secondary.fromCache,
        )
    }

    private fun sourceAuthorityScore(item: UnifiedSearchResult): Int {
        val base = when (item.mediaType) {
            MediaType.ANIME, MediaType.DONGHUA, MediaType.MANGA, MediaType.MANHWA ->
                when (item.source) {
                    MediaSource.ANILIST -> 100
                    MediaSource.TMDB -> 40
                    else -> 20
                }
            MediaType.MOVIE, MediaType.TV ->
                when {
                    item.source == MediaSource.ANILIST -> 85 // Prefer AniList when anime series crosses over
                    item.source == MediaSource.TMDB -> 90
                    else -> 30
                }
            MediaType.COMIC -> if (item.source == MediaSource.METRON) 100 else 30
            MediaType.BOOK ->
                when (item.source) {
                    MediaSource.GOOGLE_BOOKS -> 95
                    MediaSource.OPEN_LIBRARY -> 85
                    else -> 30
                }
            MediaType.OTHER -> 10
        }
        val bonus = (if (item.posterUrl != null) 8 else 0) +
            (if ((item.totalUnits ?: item.totalPages) != null) 5 else 0) +
            (if (sanitizeCreator(item.creatorOrStudio) != null) 4 else 0)
        return base + bonus
    }

    private fun scoreResult(
        item: UnifiedSearchResult,
        normalizedQuery: String,
        queryTokens: List<String>,
    ): Double {
        val normTitle = normalizeTitleKey(item.title)
        val normAlt = item.originalTitle?.let(::normalizeTitleKey).orEmpty()

        val titleMatch = when {
            normalizedQuery.isEmpty() -> 0.0
            normTitle == normalizedQuery || normAlt == normalizedQuery -> 10_000.0
            normTitle.startsWith(normalizedQuery) -> 5_500.0
            queryTokens.isNotEmpty() && queryTokens.all { normTitle.contains(it) } -> 3_000.0
            normTitle.contains(normalizedQuery) -> 1_600.0
            normAlt.contains(normalizedQuery) -> 900.0
            else -> 200.0
        }

        val authority = sourceAuthorityScore(item) * 2.0
        val artBonus = if (item.posterUrl != null) 250.0 else 0.0
        val ratingBonus = (item.averageRating ?: 5.0) * 18.0
        val popularityBonus = (item.popularityScore ?: 0.0).coerceAtMost(500.0)
        return titleMatch + authority + artBonus + ratingBonus + popularityBonus
    }
}
