package com.triack.app.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.EditorialRevealItem
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.UnifiedSearchResult
import java.util.Locale
import kotlin.math.absoluteValue

@Composable
fun HomeRoute(
    onOpenMediaDetail: (String) -> Unit,
    onOpenVaultSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.NavigateToMediaDetail -> onOpenMediaDetail(effect.mediaId)
                is HomeEffect.NavigateToVaultSettings -> onOpenVaultSettings()
                is HomeEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    HomeScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onIntent: (HomeIntent) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current

    Scaffold(
        containerColor = palette.canvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 104.dp)
                        .fillMaxWidth()
                        .clip(TriackShapes.CardShape)
                        .background(palette.elevated)
                        .hairlineBorder(shape = TriackShapes.CardShape, color = palette.border)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        style = TriackTypography.CardTitleCompact,
                        color = palette.textPrimary,
                    )
                }
            }
        },
    ) { _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item(key = "home_top_bar", contentType = "home_top_bar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Home",
                        style = TriackTypography.HeroTitle,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .triackDirectionalKeys(
                                onPrevious = {
                                    val entries = HomeDiscoveryCategory.entries
                                    val prev = (uiState.selectedCategory.ordinal - 1 + entries.size) % entries.size
                                    haptics.tick()
                                    onIntent(HomeIntent.SelectCategory(entries[prev]))
                                },
                                onNext = {
                                    val entries = HomeDiscoveryCategory.entries
                                    val next = (uiState.selectedCategory.ordinal + 1) % entries.size
                                    haptics.tick()
                                    onIntent(HomeIntent.SelectCategory(entries[next]))
                                },
                            )
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HomeDiscoveryCategory.entries.forEach { category ->
                            HomeCategoryPill(
                                label = category.label,
                                selected = uiState.selectedCategory == category,
                                onClick = {
                                    haptics.tick()
                                    onIntent(HomeIntent.SelectCategory(category))
                                },
                            )
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                item(key = "home_loading", contentType = "home_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        ShimmerSkeletonCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(390.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(3) {
                                ShimmerSkeletonCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(2f / 3f),
                                )
                            }
                        }
                    }
                }
            } else if (uiState.missingCredential != null) {
                item(key = "home_missing_credential", contentType = "home_missing_credential") {
                    val prompt = uiState.missingCredential
                    TonalPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        cornerRadius = TriackShapes.HeroCorner,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "${uiState.selectedCategory.label} Catalog Locked",
                                style = TriackTypography.SectionTitle,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = prompt.message,
                                style = TriackTypography.Body,
                                color = palette.textSecondary,
                            )
                            val vaultBtnInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(vaultBtnInteraction)
                                    .triackFocusRing(shape = TriackShapes.PillShape)
                                    .clip(TriackShapes.PillShape)
                                    .background(palette.activePillBg)
                                    .clickable(
                                        interactionSource = vaultBtnInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                    ) {
                                        haptics.tick()
                                        onIntent(HomeIntent.OpenVaultSettings)
                                    }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = prompt.actionLabel,
                                    style = TriackTypography.ButtonLabel,
                                    color = palette.activePillContent,
                                )
                            }
                        }
                    }
                }
            } else if (uiState.errorMessage != null && uiState.topTenHero.isEmpty()) {
                item(key = "home_error", contentType = "home_error") {
                    TonalPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        cornerRadius = TriackShapes.HeroCorner,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Unable to load ${uiState.selectedCategory.label}",
                                style = TriackTypography.CardTitle,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = uiState.errorMessage,
                                style = TriackTypography.BodyCompact,
                                color = palette.textSecondary,
                            )
                            val retryInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(retryInteraction)
                                    .triackFocusRing(shape = TriackShapes.PillShape)
                                    .clip(TriackShapes.PillShape)
                                    .background(palette.activePillBg)
                                    .clickable(
                                        interactionSource = retryInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                    ) {
                                        haptics.tick()
                                        onIntent(HomeIntent.RefreshFeed)
                                    }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Retry",
                                    style = TriackTypography.ButtonLabel,
                                    color = palette.activePillContent,
                                )
                            }
                        }
                    }
                }
            } else {
                if (uiState.topTenHero.isNotEmpty()) {
                    item(key = "home_hero_carousel", contentType = "hero_carousel") {
                        TopTenHeroCarousel(
                            items = uiState.topTenHero,
                            importedMediaIds = uiState.importedMediaIds,
                            onOpenDetail = { onIntent(HomeIntent.OpenItemDetail(it)) },
                            onToggleTrack = { onIntent(HomeIntent.QuickTrackItem(it)) },
                        )
                    }
                }

                if (uiState.trendingNow.isNotEmpty()) {
                    item(key = "home_trending_rail", contentType = "trending_rail") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Trending Now",
                                style = TriackTypography.SectionTitle,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    items = uiState.trendingNow,
                                    key = { "trend_${it.id}" },
                                    contentType = { "trending_poster" },
                                ) { item ->
                                    DiscoveryRailPosterCard(
                                        item = item,
                                        onClick = { onIntent(HomeIntent.OpenItemDetail(item)) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.popularGrid.isNotEmpty()) {
                    item(key = "home_popular_header", contentType = "popular_header") {
                        Text(
                            text = "Popular & Top Rated",
                            style = TriackTypography.SectionTitle,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp),
                        )
                    }

                    val heroIds = uiState.topTenHero.mapTo(hashSetOf()) { it.id }
                    val rows = (uiState.popularGrid.size + 2) / 3
                    items(
                        count = rows,
                        key = { "pop_row_$it" },
                        contentType = { "popular_grid_row" },
                    ) { rowIndex ->
                        val startIdx = rowIndex * 3
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (col in 0 until 3) {
                                val item = uiState.popularGrid.getOrNull(startIdx + col)
                                if (item != null) {
                                    EditorialRevealItem(
                                        index = startIdx + col,
                                        key = uiState.selectedCategory,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        DiscoveryGridPosterCard(
                                            item = item,
                                            sharedPosterKey = if (item.id !in heroIds) "poster_${item.id}" else null,
                                            onClick = { onIntent(HomeIntent.OpenItemDetail(item)) },
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTenHeroCarousel(
    items: List<UnifiedSearchResult>,
    importedMediaIds: Set<String>,
    onOpenDetail: (UnifiedSearchResult) -> Unit,
    onToggleTrack: (UnifiedSearchResult) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val reducedMotion = LocalReducedMotion.current
    val pagerState = rememberPagerState(pageCount = { items.size })

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { pageIndex ->
            val item = items[pageIndex]
            val isTracked = item.id in importedMediaIds
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue

            HeroCarouselCard(
                rank = pageIndex + 1,
                item = item,
                isTracked = isTracked,
                sharedPosterKey = if (pageIndex == pagerState.currentPage) "poster_${item.id}" else null,
                onOpenDetail = { onOpenDetail(item) },
                onToggleTrack = { onToggleTrack(item) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(412.dp)
                    .let { mod ->
                        if (reducedMotion) {
                            mod
                        } else {
                            mod.graphicsLayer {
                                val scale = 1f - (pageOffset.coerceIn(0f, 1f) * 0.04f)
                                scaleX = scale
                                scaleY = scale
                            }
                        }
                    },
            )
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(items.size) { index ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 20.dp else 5.dp,
                        animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
                        label = "heroDotWidth",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(dotWidth)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) palette.textPrimary else palette.textTertiary.copy(alpha = 0.4f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCarouselCard(
    rank: Int,
    item: UnifiedSearchResult,
    isTracked: Boolean,
    onOpenDetail: () -> Unit,
    onToggleTrack: () -> Unit,
    modifier: Modifier = Modifier,
    sharedPosterKey: String? = null,
) {
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val shape = RoundedCornerShape(24.dp)
    val cardInteraction = remember { MutableInteractionSource() }
    val artworkModel = item.backdropUrl ?: item.posterUrl
    val imageFailed = remember(artworkModel) { androidx.compose.runtime.mutableStateOf(false) }

    Box(
        modifier = modifier
            .let { base ->
                if (!reducedMotion && sharedPosterKey != null && sharedScope != null && animatedScope != null) {
                    with(sharedScope) {
                        base.sharedElement(
                            sharedContentState = rememberSharedContentState(key = sharedPosterKey),
                            animatedVisibilityScope = animatedScope,
                            boundsTransform = TriackMotion.PosterBoundsTransform,
                        )
                    }
                } else {
                    base
                }
            }
            .triackPressScale(cardInteraction)
            .triackFocusRing(shape = shape)
            .clip(shape)
            .background(TriackColors.ElevatedSurface)
            .hairlineBorder(shape = shape, color = Color.White.copy(alpha = 0.12f))
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            ),
    ) {
        if (!artworkModel.isNullOrBlank() && !imageFailed.value) {
            AsyncImage(
                model = artworkModel,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onError = { imageFailed.value = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            EditorialPosterPlate(
                title = item.title,
                mediaType = item.mediaType,
                posterUrl = null,
                showFallbackMetadata = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Bottom dark editorial scrim so white typography always reads cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.15f),
                        0.42f to Color.Black.copy(alpha = 0.35f),
                        1f to Color.Black.copy(alpha = 0.94f),
                    ),
                ),
        )

        // Top row: Doto #01..#10 rank badge + rating badge
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(TriackShapes.PillShape)
                    .background(Color(0xBD101010))
                    .hairlineBorder(shape = TriackShapes.PillShape, color = Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "#${rank.toString().padStart(2, '0')}",
                    style = TriackTypography.DotoRank,
                    color = Color.White,
                )
            }

            item.averageRating?.let { rating ->
                Box(
                    modifier = Modifier
                        .clip(TriackShapes.PillShape)
                        .background(Color(0xBD101010))
                        .hairlineBorder(shape = TriackShapes.PillShape, color = Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = TriackColors.SignatureVolt,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = formatTabularText(String.format(Locale.US, "%.1f", rating)),
                            style = TriackTypography.ChipLabel,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Bottom overlay: genre/year chips, title, subtitle, frosted Track button
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val metaTags = buildList {
                item.releaseYear?.let { add(it.toString()) }
                item.genres.take(2).forEach { add(it) }
            }
            if (metaTags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    metaTags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(TriackShapes.PillShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = tag,
                                style = TriackTypography.NumericMeta,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Text(
                text = item.title,
                style = TriackTypography.DisplayTitle,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = MediaNormalizer.formatSearchSubtitle(item),
                        style = TriackTypography.NumericMeta,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MediaNormalizer.sanitizeCreator(item.creatorOrStudio)?.let { creator ->
                        Text(
                            text = creator,
                            style = TriackTypography.NumericMeta,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                val toggleInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .triackPressScale(toggleInteraction)
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .background(
                            if (isTracked) Color(0xCC181818) else Color.White,
                        )
                        .hairlineBorder(
                            shape = TriackShapes.PillShape,
                            color = if (isTracked) Color.White.copy(alpha = 0.20f) else Color.Transparent,
                        )
                        .clickable(
                            interactionSource = toggleInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                        ) {
                            haptics.confirm()
                            onToggleTrack()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = isTracked,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (fadeIn(TriackMotion.snapSpring()) + scaleIn(
                                    initialScale = 0.88f,
                                    animationSpec = TriackMotion.snapSpring(),
                                )) togetherWith (fadeOut(TriackMotion.snapSpring()) + scaleOut(
                                    targetScale = 0.88f,
                                    animationSpec = TriackMotion.snapSpring(),
                                ))
                            }
                        },
                        label = "heroTrackPill",
                    ) { tracked ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (tracked) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (tracked) TriackColors.SignatureVolt else Color(0xFF0A0A0A),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (tracked) "In Library" else "Track",
                                style = TriackTypography.ChipLabel,
                                color = if (tracked) Color.White else Color(0xFF0A0A0A),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryRailPosterCard(
    item: UnifiedSearchResult,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    val posterShape = RoundedCornerShape(TriackShapes.PosterCorner)
    Column(
        modifier = Modifier
            .width(122.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = posterShape)
            .clip(posterShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EditorialPosterPlate(
            title = item.title,
            mediaType = item.mediaType,
            posterUrl = item.posterUrl,
            releaseYear = item.releaseYear,
            creatorOrStudio = MediaNormalizer.sanitizeCreator(item.creatorOrStudio),
            cornerRadius = TriackShapes.PosterCorner,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        )
        Text(
            text = item.title,
            style = TriackTypography.CardTitleCompact,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(
                item.releaseYear?.toString(),
                item.averageRating?.let { "★ ${String.format(Locale.US, "%.1f", it)}" },
            ).joinToString(" · ").ifEmpty { item.mediaType.displayName },
            style = TriackTypography.NumericMeta,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DiscoveryGridPosterCard(
    item: UnifiedSearchResult,
    onClick: () -> Unit,
    sharedPosterKey: String? = null,
) {
    val palette = TriackThemeTokens.palette
    val reducedMotion = LocalReducedMotion.current
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val interaction = remember { MutableInteractionSource() }
    val posterShape = RoundedCornerShape(TriackShapes.PosterCorner)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .triackPressScale(interaction)
            .triackFocusRing(shape = posterShape)
            .clip(posterShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EditorialPosterPlate(
            title = item.title,
            mediaType = item.mediaType,
            posterUrl = item.posterUrl,
            releaseYear = item.releaseYear,
            creatorOrStudio = MediaNormalizer.sanitizeCreator(item.creatorOrStudio),
            compactFallback = true,
            cornerRadius = TriackShapes.PosterCorner,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .let { base ->
                    if (!reducedMotion && sharedPosterKey != null && sharedScope != null && animatedScope != null) {
                        with(sharedScope) {
                            base.sharedElement(
                                sharedContentState = rememberSharedContentState(key = sharedPosterKey),
                                animatedVisibilityScope = animatedScope,
                                boundsTransform = TriackMotion.PosterBoundsTransform,
                            )
                        }
                    } else {
                        base
                    }
                },
        )
        Text(
            text = item.title,
            style = TriackTypography.CardTitleCompact,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.releaseYear?.toString()
                ?: MediaNormalizer.sanitizeCreator(item.creatorOrStudio)
                ?: item.mediaType.displayName,
            style = TriackTypography.NumericMeta,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeCategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = TriackShapes.PillShape)
            .clip(TriackShapes.PillShape)
            .background(if (selected) palette.activePillBg else palette.card)
            .let { mod ->
                if (selected) mod else mod.hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TriackTypography.ChipLabel,
            color = if (selected) palette.activePillContent else palette.textSecondary,
        )
    }
}
