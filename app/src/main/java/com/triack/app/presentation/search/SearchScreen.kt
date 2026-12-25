package com.triack.app.presentation.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.EditorialRevealItem
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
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
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.UnifiedSearchResult

@Composable
fun SearchRoute(
    onOpenMediaDetail: (String) -> Unit,
    onOpenVaultSettings: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchEffect.NavigateToMediaDetail -> onOpenMediaDetail(effect.mediaId)
                is SearchEffect.NavigateToVaultSettings -> onOpenVaultSettings()
                is SearchEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    SearchScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
    )
}

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    snackbarHostState: SnackbarHostState,
    onIntent: (SearchIntent) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val palette = TriackThemeTokens.palette
    var searchFocused by remember { mutableStateOf(false) }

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
                .background(palette.canvas)
                .imePadding(),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item(key = "search_header", contentType = "search_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Search",
                        style = TriackTypography.HeroTitle,
                        color = palette.textPrimary,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(TriackShapes.CardShape)
                            .background(palette.card)
                            .hairlineBorder(
                                shape = TriackShapes.CardShape,
                                color = if (searchFocused || uiState.query.isNotBlank()) {
                                    palette.textPrimary.copy(alpha = 0.28f)
                                } else {
                                    palette.border
                                },
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (searchFocused) palette.textPrimary else palette.textSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (uiState.query.isEmpty()) {
                                Text(
                                    text = "Search movies, series, anime, manga, comics, books…",
                                    style = TriackTypography.Body,
                                    color = palette.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = uiState.query,
                                onValueChange = { onIntent(SearchIntent.QueryChanged(it)) },
                                singleLine = true,
                                textStyle = TriackTypography.CardTitle.copy(color = palette.textPrimary),
                                cursorBrush = SolidColor(palette.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { onIntent(SearchIntent.SubmitSearch) },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused }
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type == KeyEventType.KeyDown &&
                                            keyEvent.key == Key.Escape &&
                                            uiState.query.isNotEmpty()
                                        ) {
                                            onIntent(SearchIntent.ClearQuery)
                                            true
                                        } else {
                                            false
                                        }
                                    },
                            )
                        }
                        if (uiState.query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onIntent(SearchIntent.ClearQuery)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .triackDirectionalKeys(
                                onPrevious = {
                                    val entries = SearchMediaCategory.entries
                                    val idx = uiState.selectedCategory.ordinal
                                    onIntent(SearchIntent.SelectCategory(entries[(idx - 1 + entries.size) % entries.size]))
                                },
                                onNext = {
                                    val entries = SearchMediaCategory.entries
                                    val idx = uiState.selectedCategory.ordinal
                                    onIntent(SearchIntent.SelectCategory(entries[(idx + 1) % entries.size]))
                                },
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchMediaCategory.entries.forEach { category ->
                            MediaCategoryFilterChip(
                                label = category.label,
                                selected = uiState.selectedCategory == category,
                                onClick = {
                                    haptics.tick()
                                    onIntent(SearchIntent.SelectCategory(category))
                                },
                            )
                        }
                    }
                }
            }

            if (uiState.isSearching) {
                items(
                    count = 4,
                    key = { "shimmer_$it" },
                    contentType = { "shimmer_skeleton" },
                ) {
                    ShimmerSkeletonCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                            .height(92.dp),
                    )
                }
            } else if (uiState.missingCategoryPrompt != null) {
                item(key = "missing_key_card", contentType = "missing_key_card") {
                    val prompt = uiState.missingCategoryPrompt
                    TonalPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        cornerRadius = TriackShapes.HeroCorner,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = prompt.message,
                                style = TriackTypography.Body,
                                color = palette.textPrimary,
                            )
                            val vaultInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(vaultInteraction)
                                    .triackFocusRing(shape = TriackShapes.PillShape)
                                    .clip(TriackShapes.PillShape)
                                    .background(palette.activePillBg)
                                    .clickable(
                                        interactionSource = vaultInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                    ) {
                                        haptics.tick()
                                        onIntent(SearchIntent.OpenVaultSettings)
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
            } else if (uiState.query.trim().length < 2) {
                item(key = "search_idle_hint", contentType = "idle_hint") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Find anything to track",
                            style = TriackTypography.SectionTitle,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "Type at least 2 characters to search movies, series, anime, manga, books, and comics.",
                            style = TriackTypography.Body,
                            color = palette.textSecondary,
                        )
                    }
                }
            } else if (uiState.visibleResults.isEmpty()) {
                item(key = "search_no_results", contentType = "empty_results") {
                    Text(
                        text = "No matching titles found for \"${uiState.query.trim()}\".",
                        style = TriackTypography.Body,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            } else {
                val totalCount = uiState.visibleResults.size
                itemsIndexed(
                    items = uiState.visibleResults,
                    key = { _, item -> "search_${item.id}" },
                    contentType = { _, _ -> "search_result" },
                ) { index, result ->
                    EditorialRevealItem(
                        index = index,
                        key = uiState.query to uiState.selectedCategory,
                    ) {
                        UnifiedSearchResultRow(
                            result = result,
                            alreadyInLibrary = result.id in uiState.importedMediaIds,
                            isFirst = index == 0,
                            isLast = index == totalCount - 1,
                            onClick = { onIntent(SearchIntent.ImportAndOpenMedia(result)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedSearchResultRow(
    result: UnifiedSearchResult,
    alreadyInLibrary: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val reducedMotion = LocalReducedMotion.current
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val groupShape = remember(isFirst, isLast) {
        when {
            isFirst && isLast -> RoundedCornerShape(TriackShapes.CardCorner)
            isFirst -> RoundedCornerShape(topStart = TriackShapes.CardCorner, topEnd = TriackShapes.CardCorner)
            isLast -> RoundedCornerShape(bottomStart = TriackShapes.CardCorner, bottomEnd = TriackShapes.CardCorner)
            else -> RoundedCornerShape(0.dp)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val subtitle = remember(result) { MediaNormalizer.formatSearchSubtitle(result) }
    val sanitizedCreator = remember(result.creatorOrStudio) {
        MediaNormalizer.sanitizeCreator(result.creatorOrStudio)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .triackFocusRing(shape = groupShape)
            .clip(groupShape)
            .background(palette.card)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 84.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorialPosterPlate(
                title = result.title,
                mediaType = result.mediaType,
                posterUrl = result.posterUrl,
                releaseYear = result.releaseYear,
                creatorOrStudio = sanitizedCreator,
                compactFallback = true,
                cornerRadius = TriackShapes.PosterCorner,
                modifier = Modifier
                    .width(48.dp)
                    .aspectRatio(2f / 3f)
                    .let { base ->
                        if (!reducedMotion && sharedScope != null && animatedScope != null) {
                            with(sharedScope) {
                                base.sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "poster_${result.id}"),
                                    animatedVisibilityScope = animatedScope,
                                    boundsTransform = TriackMotion.PosterBoundsTransform,
                                )
                            }
                        } else {
                            base
                        }
                    },
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = result.title,
                    style = TriackTypography.CardTitle,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = TriackTypography.NumericMeta.tabular,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sanitizedCreator.isNullOrBlank()) {
                    Text(
                        text = sanitizedCreator,
                        style = TriackTypography.NumericMeta,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(TriackShapes.PillShape)
                    .background(
                        if (alreadyInLibrary) palette.elevated else palette.activePillBg,
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = alreadyInLibrary,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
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
                    label = "searchTrackBadge",
                ) { tracked ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (tracked) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (tracked) TriackColors.JadeMint else palette.activePillContent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (tracked) "In Library" else "Track",
                            style = TriackTypography.ChipLabel,
                            color = if (tracked) palette.textPrimary else palette.activePillContent,
                        )
                    }
                }
            }
        }

        if (!isLast) {
            TriackHairlineDivider(
                modifier = Modifier.padding(start = 76.dp, end = 14.dp),
                color = palette.borderSubtle,
            )
        }
    }
}

@Composable
private fun MediaCategoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val shape = TriackShapes.PillShape
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = shape)
            .clip(shape)
            .background(
                if (selected) palette.activePillBg else palette.card,
            )
            .let { mod ->
                if (selected) {
                    mod
                } else {
                    mod.hairlineBorder(shape = shape, color = palette.border)
                }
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
