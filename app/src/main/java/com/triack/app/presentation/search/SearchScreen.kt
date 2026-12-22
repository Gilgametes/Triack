package com.triack.app.presentation.search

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaSource
import com.triack.app.domain.model.SourceStatusState
import com.triack.app.domain.model.UnifiedSearchResult
import com.triack.app.presentation.search.components.ApiVaultBottomSheet

@Composable
fun SearchRoute(
    onOpenMediaDetail: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchEffect.NavigateToMediaDetail -> onOpenMediaDetail(effect.mediaId)
                is SearchEffect.LaunchAniListCustomTabs -> {
                    viewModel.launchCustomTabsAuth(context, effect.clientId)
                }
                is SearchEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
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
    var searchFocused by remember { mutableStateOf(false) }
    val hasAnyCredentials = uiState.credentials.hasTmdbKey ||
        uiState.credentials.hasAniListToken ||
        uiState.credentials.hasMetronCredentials

    Scaffold(
        containerColor = TriackColors.VoidCanvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 96.dp)
                        .fillMaxWidth()
                        .clip(TriackShapes.CardShape)
                        .background(TriackColors.InteractiveCard)
                        .hairlineBorder(shape = TriackShapes.CardShape, color = TriackColors.Hairline)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        style = TriackTypography.CardTitleCompact,
                        color = TriackColors.ObsidianPearl,
                    )
                }
            }
        },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(bottom = 124.dp),
            ) {
                item(key = "search_header", contentType = "search_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Discover",
                                    style = TriackTypography.HeroTitle,
                                )
                                Text(
                                    text = "AniList, TMDB, and Metron catalogs",
                                    style = TriackTypography.BodyCompact,
                                )
                            }

                            val vaultInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(vaultInteraction)
                                    .clip(TriackShapes.PillShape)
                                    .background(TriackColors.ElevatedSurface)
                                    .hairlineBorder(
                                        shape = TriackShapes.PillShape,
                                        color = TriackColors.Hairline,
                                    )
                                    .clickable(
                                        interactionSource = vaultInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                        onClickLabel = "Open API Key Vault",
                                    ) {
                                        haptics.tick()
                                        onIntent(SearchIntent.OpenVaultSheet)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (hasAnyCredentials) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(TriackColors.JadeMint),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            tint = TriackColors.MutedTitanium,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Text(
                                        text = "Vault",
                                        style = TriackTypography.ChipLabel,
                                        color = TriackColors.ObsidianPearl,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(TriackShapes.CardShape)
                                .background(TriackColors.ElevatedSurface)
                                .hairlineBorder(
                                    shape = TriackShapes.CardShape,
                                    color = if (searchFocused || uiState.query.isNotBlank()) {
                                        TriackColors.SilverMist.copy(alpha = 0.45f)
                                    } else {
                                        TriackColors.Hairline
                                    },
                                )
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (searchFocused) TriackColors.ObsidianPearl else TriackColors.MutedTitanium,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (uiState.query.isEmpty()) {
                                    Text(
                                        text = "Search films, series, manga, or comics…",
                                        style = TriackTypography.Body,
                                        color = TriackColors.SubtleGraphite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = uiState.query,
                                    onValueChange = { onIntent(SearchIntent.QueryChanged(it)) },
                                    singleLine = true,
                                    textStyle = TriackTypography.CardTitle.copy(color = TriackColors.ObsidianPearl),
                                    cursorBrush = SolidColor(TriackColors.ChampagneAmber),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { onIntent(SearchIntent.SubmitSearch) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { searchFocused = it.isFocused },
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
                                        tint = TriackColors.MutedTitanium,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SourceFilterChip(
                                label = "All Sources",
                                selected = uiState.selectedSourceFilter == null,
                                onClick = {
                                    haptics.tick()
                                    onIntent(SearchIntent.SelectSourceFilter(null))
                                },
                            )
                            listOf(
                                MediaSource.ANILIST,
                                MediaSource.TMDB,
                                MediaSource.METRON,
                            ).forEach { source ->
                                SourceFilterChip(
                                    label = source.displayName,
                                    selected = uiState.selectedSourceFilter == source,
                                    onClick = {
                                        haptics.tick()
                                        onIntent(SearchIntent.SelectSourceFilter(source))
                                    },
                                )
                            }
                        }
                    }
                }

                if (uiState.isSearching) {
                    items(
                        count = 3,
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
                } else if (uiState.query.trim().length < 2) {
                    item(key = "search_idle_hint", contentType = "idle_hint") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Search across your catalogs",
                                style = TriackTypography.SectionTitle,
                            )
                            Text(
                                text = "Type at least 2 characters to query AniList immediately, or connect TMDB and Metron keys in Vault. Searches cache offline for 24 hours.",
                                style = TriackTypography.Body,
                            )
                        }
                    }
                } else {
                    uiState.visibleSections.forEach { section ->
                        item(
                            key = "section_hdr_${section.source.name}",
                            contentType = "section_header",
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = section.title,
                                    style = TriackTypography.CardTitle,
                                    color = TriackColors.ObsidianPearl,
                                )
                                if (section.status == SourceStatusState.FROM_CACHE) {
                                    Text(
                                        text = "Cached",
                                        style = TriackTypography.NumericMeta,
                                        color = TriackColors.JadeMint,
                                    )
                                }
                            }
                        }

                        if (section.status == SourceStatusState.MISSING_CREDENTIALS ||
                            section.status == SourceStatusState.ERROR
                        ) {
                            item(
                                key = "section_notice_${section.source.name}",
                                contentType = "section_notice",
                            ) {
                                TonalPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    cornerRadius = TriackShapes.CardCorner,
                                    containerColor = TriackColors.ElevatedSurface,
                                    borderColor = TriackColors.Hairline,
                                    onClick = if (section.status == SourceStatusState.MISSING_CREDENTIALS) {
                                        { onIntent(SearchIntent.OpenVaultSheet) }
                                    } else {
                                        null
                                    },
                                ) {
                                    Text(
                                        text = section.message ?: "Source unavailable",
                                        style = TriackTypography.BodyCompact,
                                        color = if (section.status == SourceStatusState.ERROR) {
                                            TriackColors.CrimsonRuby
                                        } else {
                                            TriackColors.MutedTitanium
                                        },
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                        } else if (section.results.isEmpty()) {
                            item(
                                key = "section_empty_${section.source.name}",
                                contentType = "section_empty",
                            ) {
                                Text(
                                    text = "No matches found in ${section.source.displayName}.",
                                    style = TriackTypography.Body,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                                )
                            }
                        } else {
                            val totalResults = section.results.size
                            itemsIndexed(
                                items = section.results,
                                key = { _, item -> "search_${item.id}" },
                                contentType = { _, _ -> "search_result" },
                            ) { index, result ->
                                SearchResultGroupedRow(
                                    result = result,
                                    alreadyInLibrary = result.id in uiState.importedMediaIds,
                                    isFirst = index == 0,
                                    isLast = index == totalResults - 1,
                                    onClick = { onIntent(SearchIntent.ImportAndOpenMedia(result)) },
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isVaultSheetOpen) {
                ApiVaultBottomSheet(
                    credentials = uiState.credentials,
                    aniListAuthState = uiState.aniListAuthState,
                    onDismiss = { onIntent(SearchIntent.CloseVaultSheet) },
                    onSaveTmdbKey = { onIntent(SearchIntent.SaveTmdbKey(it)) },
                    onSaveMetronCredentials = { u, p -> onIntent(SearchIntent.SaveMetronCredentials(u, p)) },
                    onLaunchAniListOAuth = { clientId -> onIntent(SearchIntent.LaunchAniListOAuth(clientId)) },
                    onValidateManualToken = { token -> onIntent(SearchIntent.ValidateManualAniListToken(token)) },
                    onDisconnectAniList = { onIntent(SearchIntent.DisconnectAniList) },
                    onClearVault = { onIntent(SearchIntent.ClearVaultKeys) },
                )
            }
        }
    }
}

@Composable
private fun SearchResultGroupedRow(
    result: UnifiedSearchResult,
    alreadyInLibrary: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val groupShape = remember(isFirst, isLast) {
        when {
            isFirst && isLast -> RoundedCornerShape(TriackShapes.CardCorner)
            isFirst -> RoundedCornerShape(topStart = TriackShapes.CardCorner, topEnd = TriackShapes.CardCorner)
            isLast -> RoundedCornerShape(bottomStart = TriackShapes.CardCorner, bottomEnd = TriackShapes.CardCorner)
            else -> RoundedCornerShape(0.dp)
        }
    }
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(groupShape)
            .background(TriackColors.ElevatedSurface)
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
                creatorOrStudio = result.creatorOrStudio,
                compactFallback = true,
                cornerRadius = TriackShapes.PosterCorner,
                modifier = Modifier
                    .width(48.dp)
                    .aspectRatio(2f / 3f),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = result.title,
                    style = TriackTypography.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        result.mediaType.displayName,
                        result.releaseYear?.toString(),
                        result.totalUnits?.let { "$it ${result.mediaType.unitPlural}" },
                    ).joinToString(" · "),
                    style = TriackTypography.NumericMeta.tabular,
                    color = TriackColors.MutedTitanium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                result.creatorOrStudio?.let { studio ->
                    Text(
                        text = studio,
                        style = TriackTypography.NumericMeta,
                        color = TriackColors.SubtleGraphite,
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
                        if (alreadyInLibrary) TriackColors.InteractiveCard else TriackColors.ActionIvory,
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (alreadyInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (alreadyInLibrary) TriackColors.JadeMint else TriackColors.VoidCanvas,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (alreadyInLibrary) "Open" else "Track",
                        style = TriackTypography.ChipLabel,
                        color = if (alreadyInLibrary) TriackColors.ObsidianPearl else TriackColors.VoidCanvas,
                    )
                }
            }
        }

        if (!isLast) {
            TriackHairlineDivider(
                modifier = Modifier.padding(start = 76.dp, end = 14.dp),
                color = TriackColors.HairlineSubtle,
            )
        }
    }
}

@Composable
private fun SourceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = TriackShapes.PillShape
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .clip(shape)
            .background(
                if (selected) TriackColors.ActionIvory else TriackColors.ElevatedSurface,
            )
            .let { mod ->
                if (selected) {
                    mod
                } else {
                    mod.hairlineBorder(shape = shape, color = TriackColors.Hairline)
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
            color = if (selected) TriackColors.VoidCanvas else TriackColors.MutedTitanium,
        )
    }
}
