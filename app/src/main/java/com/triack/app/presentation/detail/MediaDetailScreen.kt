package com.triack.app.presentation.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.triack.app.core.designsystem.components.AmbientPosterGlow
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.PosterPaletteExtractor
import com.triack.app.core.designsystem.components.RollingNumberText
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
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.TrackingState
import com.triack.app.presentation.detail.components.PrecisionStepperSheet
import com.triack.app.presentation.detail.components.SwipeToMarkPill
import com.triack.app.presentation.detail.components.adaptiveMediaTrackerSection
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun MediaDetailRoute(
    onNavigateBack: () -> Unit,
    viewModel: MediaDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalTriackHaptics.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MediaDetailEffect.ShowUndoSnackbar -> {
                    val result = snackbarHostState.showSnackbar(
                        message = effect.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.tick()
                        viewModel.onIntent(MediaDetailIntent.UndoLastAction)
                    }
                }
                is MediaDetailEffect.TriggerCompletionHaptic -> {
                    haptics.confirm()
                }
                is MediaDetailEffect.ShowError -> {
                    haptics.reject()
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    MediaDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onIntent = viewModel::onIntent,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    uiState: MediaDetailUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onIntent: (MediaDetailIntent) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val reducedMotion = LocalReducedMotion.current

    Scaffold(
        containerColor = TriackColors.VoidCanvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .clip(TriackShapes.ControlShape)
                        .background(TriackColors.InteractiveCard)
                        .hairlineBorder(shape = TriackShapes.ControlShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = data.visuals.message,
                        style = TriackTypography.CardTitleCompact,
                        color = TriackColors.ObsidianPearl,
                        modifier = Modifier.weight(1f),
                    )
                    data.visuals.actionLabel?.let { label ->
                        Spacer(modifier = Modifier.width(12.dp))
                        val undoInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
                                color = TriackColors.ChampagneAmber,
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
                .background(TriackColors.VoidCanvas),
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(240.dp))
                        ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(92.dp))
                        ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(160.dp))
                    }
                }

                uiState.isMissing || uiState.bundle == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("Title unavailable", style = TriackTypography.SectionTitle)
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(TriackShapes.PillShape)
                                    .background(TriackColors.ActionIvory)
                                    .clickable(role = Role.Button, onClick = onNavigateBack)
                                    .padding(horizontal = 22.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Back to Library",
                                    style = TriackTypography.ButtonLabel,
                                    color = TriackColors.VoidCanvas,
                                )
                            }
                        }
                    }
                }

                else -> {
                    val bundle = uiState.bundle
                    val media = bundle.media
                    val hasArtwork = !media.backdropUrl.isNullOrBlank() || !media.posterUrl.isNullOrBlank()
                    val accent = if (hasArtwork) {
                        uiState.ambientPalette.dominant
                    } else {
                        TriackColors.ChampagneAmber
                    }

                    val heroBackdropModel = media.backdropUrl ?: media.posterUrl
                    var synopsisExpanded by rememberSaveable(media.id) { mutableStateOf(false) }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 110.dp),
                    ) {
                        item(key = "hero_stage", contentType = "hero_stage") {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Edge-to-edge cinema backdrop stage behind status bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(290.dp)
                                        .let { mod ->
                                            if (reducedMotion) {
                                                mod
                                            } else {
                                                mod.graphicsLayer {
                                                    val offset = if (listState.firstVisibleItemIndex == 0) {
                                                        listState.firstVisibleItemScrollOffset.toFloat()
                                                    } else {
                                                        300f
                                                    }
                                                    translationY = -(offset * 0.20f)
                                                    alpha = (1f - (offset / 520f)).coerceIn(0f, 1f)
                                                }
                                            }
                                        },
                                ) {
                                    if (!heroBackdropModel.isNullOrBlank()) {
                                        val isBanner = !media.backdropUrl.isNullOrBlank()
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(heroBackdropModel)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .let { m -> if (isBanner) m else m.blur(18.dp) },
                                        )
                                        AmbientPosterGlow(
                                            palette = uiState.ambientPalette,
                                            modifier = Modifier.fillMaxSize(),
                                            intensity = 0.24f,
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            TriackColors.ElevatedSurface,
                                                            TriackColors.VoidCanvas,
                                                        ),
                                                    ),
                                                ),
                                        )
                                    }

                                    // Multi-stop vertical dark fade cleanly dissolving backdrop into canvas
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to TriackColors.VoidCanvas.copy(alpha = 0.36f),
                                                    0.55f to TriackColors.VoidCanvas.copy(alpha = 0.72f),
                                                    1f to TriackColors.VoidCanvas,
                                                ),
                                            ),
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(WindowInsets.statusBars)
                                        .padding(top = 66.dp, start = 20.dp, end = 20.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    val posterModifier = Modifier
                                        .width(114.dp)
                                        .aspectRatio(2f / 3f)
                                        .let { base ->
                                            if (!reducedMotion && sharedScope != null && animatedScope != null) {
                                                with(sharedScope) {
                                                    base.sharedElement(
                                                        sharedContentState = rememberSharedContentState(
                                                            key = "poster_${media.id}",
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
                                        title = media.title,
                                        mediaType = media.mediaType,
                                        posterUrl = media.posterUrl,
                                        releaseYear = media.releaseYear,
                                        creatorOrStudio = media.creatorOrStudio,
                                        cornerRadius = 10.dp,
                                        allowPaletteBitmapRead = true,
                                        onBitmapReady = { bitmap ->
                                            val key = media.posterUrl ?: return@EditorialPosterPlate
                                            scope.launch {
                                                val extracted = PosterPaletteExtractor.extract(
                                                    cacheKey = key,
                                                    sourceBitmap = bitmap,
                                                )
                                                onIntent(MediaDetailIntent.PaletteExtracted(extracted))
                                            }
                                        },
                                        modifier = posterModifier,
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = media.title,
                                            style = TriackTypography.DisplayTitle,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        val metaLine = listOfNotNull(
                                            media.releaseYear?.toString(),
                                            media.mediaType.displayName,
                                            media.creatorOrStudio,
                                        ).joinToString(" · ")
                                        if (metaLine.isNotBlank()) {
                                            Text(
                                                text = metaLine,
                                                style = TriackTypography.NumericMeta,
                                                color = TriackColors.MutedTitanium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(top = 2.dp),
                                        ) {
                                            val ratingValue = bundle.status.userRating?.toDouble() ?: media.averageRating
                                            if (ratingValue != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Star,
                                                        contentDescription = null,
                                                        tint = TriackColors.ChampagneAmber,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = com.triack.app.core.designsystem.theme.formatTabularText(
                                                            String.format(Locale.US, "%.1f", ratingValue),
                                                        ),
                                                        style = TriackTypography.NumericMeta.tabular,
                                                        color = TriackColors.ObsidianPearl,
                                                    )
                                                }
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .clip(TriackShapes.ChipShape)
                                                    .background(TriackColors.InteractiveCard)
                                                    .hairlineBorder(shape = TriackShapes.ChipShape)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = bundle.status.state.displayName,
                                                    style = TriackTypography.NumericMeta,
                                                    color = if (bundle.status.state == TrackingState.COMPLETED) {
                                                        TriackColors.JadeMint
                                                    } else {
                                                        TriackColors.ObsidianPearl
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "progress_telemetry_card", contentType = "progress_telemetry") {
                            TonalPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                cornerRadius = TriackShapes.HeroCorner,
                                containerColor = TriackColors.ElevatedSurface,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            RollingNumberText(
                                                value = bundle.status.currentUnit,
                                                style = TriackTypography.BentoMetricMedium,
                                                color = TriackColors.ObsidianPearl,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = bundle.effectiveTotalUnits?.let {
                                                    val unitWord = if (it == 1) bundle.activeUnitSingular else bundle.activeUnitPlural
                                                    "of $it ${unitWord.lowercase()}"
                                                } ?: bundle.activeUnitPlural.lowercase(),
                                                style = TriackTypography.NumericMeta,
                                                modifier = Modifier.padding(bottom = 4.dp),
                                            )
                                        }
                                        Text(
                                            text = "${(bundle.progressFraction * 100f).toInt()}%",
                                            style = TriackTypography.NumericMeta.tabular,
                                            color = TriackColors.ChampagneAmber,
                                        )
                                    }

                                    LinearProgressIndicator(
                                        progress = { bundle.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = TriackColors.ChampagneAmber,
                                        trackColor = TriackColors.RaisedControl,
                                        strokeCap = StrokeCap.Round,
                                        gapSize = 0.dp,
                                        drawStopIndicator = {},
                                    )

                                    SwipeToMarkPill(
                                        nextUnitLabel = "${bundle.activeUnitSingular} ${bundle.nextUnitNumber}",
                                        accentColor = TriackColors.ChampagneAmber,
                                        isCompleted = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit,
                                        onSwipeConfirmed = { onIntent(MediaDetailIntent.SwipeMarkNext) },
                                        onOpenPrecisionStepper = { onIntent(MediaDetailIntent.OpenPrecisionStepper) },
                                        onRewatch = { onIntent(MediaDetailIntent.StartRewatch) },
                                    )
                                }
                            }
                        }

                        if (media.synopsis.isNotBlank() || media.genres.isNotEmpty()) {
                            item(key = "synopsis_and_genres", contentType = "synopsis") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (media.synopsis.isNotBlank()) {
                                        val isTruncatable = media.synopsis.length > 180
                                        Column(
                                            modifier = Modifier.let {
                                                if (reducedMotion) it else it.animateContentSize(TriackMotion.smoothSettleSpring())
                                            },
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = media.synopsis,
                                                style = TriackTypography.Body,
                                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (isTruncatable) {
                                                val expandInteraction = remember { MutableInteractionSource() }
                                                Text(
                                                    text = if (synopsisExpanded) "Show less" else "Read more",
                                                    style = TriackTypography.NumericMeta,
                                                    color = TriackColors.ObsidianPearl,
                                                    modifier = Modifier
                                                        .clip(TriackShapes.ChipShape)
                                                        .clickable(
                                                            interactionSource = expandInteraction,
                                                            indication = LocalIndication.current,
                                                            role = Role.Button,
                                                        ) {
                                                            haptics.tick()
                                                            synopsisExpanded = !synopsisExpanded
                                                        }
                                                        .padding(vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (media.genres.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            media.genres.forEach { genre ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(TriackShapes.ChipShape)
                                                        .background(TriackColors.ElevatedSurface)
                                                        .hairlineBorder(shape = TriackShapes.ChipShape)
                                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                                ) {
                                                    Text(
                                                        text = genre,
                                                        style = TriackTypography.NumericMeta,
                                                        color = TriackColors.MutedTitanium,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        adaptiveMediaTrackerSection(
                            bundle = bundle,
                            seasons = uiState.seasons,
                            loggedUnitsSet = uiState.loggedUnitsSet,
                            chapterAnchorUnit = uiState.chapterAnchorUnit,
                            accentColor = accent,
                            haptics = haptics,
                            onToggleSeason = { season ->
                                onIntent(MediaDetailIntent.ToggleSeasonAccordion(season))
                            },
                            onMarkEpisode = { unit, season ->
                                onIntent(MediaDetailIntent.MarkSingleEpisode(unit, season))
                            },
                            onSelectChapterCell = { chapter ->
                                onIntent(MediaDetailIntent.SelectChapterCell(chapter))
                            },
                            onClearAnchor = {
                                onIntent(MediaDetailIntent.ClearChapterAnchor)
                            },
                            reducedMotion = reducedMotion,
                        )
                    }

                    // Minimalist translucent circular navigation overlay controls over hero stage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val backInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(backInteraction)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = backInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = "Back",
                                ) {
                                    haptics.tick()
                                    onNavigateBack()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(TriackColors.FloatingPillBackdrop)
                                    .hairlineBorder(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TriackColors.ObsidianPearl,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        val pinInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .triackPressScale(pinInteraction)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = pinInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClickLabel = if (bundle.status.isPinned) "Unpin title" else "Pin to Up Next",
                                ) {
                                    haptics.tick()
                                    onIntent(MediaDetailIntent.TogglePin)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(TriackColors.FloatingPillBackdrop)
                                    .hairlineBorder(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (bundle.status.isPinned) {
                                        Icons.Rounded.Bookmark
                                    } else {
                                        Icons.Rounded.BookmarkBorder
                                    },
                                    contentDescription = "Pin to top",
                                    tint = if (bundle.status.isPinned) {
                                        TriackColors.ChampagneAmber
                                    } else {
                                        TriackColors.ObsidianPearl
                                    },
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    if (uiState.isStepperSheetOpen) {
                        PrecisionStepperSheet(
                            bundle = bundle,
                            accentColor = accent,
                            onDismiss = { onIntent(MediaDetailIntent.ClosePrecisionStepper) },
                            onApplyProgress = { target, season ->
                                onIntent(MediaDetailIntent.JumpToUnit(target, season))
                            },
                            onSelectState = { state ->
                                onIntent(MediaDetailIntent.UpdateState(state))
                            },
                            onUpdateRating = { rating ->
                                onIntent(MediaDetailIntent.UpdateRating(rating))
                            },
                        )
                    }
                }
            }
        }
    }
}
