package com.triack.app.presentation.library

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.TriackProgressRing
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState

@Composable
fun LibraryRoute(
    onOpenMediaDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LibraryEffect.OpenMediaDetail -> onOpenMediaDetail(effect.mediaId)
                is LibraryEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    LibraryScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onOpenMediaDetail = onOpenMediaDetail,
        onOpenSearch = onOpenSearch,
        onIntent = viewModel::onIntent,
    )
}

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    snackbarHostState: SnackbarHostState,
    onOpenMediaDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onIntent: (LibraryIntent) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val reducedMotion = LocalReducedMotion.current

    Scaffold(
        containerColor = TriackColors.VoidCanvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 92.dp)
                        .fillMaxWidth()
                        .clip(TriackShapes.ControlShape)
                        .background(TriackColors.InteractiveCard)
                        .hairlineBorder(shape = TriackShapes.ControlShape)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TriackColors.VoidCanvas),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
            ) {
                item(key = "library_header", contentType = "library_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Library",
                                    style = TriackTypography.HeroTitle,
                                )
                                Text(
                                    text = if (uiState.allItems.isEmpty()) {
                                        "Films, series, books, manga, and comics"
                                    } else {
                                        "${uiState.allItems.size} titles · ${uiState.activeCount} active"
                                    },
                                    style = TriackTypography.NumericMeta,
                                )
                            }

                            val addInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .triackPressScale(addInteraction)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = addInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                        onClickLabel = "Add custom title",
                                    ) {
                                        haptics.tick()
                                        onIntent(LibraryIntent.OpenCustomAdd)
                                    },
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(TriackColors.InteractiveCard)
                                        .hairlineBorder(shape = CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add custom title",
                                        tint = TriackColors.ObsidianPearl,
                                        modifier = Modifier.size(20.dp),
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
                            LibraryFilterChip(
                                label = "All",
                                selected = uiState.selectedTypeFilter == null,
                                onClick = {
                                    haptics.tick()
                                    onIntent(LibraryIntent.FilterByType(null))
                                },
                            )
                            MediaType.entries.forEach { type ->
                                LibraryFilterChip(
                                    label = type.displayName,
                                    selected = uiState.selectedTypeFilter == type,
                                    onClick = {
                                        haptics.tick()
                                        onIntent(LibraryIntent.FilterByType(type))
                                    },
                                )
                            }
                        }
                    }
                }

                when {
                    uiState.isLoading -> {
                        items(
                            count = 4,
                            key = { "lib_shimmer_$it" },
                            contentType = { "shimmer_skeleton" },
                        ) {
                            ShimmerSkeletonCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                                    .height(92.dp),
                            )
                        }
                    }

                    uiState.allItems.isEmpty() -> {
                        item(key = "library_empty_card", contentType = "empty_card") {
                            TonalPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                cornerRadius = TriackShapes.HeroCorner,
                                containerColor = TriackColors.ElevatedSurface,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Text(
                                        text = "No titles tracked yet",
                                        style = TriackTypography.SectionTitle,
                                    )
                                    Text(
                                        text = "Load a sample shelf to preview progress logging and analytics, or add your own title.",
                                        style = TriackTypography.Body,
                                    )

                                    val showcaseInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 50.dp)
                                            .triackPressScale(showcaseInteraction)
                                            .clip(TriackShapes.PillShape)
                                            .background(TriackColors.ActionIvory)
                                            .clickable(
                                                interactionSource = showcaseInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                            ) {
                                                haptics.confirm()
                                                onIntent(LibraryIntent.LoadShowcaseLibrary)
                                            }
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Load Sample Library",
                                            style = TriackTypography.ButtonLabel,
                                            color = TriackColors.VoidCanvas,
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        val addCustomInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .triackPressScale(addCustomInteraction)
                                                .clip(TriackShapes.ControlShape)
                                                .background(TriackColors.InteractiveCard)
                                                .hairlineBorder(shape = TriackShapes.ControlShape)
                                                .clickable(
                                                    interactionSource = addCustomInteraction,
                                                    indication = LocalIndication.current,
                                                    role = Role.Button,
                                                ) {
                                                    haptics.tick()
                                                    onIntent(LibraryIntent.OpenCustomAdd)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Add Custom",
                                                style = TriackTypography.ChipLabel,
                                            )
                                        }
                                        val searchInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .triackPressScale(searchInteraction)
                                                .clip(TriackShapes.ControlShape)
                                                .background(TriackColors.InteractiveCard)
                                                .hairlineBorder(shape = TriackShapes.ControlShape)
                                                .clickable(
                                                    interactionSource = searchInteraction,
                                                    indication = LocalIndication.current,
                                                    role = Role.Button,
                                                ) {
                                                    haptics.tick()
                                                    onOpenSearch()
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Discover Catalog",
                                                style = TriackTypography.ChipLabel,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    uiState.filteredItems.isEmpty() -> {
                        item(key = "library_filter_empty", contentType = "filter_empty") {
                            TonalPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                cornerRadius = TriackShapes.CardCorner,
                            ) {
                                Text(
                                    text = "No entries in this category.",
                                    style = TriackTypography.Body,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    }

                    else -> {
                        if (uiState.upNextItems.isNotEmpty()) {
                            item(key = "up_next_header", contentType = "section_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Up Next",
                                        style = TriackTypography.SectionTitle,
                                    )
                                    Text(
                                        text = "${uiState.upNextItems.size}",
                                        style = TriackTypography.NumericMeta,
                                    )
                                }
                            }

                            item(key = "up_next_rail", contentType = "poster_rail") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = uiState.upNextItems,
                                        key = { "spotlight_${it.media.id}" },
                                        contentType = { "spotlight_poster" },
                                    ) { bundle ->
                                        SpotlightPosterCard(
                                            bundle = bundle,
                                            onOpenDetail = {
                                                haptics.tick()
                                                onOpenMediaDetail(bundle.media.id)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "collection_header", contentType = "section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Collection",
                                    style = TriackTypography.SectionTitle,
                                )
                                Text(
                                    text = "${uiState.filteredItems.size} entries",
                                    style = TriackTypography.NumericMeta,
                                )
                            }
                        }

                        item(key = "collection_group", contentType = "collection_list") {
                            TonalPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                cornerRadius = TriackShapes.CardCorner,
                                containerColor = TriackColors.ElevatedSurface,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    uiState.filteredItems.forEachIndexed { index, bundle ->
                                        LibraryCollectionRow(
                                            bundle = bundle,
                                            sharedScope = if (reducedMotion) null else sharedScope,
                                            animatedScope = if (reducedMotion) null else animatedScope,
                                            onOpenDetail = {
                                                haptics.tick()
                                                onOpenMediaDetail(bundle.media.id)
                                            },
                                            onQuickNext = {
                                                haptics.confirm()
                                                onIntent(LibraryIntent.QuickAdvanceNext(bundle))
                                            },
                                        )
                                        if (index < uiState.filteredItems.lastIndex) {
                                            TriackHairlineDivider(
                                                modifier = Modifier.padding(start = 80.dp, end = 16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isCustomAddOpen) {
                CustomMediaAddSheet(
                    onDismiss = { onIntent(LibraryIntent.CloseCustomAdd) },
                    onCreate = { title, mediaType, totalUnits, runtime, genre ->
                        onIntent(
                            LibraryIntent.CreateCustomMedia(
                                title = title,
                                mediaType = mediaType,
                                totalUnits = totalUnits,
                                unitRuntimeMinutes = runtime,
                                genre = genre,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SpotlightPosterCard(
    bundle: MediaDetailBundle,
    onOpenDetail: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .width(126.dp)
            .triackPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EditorialPosterPlate(
            title = bundle.media.title,
            mediaType = bundle.media.mediaType,
            posterUrl = bundle.media.posterUrl,
            releaseYear = bundle.media.releaseYear,
            creatorOrStudio = bundle.media.creatorOrStudio,
            progressFraction = bundle.progressFraction,
            progressColor = TriackColors.ChampagneAmber,
            cornerRadius = TriackShapes.PosterCorner,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = bundle.media.title,
                style = TriackTypography.CardTitleCompact,
                color = TriackColors.ObsidianPearl,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${bundle.media.mediaType.unitSingular} ${bundle.nextUnitNumber} · ${bundle.media.unitRuntimeMinutes}m",
                style = TriackTypography.NumericMeta,
                color = TriackColors.SubtleGraphite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryCollectionRow(
    bundle: MediaDetailBundle,
    sharedScope: androidx.compose.animation.SharedTransitionScope?,
    animatedScope: androidx.compose.animation.AnimatedVisibilityScope?,
    onOpenDetail: () -> Unit,
    onQuickNext: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isDone = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val posterModifier = Modifier
            .width(50.dp)
            .aspectRatio(2f / 3f)
            .let { base ->
                if (sharedScope != null && animatedScope != null) {
                    with(sharedScope) {
                        base.sharedElement(
                            sharedContentState = rememberSharedContentState(
                                key = "poster_${bundle.media.id}",
                            ),
                            animatedVisibilityScope = animatedScope,
                            boundsTransform = TriackMotion.PosterBoundsTransform,
                        )
                    }
                } else {
                    base
                }
            }

        EditorialPosterPlate(
            title = bundle.media.title,
            mediaType = bundle.media.mediaType,
            posterUrl = bundle.media.posterUrl,
            releaseYear = bundle.media.releaseYear,
            creatorOrStudio = bundle.media.creatorOrStudio,
            compactFallback = true,
            cornerRadius = 6.dp,
            modifier = posterModifier,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = bundle.media.title,
                    style = TriackTypography.CardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (bundle.status.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "Pinned",
                        tint = TriackColors.ChampagneAmber,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Text(
                text = listOfNotNull(
                    bundle.media.mediaType.displayName,
                    bundle.media.releaseYear?.toString(),
                    bundle.media.creatorOrStudio,
                ).joinToString(" · "),
                style = TriackTypography.NumericMeta,
                color = TriackColors.SubtleGraphite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isDone) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = TriackColors.JadeMint,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Completed",
                        style = TriackTypography.NumericMeta,
                        color = TriackColors.JadeMint,
                    )
                } else {
                    TriackProgressRing(
                        progress = bundle.progressFraction,
                        activeColor = TriackColors.ChampagneAmber,
                        modifier = Modifier.size(13.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RollingNumberText(
                            value = bundle.status.currentUnit,
                            style = TriackTypography.NumericMeta.copy(fontWeight = FontWeight.SemiBold),
                            color = TriackColors.ObsidianPearl,
                        )
                        Text(
                            text = bundle.media.totalUnits?.let { " of $it ${bundle.media.mediaType.unitPlural.lowercase()}" }
                                ?: " ${bundle.media.mediaType.unitPlural.lowercase()}",
                            style = TriackTypography.NumericMeta,
                        )
                    }
                }
            }
        }

        if (!bundle.isAtFinalUnit) {
            val plusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .triackPressScale(plusInteraction)
                    .clip(TriackShapes.ControlShape)
                    .clickable(
                        interactionSource = plusInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Advance ${bundle.media.title}",
                        onClick = onQuickNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(TriackShapes.ChipShape)
                        .background(TriackColors.InteractiveCard)
                        .hairlineBorder(shape = TriackShapes.ChipShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+1",
                        style = TriackTypography.ChipLabel,
                        color = TriackColors.ObsidianPearl,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryFilterChip(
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
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(
                    if (selected) TriackColors.ActionIvory
                    else TriackColors.ElevatedSurface,
                )
                .let { mod ->
                    if (selected) mod else mod.hairlineBorder(shape = shape)
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = TriackTypography.ChipLabel,
                color = if (selected) TriackColors.VoidCanvas else TriackColors.MutedTitanium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CustomMediaAddSheet(
    onDismiss: () -> Unit,
    onCreate: (title: String, mediaType: MediaType, totalUnits: Int?, runtime: Int, genre: String) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(MediaType.TV) }
    var totalUnitsRaw by rememberSaveable { mutableStateOf("12") }
    var runtimeRaw by rememberSaveable { mutableStateOf("24") }
    var genreRaw by rememberSaveable { mutableStateOf("Drama") }
    val canSubmit = title.isNotBlank()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TriackColors.ObsidianPearl,
        unfocusedBorderColor = TriackColors.Hairline,
        focusedTextColor = TriackColors.ObsidianPearl,
        unfocusedTextColor = TriackColors.ObsidianPearl,
        focusedLabelColor = TriackColors.ObsidianPearl,
        unfocusedLabelColor = TriackColors.MutedTitanium,
        cursorColor = TriackColors.ChampagneAmber,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TriackColors.ElevatedSurface,
        contentColor = TriackColors.ObsidianPearl,
        scrimColor = Color.Black.copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Add Custom Title",
                style = TriackTypography.SectionTitle,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MediaType.entries.forEach { type ->
                    LibraryFilterChip(
                        label = type.displayName,
                        selected = selectedType == type,
                        onClick = {
                            haptics.tick()
                            selectedType = type
                        },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = totalUnitsRaw,
                    onValueChange = { totalUnitsRaw = it.filter(Char::isDigit) },
                    label = { Text("Total ${selectedType.unitPlural}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = runtimeRaw,
                    onValueChange = { runtimeRaw = it.filter(Char::isDigit) },
                    label = { Text("Min / ${selectedType.unitSingular}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = genreRaw,
                onValueChange = { genreRaw = it },
                label = { Text("Primary Genre") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            val createInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .triackPressScale(interactionSource = createInteraction, enabled = canSubmit)
                    .clip(TriackShapes.PillShape)
                    .background(
                        if (canSubmit) TriackColors.ActionIvory
                        else TriackColors.InteractiveCard,
                    )
                    .clickable(
                        interactionSource = createInteraction,
                        indication = LocalIndication.current,
                        enabled = canSubmit,
                        role = Role.Button,
                    ) {
                        haptics.confirm()
                        onCreate(
                            title,
                            selectedType,
                            totalUnitsRaw.toIntOrNull(),
                            runtimeRaw.toIntOrNull() ?: 24,
                            genreRaw,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Add & Open Tracker",
                    style = TriackTypography.ButtonLabel,
                    color = if (canSubmit) TriackColors.VoidCanvas else TriackColors.SubtleGraphite,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
