package com.triack.app.presentation.library

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.EditorialRevealItem
import com.triack.app.core.designsystem.components.LiquidGlassIconCircle
import com.triack.app.core.designsystem.components.LiquidGlassPillButton
import com.triack.app.core.designsystem.components.LiquidGlassVariant
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.SlidingSegmentedPillBar
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.components.triackLiquidGlass
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.domain.preferences.LibraryLayoutMode
import kotlin.math.roundToInt

@Composable
fun LibraryRoute(
    onOpenMediaDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    openAddTrigger: Int = 0,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current

    LaunchedEffect(openAddTrigger) {
        if (openAddTrigger > 0) {
            sound.play(TriackSoundEffect.SHEET_OPEN)
            viewModel.onIntent(LibraryIntent.OpenCustomAdd)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LibraryEffect.OpenMediaDetail -> onOpenMediaDetail(effect.mediaId)
                is LibraryEffect.ShowMessage -> {
                    if (effect.canUndoDelete) {
                        sound.play(TriackSoundEffect.REJECT)
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = effect.message,
                        actionLabel = if (effect.canUndoDelete) "Undo" else null,
                        duration = SnackbarDuration.Short,
                    )
                    if (effect.canUndoDelete && result == SnackbarResult.ActionPerformed) {
                        haptics.tick()
                        sound.play(TriackSoundEffect.CLICK)
                        viewModel.onIntent(LibraryIntent.UndoRemoveMedia)
                    }
                }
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
    val palette = TriackThemeTokens.palette
    val shapes = TriackThemeTokens.shapes
    val customization = TriackThemeTokens.customization
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val reducedMotion = LocalReducedMotion.current
    val gridColumns = customization.gridColumnCount.coerceIn(2, 4)
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = palette.canvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 104.dp)
                        .fillMaxWidth()
                        .triackLiquidGlass(
                            shape = shapes.cardShape,
                            variant = LiquidGlassVariant.CHROME_CAPSULE,
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = data.visuals.message,
                        style = TriackTypography.CardTitleCompact,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    data.visuals.actionLabel?.let { label ->
                        Spacer(modifier = Modifier.width(12.dp))
                        val undoInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                .triackPressScale(undoInteraction)
                                .clip(TriackShapes.ChipShape)
                                .clickable(
                                    interactionSource = undoInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                ) {
                                    data.performAction()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = TriackTypography.ChipLabel,
                                color = palette.accent,
                            )
                        }
                    }
                }
            }
        },
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp),
            ) {
                item(key = "library_header", contentType = "library_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = formatTabularText(
                                        if (uiState.allItems.isEmpty()) {
                                            "Movies, TV, anime, manga, comics, books"
                                        } else {
                                            "${MediaNormalizer.formatUnitCount(uiState.allItems.size, "title", "titles")} · ${uiState.activeCount} active"
                                        },
                                    ),
                                    style = TriackTypography.NumericMeta,
                                    color = palette.textSecondary,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LayoutToggleControl(
                                    selectedMode = uiState.layoutMode,
                                    onSelectMode = { mode ->
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.TAB_TICK)
                                        onIntent(LibraryIntent.SetLayoutMode(mode))
                                    },
                                )

                                LiquidGlassIconCircle(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "Add custom title",
                                    sizeDp = 44.dp,
                                    soundEffect = TriackSoundEffect.SHEET_OPEN,
                                    onClick = { onIntent(LibraryIntent.OpenCustomAdd) },
                                )
                            }
                        }

                        // Media type filter pills
                        val typeOptions = remember { listOf<MediaType?>(null) + MediaType.entries }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .triackDirectionalKeys(
                                    onPrevious = {
                                        val idx = typeOptions.indexOf(uiState.selectedTypeFilter).coerceAtLeast(0)
                                        val prev = typeOptions[(idx - 1 + typeOptions.size) % typeOptions.size]
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.TAB_TICK)
                                        onIntent(LibraryIntent.FilterByType(prev))
                                    },
                                    onNext = {
                                        val idx = typeOptions.indexOf(uiState.selectedTypeFilter).coerceAtLeast(0)
                                        val next = typeOptions[(idx + 1) % typeOptions.size]
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.TAB_TICK)
                                        onIntent(LibraryIntent.FilterByType(next))
                                    },
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibraryFilterChip(
                                label = "All",
                                selected = uiState.selectedTypeFilter == null,
                                onClick = {
                                    haptics.tick()
                                    sound.play(TriackSoundEffect.TAB_TICK)
                                    onIntent(LibraryIntent.FilterByType(null))
                                },
                            )
                            MediaType.entries.forEach { type ->
                                LibraryFilterChip(
                                    label = mediaTypeFilterLabel(type),
                                    selected = uiState.selectedTypeFilter == type,
                                    onClick = {
                                        haptics.tick()
                                        sound.play(TriackSoundEffect.TAB_TICK)
                                        onIntent(LibraryIntent.FilterByType(type))
                                    },
                                )
                            }
                        }

                        // Status filter chips + Sort selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                                    .triackDirectionalKeys(
                                        onPrevious = {
                                            val entries = LibraryStatusFilter.entries
                                            val prev = (uiState.selectedStatusFilter.ordinal - 1 + entries.size) % entries.size
                                            haptics.tick()
                                            sound.play(TriackSoundEffect.TAB_TICK)
                                            onIntent(LibraryIntent.FilterByStatus(entries[prev]))
                                        },
                                        onNext = {
                                            val entries = LibraryStatusFilter.entries
                                            val next = (uiState.selectedStatusFilter.ordinal + 1) % entries.size
                                            haptics.tick()
                                            sound.play(TriackSoundEffect.TAB_TICK)
                                            onIntent(LibraryIntent.FilterByStatus(entries[next]))
                                        },
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LibraryStatusFilter.entries.forEach { status ->
                                    LibraryCompactFilterChip(
                                        label = status.label,
                                        selected = uiState.selectedStatusFilter == status,
                                        onClick = {
                                            haptics.tick()
                                            sound.play(TriackSoundEffect.TAB_TICK)
                                            onIntent(LibraryIntent.FilterByStatus(status))
                                        },
                                    )
                                }
                            }

                            Box {
                                val sortInteraction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .triackPressScale(sortInteraction)
                                        .triackFocusRing(shape = TriackShapes.PillShape, ringColor = palette.accent)
                                        .triackLiquidGlass(
                                            shape = TriackShapes.PillShape,
                                            variant = LiquidGlassVariant.ACTION_PILL,
                                            elevation = 2.dp,
                                        )
                                        .clickable(
                                            interactionSource = sortInteraction,
                                            indication = LocalIndication.current,
                                            role = Role.Button,
                                            onClickLabel = "Sort library",
                                        ) {
                                            haptics.tick()
                                            sound.play(TriackSoundEffect.CLICK)
                                            sortMenuExpanded = true
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "Sort",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = when (uiState.selectedSort) {
                                            LibrarySortOption.RECENTLY_UPDATED -> "Recent"
                                            LibrarySortOption.PROGRESS_PERCENT -> "Progress"
                                            LibrarySortOption.TITLE_AZ -> "A–Z"
                                            LibrarySortOption.MY_RATING -> "Rating"
                                        },
                                        style = TriackTypography.NumericMeta,
                                        color = palette.textPrimary,
                                    )
                                }

                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                    containerColor = palette.elevated,
                                ) {
                                    LibrarySortOption.entries.forEach { option ->
                                        val isCurrent = uiState.selectedSort == option
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    style = TriackTypography.CardTitleCompact,
                                                    color = if (isCurrent) palette.accent else palette.textPrimary,
                                                )
                                            },
                                            trailingIcon = if (isCurrent) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.TAB_TICK)
                                                sortMenuExpanded = false
                                                onIntent(LibraryIntent.SelectSort(option))
                                            },
                                        )
                                    }
                                }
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
                                containerColor = palette.card,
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
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = "Load a sample shelf to preview progress logging and analytics, or add your own title.",
                                        style = TriackTypography.Body,
                                        color = palette.textSecondary,
                                    )

                                    val showcaseInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 50.dp)
                                            .triackPressScale(showcaseInteraction)
                                            .triackFocusRing(shape = TriackShapes.PillShape)
                                            .clip(TriackShapes.PillShape)
                                            .background(palette.activePillBg)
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
                                            color = palette.activePillContent,
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        val addCustomInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .triackPressScale(addCustomInteraction)
                                                .triackFocusRing(shape = TriackShapes.ControlShape)
                                                .clip(TriackShapes.ControlShape)
                                                .background(palette.elevated)
                                                .hairlineBorder(shape = TriackShapes.ControlShape, color = palette.border)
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
                                                color = palette.textPrimary,
                                            )
                                        }
                                        val searchInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .triackPressScale(searchInteraction)
                                                .triackFocusRing(shape = TriackShapes.ControlShape)
                                                .clip(TriackShapes.ControlShape)
                                                .background(palette.elevated)
                                                .hairlineBorder(shape = TriackShapes.ControlShape, color = palette.border)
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
                                                text = "Search Catalog",
                                                style = TriackTypography.ChipLabel,
                                                color = palette.textPrimary,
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
                                containerColor = palette.card,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "No matching entries in this view.",
                                        style = TriackTypography.Body,
                                        color = palette.textSecondary,
                                    )
                                    val resetInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .triackFocusRing(shape = TriackShapes.PillShape)
                                            .clip(TriackShapes.PillShape)
                                            .background(palette.elevated)
                                            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                                            .clickable(
                                                interactionSource = resetInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                            ) {
                                                haptics.tick()
                                                onIntent(LibraryIntent.FilterByType(null))
                                                onIntent(LibraryIntent.FilterByStatus(LibraryStatusFilter.ALL))
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "Reset Filters",
                                            style = TriackTypography.ChipLabel,
                                            color = palette.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (
                            uiState.upNextItems.isNotEmpty() &&
                            (uiState.selectedStatusFilter == LibraryStatusFilter.ALL ||
                                uiState.selectedStatusFilter == LibraryStatusFilter.ACTIVE) &&
                            uiState.selectedTypeFilter == null
                        ) {
                            item(key = "up_next_header", contentType = "section_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Continue",
                                        style = TriackTypography.SectionTitle,
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = formatTabularText("${uiState.upNextItems.size}"),
                                        style = TriackTypography.NumericMeta,
                                        color = palette.textTertiary,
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
                                                sound.play(TriackSoundEffect.CLICK)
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
                                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Collection",
                                    style = TriackTypography.SectionTitle,
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = formatTabularText(
                                        MediaNormalizer.formatUnitCount(uiState.filteredItems.size, "title", "titles"),
                                    ),
                                    style = TriackTypography.NumericMeta,
                                    color = palette.textTertiary,
                                )
                            }
                        }

                        when (uiState.layoutMode) {
                            LibraryLayoutMode.POSTER_GRID -> {
                                val rows = uiState.filteredItems.chunked(gridColumns)
                                items(
                                    items = rows,
                                    key = { chunk -> "grid_${gridColumns}_${chunk.joinToString("_") { it.media.id }}" },
                                    contentType = { "poster_grid_row" },
                                ) { rowBundles ->
                                    val rowIndex = rows.indexOf(rowBundles).coerceAtLeast(0)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        for (slot in 0 until gridColumns) {
                                            val bundle = rowBundles.getOrNull(slot)
                                            if (bundle != null) {
                                                EditorialRevealItem(
                                                    index = (rowIndex * gridColumns + slot).coerceAtMost(8),
                                                    key = uiState.layoutMode to uiState.selectedStatusFilter,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    LibraryGridPosterTile(
                                                        bundle = bundle,
                                                        sharedScope = if (reducedMotion) null else sharedScope,
                                                        animatedScope = if (reducedMotion) null else animatedScope,
                                                        onOpenDetail = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.CLICK)
                                                            onOpenMediaDetail(bundle.media.id)
                                                        },
                                                        onOpenQuickSheet = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.SHEET_OPEN)
                                                            onIntent(LibraryIntent.OpenQuickProgress(bundle))
                                                        },
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryLayoutMode.COMPACT_LIST -> {
                                item(key = "collection_compact_group", contentType = "collection_compact_list") {
                                    TonalPanel(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                        cornerRadius = shapes.cardCorner,
                                        containerColor = palette.card,
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            uiState.filteredItems.forEachIndexed { index, bundle ->
                                                EditorialRevealItem(
                                                    index = index.coerceAtMost(8),
                                                    key = uiState.layoutMode to uiState.selectedStatusFilter,
                                                ) {
                                                    LibraryCompactRow(
                                                        bundle = bundle,
                                                        sharedScope = if (reducedMotion) null else sharedScope,
                                                        animatedScope = if (reducedMotion) null else animatedScope,
                                                        onOpenDetail = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.CLICK)
                                                            onOpenMediaDetail(bundle.media.id)
                                                        },
                                                        onQuickNext = {
                                                            haptics.confirm()
                                                            sound.play(TriackSoundEffect.COMPLETE)
                                                            onIntent(LibraryIntent.QuickAdvanceNext(bundle))
                                                        },
                                                        onOpenQuickSheet = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.SHEET_OPEN)
                                                            onIntent(LibraryIntent.OpenQuickProgress(bundle))
                                                        },
                                                    )
                                                }
                                                if (index < uiState.filteredItems.lastIndex) {
                                                    TriackHairlineDivider(
                                                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryLayoutMode.DETAILED_LIST -> {
                                item(key = "collection_detailed_group", contentType = "collection_list") {
                                    TonalPanel(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                        cornerRadius = shapes.cardCorner,
                                        containerColor = palette.card,
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            uiState.filteredItems.forEachIndexed { index, bundle ->
                                                EditorialRevealItem(
                                                    index = index.coerceAtMost(8),
                                                    key = uiState.layoutMode to uiState.selectedStatusFilter,
                                                ) {
                                                    LibraryCollectionRow(
                                                        bundle = bundle,
                                                        sharedScope = if (reducedMotion) null else sharedScope,
                                                        animatedScope = if (reducedMotion) null else animatedScope,
                                                        onOpenDetail = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.CLICK)
                                                            onOpenMediaDetail(bundle.media.id)
                                                        },
                                                        onQuickNext = {
                                                            haptics.confirm()
                                                            sound.play(TriackSoundEffect.COMPLETE)
                                                            onIntent(LibraryIntent.QuickAdvanceNext(bundle))
                                                        },
                                                        onOpenQuickSheet = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.SHEET_OPEN)
                                                            onIntent(LibraryIntent.OpenQuickProgress(bundle))
                                                        },
                                                    )
                                                }
                                                if (index < uiState.filteredItems.lastIndex) {
                                                    TriackHairlineDivider(
                                                        modifier = Modifier.padding(start = 88.dp, end = 16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            uiState.quickProgressTarget?.let { target ->
                QuickLibraryProgressSheet(
                    bundle = target,
                    onDismiss = { onIntent(LibraryIntent.CloseQuickProgress) },
                    onApplyUnit = { unit ->
                        onIntent(
                            LibraryIntent.QuickJumpToUnit(
                                mediaId = target.media.id,
                                targetUnit = unit,
                                seasonNumber = target.status.currentSeason,
                            ),
                        )
                    },
                    onUpdateState = { state ->
                        onIntent(LibraryIntent.QuickUpdateState(target.media.id, state))
                    },
                    onToggleBookUnit = { unitMode ->
                        onIntent(LibraryIntent.QuickToggleBookUnit(target.media.id, unitMode))
                    },
                    onOpenFullDetail = {
                        onIntent(LibraryIntent.CloseQuickProgress)
                        onOpenMediaDetail(target.media.id)
                    },
                    onRemoveFromLibrary = {
                        onIntent(LibraryIntent.RemoveMediaFromLibrary(target.media.id))
                    },
                )
            }

            if (uiState.isCustomAddOpen) {
                CustomMediaAddSheet(
                    onDismiss = { onIntent(LibraryIntent.CloseCustomAdd) },
                    onCreate = { title, mediaType, totalUnits, runtime, genre, posterUrl ->
                        onIntent(
                            LibraryIntent.CreateCustomMedia(
                                title = title,
                                mediaType = mediaType,
                                totalUnits = totalUnits,
                                unitRuntimeMinutes = runtime,
                                genre = genre,
                                posterUrl = posterUrl,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun LayoutToggleControl(
    selectedMode: LibraryLayoutMode,
    onSelectMode: (LibraryLayoutMode) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val reducedMotion = LocalReducedMotion.current
    val options = listOf(
        Triple(LibraryLayoutMode.POSTER_GRID, Icons.Rounded.GridView, "Poster Grid"),
        Triple(LibraryLayoutMode.COMPACT_LIST, Icons.AutoMirrored.Rounded.FormatListBulleted, "Compact List"),
        Triple(LibraryLayoutMode.DETAILED_LIST, Icons.Rounded.ViewAgenda, "Detailed List"),
    )
    val selectedIndex = options.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)
    val slotSizeDp = 36.dp
    val spacingDp = 2.dp
    val indicatorOffset by animateDpAsState(
        targetValue = (slotSizeDp + spacingDp) * selectedIndex,
        animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
        label = "libraryLayoutPillOffset",
    )

    Box(
        modifier = Modifier
            .height(44.dp)
            .triackLiquidGlass(
                shape = TriackShapes.PillShape,
                variant = LiquidGlassVariant.ACTION_PILL,
                elevation = 2.dp,
            )
            .triackDirectionalKeys(
                onPrevious = {
                    val prev = options[(selectedIndex - 1 + options.size) % options.size].first
                    onSelectMode(prev)
                },
                onNext = {
                    val next = options[(selectedIndex + 1) % options.size].first
                    onSelectMode(next)
                },
            )
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .size(slotSizeDp)
                .clip(CircleShape)
                .background(palette.activePillBg),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingDp),
        ) {
            options.forEach { (mode, icon, label) ->
                val selected = selectedMode == mode
                val interaction = remember(mode) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(slotSizeDp)
                        .triackPressScale(interaction)
                        .clip(CircleShape)
                        .triackFocusRing(shape = CircleShape, ringColor = palette.accent)
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = label,
                        ) {
                            onSelectMode(mode)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) palette.activePillContent else palette.textTertiary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotlightPosterCard(
    bundle: MediaDetailBundle,
    onOpenDetail: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val shapes = TriackThemeTokens.shapes
    val interaction = remember { MutableInteractionSource() }
    val posterShape = shapes.posterShape
    Column(
        modifier = Modifier
            .width(126.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = posterShape)
            .clip(posterShape)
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
            progressColor = palette.accent,
            cornerRadius = shapes.posterCorner,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = bundle.media.title,
                style = TriackTypography.CardTitleCompact,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (bundle.media.mediaType == MediaType.MOVIE) {
                    MediaNormalizer.formatRuntime(bundle.media.unitRuntimeMinutes)
                        .ifEmpty { bundle.media.mediaType.displayName }
                } else {
                    "${bundle.activeUnitSingular} ${bundle.nextUnitNumber}"
                },
                style = TriackTypography.NumericMeta,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryGridPosterTile(
    bundle: MediaDetailBundle,
    sharedScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    onOpenDetail: () -> Unit,
    onOpenQuickSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val shapes = TriackThemeTokens.shapes
    val interaction = remember { MutableInteractionSource() }
    val posterShape = shapes.posterShape
    Column(
        modifier = modifier
            .triackPressScale(interaction)
            .triackFocusRing(shape = posterShape)
            .clip(posterShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EditorialPosterPlate(
            title = bundle.media.title,
            mediaType = bundle.media.mediaType,
            posterUrl = bundle.media.posterUrl,
            releaseYear = bundle.media.releaseYear,
            creatorOrStudio = bundle.media.creatorOrStudio,
            progressFraction = bundle.progressFraction,
            progressColor = palette.accent,
            cornerRadius = shapes.posterCorner,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .let { base ->
                    if (sharedScope != null && animatedScope != null) {
                        with(sharedScope) {
                            base.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "poster_${bundle.media.id}"),
                                animatedVisibilityScope = animatedScope,
                                boundsTransform = TriackMotion.PosterBoundsTransform,
                            )
                        }
                    } else {
                        base
                    }
                },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = bundle.media.title,
                    style = TriackTypography.CardTitleCompact,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = MediaNormalizer.formatProgressLine(bundle),
                    style = TriackTypography.NumericMeta,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val moreInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .triackFocusRing(shape = CircleShape)
                    .clip(CircleShape)
                    .background(palette.elevated)
                    .hairlineBorder(shape = CircleShape, color = palette.border)
                    .clickable(
                        interactionSource = moreInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Quick actions for ${bundle.media.title}",
                        onClick = onOpenQuickSheet,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Quick actions",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryCompactRow(
    bundle: MediaDetailBundle,
    sharedScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    onOpenDetail: () -> Unit,
    onQuickNext: () -> Unit,
    onOpenQuickSheet: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val rowInteraction = remember { MutableInteractionSource() }
    val isDone = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .triackFocusRing(shape = TriackShapes.CardShape)
            .clickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EditorialPosterPlate(
            title = bundle.media.title,
            mediaType = bundle.media.mediaType,
            posterUrl = bundle.media.posterUrl,
            releaseYear = bundle.media.releaseYear,
            creatorOrStudio = bundle.media.creatorOrStudio,
            cornerRadius = 6.dp,
            modifier = Modifier
                .width(38.dp)
                .aspectRatio(2f / 3f)
                .let { base ->
                    if (sharedScope != null && animatedScope != null) {
                        with(sharedScope) {
                            base.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "poster_${bundle.media.id}"),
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
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = bundle.media.title,
                style = TriackTypography.CardTitleCompact,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${bundle.media.mediaType.displayName} · ${MediaNormalizer.formatProgressLine(bundle)}",
                style = TriackTypography.NumericMeta,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val moreInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(36.dp)
                .triackFocusRing(shape = CircleShape)
                .clip(CircleShape)
                .clickable(
                    interactionSource = moreInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClickLabel = "Quick edit ${bundle.media.title}",
                    onClick = onOpenQuickSheet,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "Quick edit",
                tint = palette.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }

        if (!isDone) {
            val plusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 40.dp)
                    .triackPressScale(plusInteraction)
                    .triackFocusRing(shape = TriackShapes.PillShape)
                    .clip(TriackShapes.PillShape)
                    .background(palette.elevated)
                    .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                    .clickable(
                        interactionSource = plusInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Mark next ${bundle.activeUnitSingular} of ${bundle.media.title}",
                        onClick = onQuickNext,
                    )
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+1",
                    style = TriackTypography.ChipLabel,
                    color = palette.textPrimary,
                )
            }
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
    onOpenQuickSheet: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    val isDone = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .triackFocusRing(shape = TriackShapes.CardShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenDetail,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val posterModifier = Modifier
            .width(60.dp)
            .aspectRatio(2f / 3f)
            .let { base ->
                if (sharedScope != null && animatedScope != null) {
                    with(sharedScope) {
                        base.sharedElement(
                            sharedContentState = rememberSharedContentState(key = "poster_${bundle.media.id}"),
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
            cornerRadius = TriackShapes.PosterCorner,
            modifier = posterModifier,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = bundle.media.title,
                    style = TriackTypography.CardTitle,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (bundle.status.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "Pinned",
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Text(
                text = MediaNormalizer.formatLibrarySubtitle(bundle),
                style = TriackTypography.NumericMeta,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            LinearProgressIndicator(
                progress = { bundle.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = if (isDone) palette.success else palette.accent,
                trackColor = palette.elevated,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )

            Text(
                text = MediaNormalizer.formatProgressLine(bundle),
                style = TriackTypography.NumericMeta.tabular,
                color = if (isDone) palette.success else palette.textTertiary,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val moreInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .triackFocusRing(shape = CircleShape)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = moreInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Quick progress for ${bundle.media.title}",
                        onClick = onOpenQuickSheet,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Quick actions",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(19.dp),
                )
            }

            val nextInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                    .triackPressScale(nextInteraction, enabled = !isDone)
                    .triackFocusRing(shape = TriackShapes.PillShape, enabled = !isDone)
                    .clip(TriackShapes.PillShape)
                    .background(if (isDone) palette.elevated else palette.activePillBg)
                    .clickable(
                        interactionSource = nextInteraction,
                        indication = LocalIndication.current,
                        enabled = !isDone,
                        role = Role.Button,
                        onClickLabel = if (isDone) "Completed" else "Mark next ${bundle.activeUnitSingular}",
                        onClick = onQuickNext,
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isDone) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Completed",
                        tint = palette.success,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(
                        text = "+1",
                        style = TriackTypography.ChipLabel,
                        color = palette.activePillContent,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun QuickLibraryProgressSheet(
    bundle: MediaDetailBundle,
    onDismiss: () -> Unit,
    onApplyUnit: (Int) -> Unit,
    onUpdateState: (TrackingState) -> Unit,
    onToggleBookUnit: (BookTrackingUnit) -> Unit,
    onOpenFullDetail: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxUnit = bundle.effectiveTotalUnits ?: maxOf(bundle.status.currentUnit + 50, 999)
    var draftUnit by rememberSaveable(bundle.media.id, bundle.status.currentUnit, bundle.status.bookUnitMode) {
        mutableIntStateOf(bundle.status.currentUnit)
    }
    var directInput by rememberSaveable(bundle.media.id, bundle.status.currentUnit, bundle.status.bookUnitMode) {
        mutableStateOf(bundle.status.currentUnit.toString())
    }
    var confirmRemoveOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.elevated,
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) snap() else TriackMotion.sheetMorphSpring(),
                )
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bundle.media.title,
                    style = TriackTypography.SectionTitle,
                    color = palette.textPrimary,
                )
                Text(
                    text = MediaNormalizer.formatLibrarySubtitle(bundle),
                    style = TriackTypography.NumericMeta,
                    color = palette.textSecondary,
                )
            }

            if (bundle.media.mediaType == MediaType.BOOK) {
                SlidingSegmentedPillBar(
                    labels = BookTrackingUnit.entries.map { "Track by ${it.plural}" },
                    selectedIndex = bundle.status.bookUnitMode.ordinal,
                    onSelectIndex = { idx ->
                        val chosen = BookTrackingUnit.entries[idx]
                        if (chosen != bundle.status.bookUnitMode) {
                            haptics.tick()
                            onToggleBookUnit(chosen)
                        }
                    },
                )
            }

            // Stepper + direct input
            TonalPanel(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = TriackShapes.HeroCorner,
                containerColor = palette.card,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val minusInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(minusInteraction)
                                .triackFocusRing(shape = CircleShape)
                                .clip(CircleShape)
                                .background(palette.elevated)
                                .hairlineBorder(shape = CircleShape, color = palette.border)
                                .clickable(
                                    interactionSource = minusInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Decrease ${bundle.activeUnitSingular}",
                                ) {
                                    if (draftUnit > 0) {
                                        haptics.tick()
                                        draftUnit -= 1
                                        directInput = draftUnit.toString()
                                    } else {
                                        haptics.reject()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = palette.textPrimary)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            RollingNumberText(
                                value = draftUnit,
                                style = TriackTypography.BentoMetricMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = bundle.effectiveTotalUnits?.let { "of $it ${bundle.activeUnitPlural.lowercase()}" }
                                    ?: bundle.activeUnitPlural.lowercase(),
                                style = TriackTypography.NumericMeta,
                                color = palette.textSecondary,
                            )
                        }

                        val plusInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(plusInteraction)
                                .triackFocusRing(shape = CircleShape)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .clickable(
                                    interactionSource = plusInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Increase ${bundle.activeUnitSingular}",
                                ) {
                                    if (draftUnit < maxUnit) {
                                        haptics.tick()
                                        draftUnit += 1
                                        directInput = draftUnit.toString()
                                    } else {
                                        haptics.reject()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = palette.onAccent)
                        }
                    }

                    Slider(
                        value = draftUnit.toFloat().coerceIn(0f, maxUnit.toFloat()),
                        onValueChange = { raw ->
                            val rounded = raw.roundToInt().coerceIn(0, maxUnit)
                            if (rounded != draftUnit) {
                                haptics.tick()
                                draftUnit = rounded
                                directInput = rounded.toString()
                            }
                        },
                        valueRange = 0f..maxUnit.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.textPrimary,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.elevated,
                        ),
                    )

                    OutlinedTextField(
                        value = directInput,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit)
                            directInput = digits
                            digits.toIntOrNull()?.let { typed ->
                                draftUnit = typed.coerceIn(0, maxUnit)
                            }
                        },
                        label = { Text("Jump to ${bundle.activeUnitSingular}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.textPrimary,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.textPrimary,
                            unfocusedLabelColor = palette.textSecondary,
                            cursorColor = palette.accent,
                        ),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackingState.entries.forEach { stateOption ->
                    val selected = bundle.status.state == stateOption
                    LibraryCompactFilterChip(
                        label = stateOption.displayName,
                        selected = selected,
                        onClick = {
                            haptics.tick()
                            onUpdateState(stateOption)
                        },
                    )
                }
            }

            val saveInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .triackPressScale(saveInteraction)
                    .triackFocusRing(shape = TriackShapes.PillShape)
                    .clip(TriackShapes.PillShape)
                    .background(palette.activePillBg)
                    .clickable(
                        interactionSource = saveInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                    ) {
                        haptics.confirm()
                        onApplyUnit(draftUnit)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Save ${bundle.activeUnitSingular} $draftUnit",
                    style = TriackTypography.ButtonLabel,
                    color = palette.activePillContent,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val detailInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 46.dp)
                        .triackFocusRing(shape = TriackShapes.ControlShape)
                        .clip(TriackShapes.ControlShape)
                        .background(palette.card)
                        .hairlineBorder(shape = TriackShapes.ControlShape, color = palette.border)
                        .clickable(
                            interactionSource = detailInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onOpenFullDetail,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Open Full Page",
                        style = TriackTypography.ChipLabel,
                        color = palette.textPrimary,
                    )
                }

                val removeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 46.dp)
                        .triackFocusRing(shape = TriackShapes.ControlShape)
                        .clip(TriackShapes.ControlShape)
                        .background(palette.destructive.copy(alpha = 0.14f))
                        .hairlineBorder(
                            shape = TriackShapes.ControlShape,
                            color = palette.destructive.copy(alpha = 0.45f),
                        )
                        .clickable(
                            interactionSource = removeInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = "Remove from Library",
                        ) {
                            haptics.reject()
                            confirmRemoveOpen = true
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from Library",
                        tint = palette.destructive,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (confirmRemoveOpen) {
        AlertDialog(
            onDismissRequest = { confirmRemoveOpen = false },
            containerColor = palette.elevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Remove ${bundle.media.title}?", style = TriackTypography.SectionTitle) },
            text = {
                Text(
                    "Removes this entry and its local watch or reading log from your Library. You can undo right after.",
                    style = TriackTypography.Body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoveOpen = false
                        onRemoveFromLibrary()
                    },
                ) {
                    Text("Remove", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveOpen = false }) {
                    Text("Cancel", color = palette.textPrimary)
                }
            },
        )
    }
}

@Composable
private fun LibraryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val shape = TriackShapes.PillShape
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = shape)
            .clip(shape)
            .background(if (selected) palette.activePillBg else palette.card)
            .let { mod ->
                if (selected) mod else mod.hairlineBorder(shape = shape, color = palette.border)
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TriackTypography.ChipLabel,
            color = if (selected) palette.activePillContent else palette.textSecondary,
        )
    }
}

@Composable
private fun LibraryCompactFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val shape = TriackShapes.PillShape
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = shape)
            .clip(shape)
            .background(if (selected) palette.activePillBg else palette.card)
            .let { mod ->
                if (selected) mod else mod.hairlineBorder(shape = shape, color = palette.border)
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TriackTypography.NumericMeta,
            color = if (selected) palette.activePillContent else palette.textSecondary,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CustomMediaAddSheet(
    onDismiss: () -> Unit,
    onCreate: (title: String, mediaType: MediaType, totalUnits: Int?, runtime: Int, genre: String, posterUrl: String?) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(MediaType.TV) }
    var totalUnitsRaw by rememberSaveable { mutableStateOf("12") }
    var runtimeRaw by rememberSaveable { mutableStateOf("24") }
    var genreRaw by rememberSaveable { mutableStateOf("Drama") }
    var posterUrlRaw by rememberSaveable { mutableStateOf("") }
    val canSubmit = title.isNotBlank()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.textPrimary,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.textPrimary,
        unfocusedLabelColor = palette.textSecondary,
        cursorColor = palette.accent,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.elevated,
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) snap() else TriackMotion.sheetMorphSpring(),
                )
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Add Custom Title",
                style = TriackTypography.SectionTitle,
                color = palette.textPrimary,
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
                        label = mediaTypeFilterLabel(type),
                        selected = selectedType == type,
                        onClick = {
                            haptics.tick()
                            selectedType = type
                            if (type == MediaType.BOOK && totalUnitsRaw == "12") {
                                totalUnitsRaw = "320"
                                runtimeRaw = "2"
                            }
                        },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = totalUnitsRaw,
                    onValueChange = { totalUnitsRaw = it.filter(Char::isDigit) },
                    label = {
                        Text(
                            if (selectedType == MediaType.BOOK) "Total Pages"
                            else "Total ${selectedType.unitPlural}",
                        )
                    },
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

            OutlinedTextField(
                value = posterUrlRaw,
                onValueChange = { posterUrlRaw = it },
                label = { Text("Cover Image URL (Optional)") },
                placeholder = { Text("https://...") },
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
                    .triackFocusRing(shape = TriackShapes.PillShape, enabled = canSubmit)
                    .clip(TriackShapes.PillShape)
                    .background(if (canSubmit) palette.activePillBg else palette.card)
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
                            posterUrlRaw.trim().takeIf { it.isNotEmpty() },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Add & Open Tracker",
                    style = TriackTypography.ButtonLabel,
                    color = if (canSubmit) palette.activePillContent else palette.textTertiary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun mediaTypeFilterLabel(type: MediaType): String =
    when (type) {
        MediaType.MOVIE -> "Movies"
        MediaType.TV -> "TV"
        MediaType.ANIME -> "Anime"
        MediaType.MANGA -> "Manga"
        MediaType.MANHWA -> "Manhwa"
        MediaType.DONGHUA -> "Donghua"
        MediaType.COMIC -> "Comics"
        MediaType.BOOK -> "Books"
        MediaType.OTHER -> "Other"
    }
