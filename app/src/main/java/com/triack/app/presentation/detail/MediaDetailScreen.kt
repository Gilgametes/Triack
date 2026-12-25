package com.triack.app.presentation.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.components.AmbientPosterGlow
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.FrostedGlassCard
import com.triack.app.core.designsystem.components.LiquidGlassVariant
import com.triack.app.core.designsystem.components.PosterPaletteExtractor
import com.triack.app.core.designsystem.components.RollingNumberText
import com.triack.app.core.designsystem.components.ShimmerSkeletonCard
import com.triack.app.core.designsystem.components.SlidingSegmentedPillBar
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.components.triackLiquidGlass
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHazeState
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.BookTrackingUnit
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.model.MediaType
import com.triack.app.domain.model.TrackingState
import com.triack.app.presentation.detail.components.PrecisionStepperSheet
import com.triack.app.presentation.detail.components.SwipeToMarkPill
import com.triack.app.presentation.detail.components.adaptiveMediaTrackerSection
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun MediaDetailRoute(
    onNavigateBack: () -> Unit,
    viewModel: MediaDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current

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
                        sound.play(TriackSoundEffect.CLICK)
                        viewModel.onIntent(MediaDetailIntent.UndoLastAction)
                    }
                }

                is MediaDetailEffect.ShowRemovedUndoSnackbar -> {
                    sound.play(TriackSoundEffect.REJECT)
                    val result = snackbarHostState.showSnackbar(
                        message = "Removed ${effect.title}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.confirm()
                        sound.play(TriackSoundEffect.COMPLETE)
                        viewModel.onIntent(MediaDetailIntent.UndoRemoveFromLibrary)
                    }
                }

                is MediaDetailEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(effect.message)
                }

                is MediaDetailEffect.TriggerCompletionHaptic -> {
                    haptics.confirm()
                    sound.play(TriackSoundEffect.COMPLETE)
                }

                is MediaDetailEffect.ShowError -> {
                    haptics.reject()
                    sound.play(TriackSoundEffect.REJECT)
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailScreen(
    uiState: MediaDetailUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onIntent: (MediaDetailIntent) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val themePalette = TriackThemeTokens.palette
    val themeShapes = TriackThemeTokens.shapes
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    val reducedMotion = LocalReducedMotion.current
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val dismissThresholdPx = with(density) { 112.dp.toPx() }
    val dismissDragY = remember { Animatable(0f) }
    var dismissTriggered by remember { mutableStateOf(false) }

    val dismissNestedScroll = remember(dismissThresholdPx, reducedMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (reducedMotion || dismissTriggered) return Offset.Zero
                if (dismissDragY.value > 0f && available.y < 0f) {
                    val nextY = (dismissDragY.value + available.y).coerceAtLeast(0f)
                    val deltaY = nextY - dismissDragY.value
                    scope.launch { dismissDragY.snapTo(nextY) }
                    return Offset(0f, deltaY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (reducedMotion || dismissTriggered) return Offset.Zero
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (atTop && source == NestedScrollSource.UserInput && available.y > 0f) {
                    val nextY = (dismissDragY.value + available.y * 0.62f)
                        .coerceIn(0f, dismissThresholdPx * 2.2f)
                    scope.launch { dismissDragY.snapTo(nextY) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (reducedMotion || dismissTriggered || dismissDragY.value <= 0f) return Velocity.Zero
                val shouldDismiss = dismissDragY.value >= dismissThresholdPx ||
                    (dismissDragY.value > 40f && available.y > 900f)
                if (shouldDismiss) {
                    dismissTriggered = true
                    haptics.tick()
                    onNavigateBack()
                    return available
                } else {
                    dismissDragY.animateTo(0f, TriackMotion.smoothSettleSpring())
                    return Velocity.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!reducedMotion && !dismissTriggered && dismissDragY.value > 0f) {
                    dismissDragY.animateTo(0f, TriackMotion.smoothSettleSpring())
                }
                return Velocity.Zero
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFF0A0A0C),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .triackLiquidGlass(
                            shape = themeShapes.cardShape,
                            variant = LiquidGlassVariant.CHROME_CAPSULE,
                            accentTint = Color(0xD814141A),
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = data.visuals.message,
                        style = TriackTypography.CardTitleCompact,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    data.visuals.actionLabel?.let { label ->
                        Spacer(modifier = Modifier.width(12.dp))
                        val undoInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                                .triackPressScale(undoInteraction)
                                .triackFocusRing(shape = TriackShapes.ChipShape)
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
                                color = themePalette.accent,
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
                .background(Color(0xFF0A0A0C))
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape) {
                        haptics.tick()
                        sound.play(TriackSoundEffect.CLICK)
                        onNavigateBack()
                        true
                    } else {
                        false
                    }
                },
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

                uiState.pendingDeleteSnapshot != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        FrostedGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = themeShapes.heroCorner,
                            containerColor = Color(0xCC16161C),
                            borderColor = Color.White.copy(alpha = 0.14f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    text = "${uiState.pendingDeleteSnapshot.media.title} removed",
                                    style = TriackTypography.SectionTitle,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Removed from your local Library. Restore anytime before leaving this page.",
                                    style = TriackTypography.Body,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(TriackShapes.PillShape)
                                            .background(themePalette.accent)
                                            .clickable(role = Role.Button) {
                                                haptics.confirm()
                                                sound.play(TriackSoundEffect.COMPLETE)
                                                onIntent(MediaDetailIntent.UndoRemoveFromLibrary)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Restore Title",
                                            style = TriackTypography.ButtonLabel,
                                            color = themePalette.onAccent,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(TriackShapes.PillShape)
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .hairlineBorder(
                                                shape = TriackShapes.PillShape,
                                                color = Color.White.copy(alpha = 0.16f),
                                            )
                                            .clickable(role = Role.Button, onClick = onNavigateBack),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Done",
                                            style = TriackTypography.ButtonLabel,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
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
                            Text("Title unavailable", style = TriackTypography.SectionTitle, color = Color.White)
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(TriackShapes.PillShape)
                                    .background(Color.White)
                                    .clickable(role = Role.Button, onClick = onNavigateBack)
                                    .padding(horizontal = 22.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Back to Library",
                                    style = TriackTypography.ButtonLabel,
                                    color = Color(0xFF0A0A0A),
                                )
                            }
                        }
                    }
                }

                else -> {
                    val bundle = uiState.bundle
                    val media = bundle.media
                    val hasArtwork = !media.backdropUrl.isNullOrBlank() || !media.posterUrl.isNullOrBlank()
                    val accent = if (hasArtwork && uiState.ambientPalette.dominant != TriackColors.ChampagneAmber) {
                        uiState.ambientPalette.dominant
                    } else {
                        themePalette.accent
                    }
                    val atmosphereModel = media.posterUrl ?: media.backdropUrl
                    val showPinnedHeader by remember {
                        derivedStateOf {
                            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 300
                        }
                    }
                    val pinnedHeaderAlpha by animateFloatAsState(
                        targetValue = if (showPinnedHeader) 1f else 0f,
                        animationSpec = if (reducedMotion) snap() else TriackMotion.smoothSettleSpring(),
                        label = "detailPinnedHeaderAlpha",
                    )
                    val detailHazeState = rememberHazeState()

                    CompositionLocalProvider(LocalTriackHazeState provides detailHazeState) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(dismissNestedScroll)
                                .graphicsLayer {
                                    if (!reducedMotion && dismissDragY.value > 0f) {
                                        translationY = dismissDragY.value
                                        val dragFraction = (dismissDragY.value / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
                                        val s = 1f - (dragFraction * 0.05f)
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                                .clip(
                                    RoundedCornerShape(
                                        if (reducedMotion || dismissDragY.value <= 0.5f) {
                                            0.dp
                                        } else {
                                            ((dismissDragY.value / dismissThresholdPx) * 28f).coerceIn(0f, 28f).dp
                                        },
                                    ),
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0A0A0C))
                                    .hazeSource(state = detailHazeState),
                            ) {
                                // Full-screen blurred cover atmosphere ONLY on Title Detail
                                if (!atmosphereModel.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(atmosphereModel)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .blur(44.dp),
                                    )
                                }
                                AmbientPosterGlow(
                                    palette = uiState.ambientPalette,
                                    modifier = Modifier.fillMaxSize(),
                                    intensity = 0.28f,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color(0xB30A0A0E),
                                                0.45f to Color(0xCC0A0A0E),
                                                1f to Color(0xEB07070A),
                                            ),
                                        ),
                                )

                                val heroBackdropModel = media.backdropUrl ?: media.posterUrl
                                var synopsisExpanded by rememberSaveable(media.id) { mutableStateOf(false) }

                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 110.dp),
                                ) {
                            item(key = "hero_stage", contentType = "hero_stage") {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(310.dp)
                                            .let { mod ->
                                                if (reducedMotion) {
                                                    mod
                                                } else {
                                                    mod.graphicsLayer {
                                                        val offset = if (listState.firstVisibleItemIndex == 0) {
                                                            listState.firstVisibleItemScrollOffset.toFloat()
                                                        } else {
                                                            340f
                                                        }
                                                        translationY = -(offset * 0.20f)
                                                        alpha = (1f - (offset / 560f)).coerceIn(0f, 1f)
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
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        0f to Color.Black.copy(alpha = 0.28f),
                                                        0.58f to Color.Black.copy(alpha = 0.68f),
                                                        1f to Color.Transparent,
                                                    ),
                                                ),
                                        )
                                    }

                                    // Must 1182104007 centered editorial hero stage
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.statusBars)
                                            .padding(top = 12.dp, start = 20.dp, end = 20.dp, bottom = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(36.dp)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.26f)),
                                        )

                                        Spacer(modifier = Modifier.height(22.dp))

                                        val posterModifier = Modifier
                                            .width(146.dp)
                                            .aspectRatio(2f / 3f)
                                            .let { mod ->
                                                if (reducedMotion) {
                                                    mod
                                                } else {
                                                    mod.graphicsLayer {
                                                        val scrollOffset = if (listState.firstVisibleItemIndex == 0) {
                                                            listState.firstVisibleItemScrollOffset.toFloat()
                                                        } else {
                                                            420f
                                                        }
                                                        val collapse = (scrollOffset / 420f).coerceIn(0f, 1f)
                                                        val scale = 1f - collapse * 0.08f
                                                        scaleX = scale
                                                        scaleY = scale
                                                        translationY = -(collapse * 10f)
                                                    }
                                                }
                                            }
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
                                            cornerRadius = 16.dp,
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

                                        Text(
                                            text = media.title,
                                            style = TriackTypography.DisplayTitle,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        val metaLine = listOfNotNull(
                                            media.releaseYear?.toString(),
                                            media.mediaType.displayName,
                                            MediaNormalizer.sanitizeCreator(media.creatorOrStudio),
                                        ).joinToString(" · ")
                                        if (metaLine.isNotBlank()) {
                                            Text(
                                                text = metaLine,
                                                style = TriackTypography.NumericMeta,
                                                color = Color.White.copy(alpha = 0.76f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        val ratingValue = bundle.status.userRating?.toDouble() ?: media.averageRating
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (ratingValue != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(TriackShapes.PillShape)
                                                        .background(Color.White.copy(alpha = 0.10f))
                                                        .hairlineBorder(
                                                            shape = TriackShapes.PillShape,
                                                            color = Color.White.copy(alpha = 0.14f),
                                                        )
                                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Star,
                                                        contentDescription = null,
                                                        tint = TriackColors.SignatureVolt,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = formatTabularText(
                                                            String.format(Locale.US, "%.1f", ratingValue),
                                                        ),
                                                        style = TriackTypography.NumericMeta.tabular,
                                                        color = Color.White,
                                                    )
                                                }
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .clip(TriackShapes.PillShape)
                                                    .background(Color.White.copy(alpha = 0.10f))
                                                    .hairlineBorder(
                                                        shape = TriackShapes.PillShape,
                                                        color = Color.White.copy(alpha = 0.14f),
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text(
                                                    text = bundle.status.state.displayName,
                                                    style = TriackTypography.NumericMeta,
                                                    color = if (bundle.status.state == TrackingState.COMPLETED) {
                                                        TriackColors.SignatureVolt
                                                    } else {
                                                        Color.White
                                                    },
                                                )
                                            }
                                        }

                                         // Must twin split action pills
                                         val isMovieType = media.mediaType == MediaType.MOVIE
                                         val isMovieWatched = bundle.status.state == TrackingState.COMPLETED
                                         val isUnitDone = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit
                                         Row(
                                             modifier = Modifier
                                                 .fillMaxWidth()
                                                 .padding(top = 2.dp),
                                             horizontalArrangement = Arrangement.spacedBy(10.dp),
                                         ) {
                                             val primaryInteraction = remember { MutableInteractionSource() }
                                             Row(
                                                 modifier = Modifier
                                                     .weight(1.18f)
                                                     .defaultMinSize(minHeight = 48.dp)
                                                     .triackPressScale(primaryInteraction)
                                                     .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accent)
                                                     .triackLiquidGlass(
                                                         shape = TriackShapes.PillShape,
                                                         variant = LiquidGlassVariant.ACTION_PILL,
                                                         accentTint = if (isMovieType && isMovieWatched) themePalette.accent else Color(0xF5FFFFFF),
                                                         elevation = 8.dp,
                                                     )
                                                     .clickable(
                                                         interactionSource = primaryInteraction,
                                                         indication = LocalIndication.current,
                                                         role = Role.Button,
                                                     ) {
                                                         haptics.confirm()
                                                         sound.play(TriackSoundEffect.COMPLETE)
                                                         when {
                                                             isMovieType -> onIntent(
                                                                 MediaDetailIntent.UpdateMovieWatched(
                                                                     watched = !isMovieWatched,
                                                                     watchedAtEpochMillis = bundle.status.completedAtEpochMillis,
                                                                     rewatchCount = bundle.status.rewatchCount,
                                                                 ),
                                                             )
                                                             isUnitDone -> onIntent(MediaDetailIntent.StartRewatch)
                                                             else -> onIntent(MediaDetailIntent.SwipeMarkNext)
                                                         }
                                                     }
                                                     .padding(horizontal = 14.dp, vertical = 12.dp),
                                                 horizontalArrangement = Arrangement.Center,
                                                 verticalAlignment = Alignment.CenterVertically,
                                             ) {
                                                 val primaryContentTint = if (isMovieType && isMovieWatched) {
                                                     themePalette.onAccent
                                                 } else {
                                                     Color(0xFF0A0A0A)
                                                 }
                                                 Icon(
                                                     imageVector = when {
                                                         isMovieType && isMovieWatched -> Icons.Rounded.Check
                                                         isUnitDone -> Icons.Rounded.Replay
                                                         else -> Icons.Rounded.Add
                                                     },
                                                     contentDescription = null,
                                                     tint = primaryContentTint,
                                                     modifier = Modifier.size(17.dp),
                                                 )
                                                 Spacer(modifier = Modifier.width(6.dp))
                                                 Text(
                                                     text = when {
                                                         isMovieType && isMovieWatched -> "Watched"
                                                         isMovieType -> "Mark Watched"
                                                         isUnitDone -> "Log Again"
                                                         else -> "Log ${bundle.activeUnitSingular} ${bundle.nextUnitNumber}"
                                                     },
                                                     style = TriackTypography.ButtonLabel,
                                                     color = primaryContentTint,
                                                     maxLines = 1,
                                                     overflow = TextOverflow.Ellipsis,
                                                 )
                                             }

                                             val secondaryInteraction = remember { MutableInteractionSource() }
                                             Row(
                                                 modifier = Modifier
                                                     .weight(0.82f)
                                                     .defaultMinSize(minHeight = 48.dp)
                                                     .triackPressScale(secondaryInteraction)
                                                     .triackFocusRing(shape = TriackShapes.PillShape, ringColor = accent)
                                                     .triackLiquidGlass(
                                                         shape = TriackShapes.PillShape,
                                                         variant = LiquidGlassVariant.ACTION_PILL,
                                                         accentTint = Color(0x88141418),
                                                         elevation = 4.dp,
                                                     )
                                                     .clickable(
                                                         interactionSource = secondaryInteraction,
                                                         indication = LocalIndication.current,
                                                         role = Role.Button,
                                                     ) {
                                                         haptics.tick()
                                                         sound.play(TriackSoundEffect.SHEET_OPEN)
                                                         if (isMovieType) {
                                                             onIntent(MediaDetailIntent.OpenEditDetailsSheet)
                                                         } else {
                                                             onIntent(MediaDetailIntent.OpenPrecisionStepper)
                                                         }
                                                     }
                                                     .padding(horizontal = 14.dp, vertical = 12.dp),
                                                 horizontalArrangement = Arrangement.Center,
                                                 verticalAlignment = Alignment.CenterVertically,
                                             ) {
                                                 Icon(
                                                     imageVector = if (isMovieType) Icons.Rounded.Edit else Icons.Rounded.Tune,
                                                     contentDescription = null,
                                                     tint = Color.White,
                                                     modifier = Modifier.size(16.dp),
                                                 )
                                                 Spacer(modifier = Modifier.width(6.dp))
                                                 Text(
                                                     text = if (isMovieType) "Edit Title" else "Adjust Step",
                                                     style = TriackTypography.ChipLabel,
                                                     color = Color.White,
                                                     maxLines = 1,
                                                 )
                                             }
                                         }

                                         // Compact 4-metric telemetry strip
                                         val loggedMinutes = bundle.recentLogs.sumOf { it.runtimeMinutesSnapshot }
                                             .takeIf { it > 0 }
                                             ?: (bundle.status.currentUnit * media.unitRuntimeMinutes)
                                         val loggedRuntimeText = MediaNormalizer.formatRuntime(loggedMinutes).ifEmpty { "0m" }
                                         val countMetric = if (isMovieType) {
                                             if (isMovieWatched) "${bundle.status.rewatchCount + 1}×" else "0×"
                                         } else {
                                             "${bundle.status.currentUnit}/${bundle.effectiveTotalUnits ?: "—"}"
                                         }
                                         val progressMetric = if (isMovieType) {
                                             if (isMovieWatched) "100%" else "0%"
                                         } else {
                                             "${(bundle.progressFraction * 100f).toInt()}%"
                                         }
                                         val scoreMetric = ratingValue?.let { String.format(Locale.US, "%.1f", it) } ?: "—"

                                         FrostedGlassCard(
                                             modifier = Modifier.fillMaxWidth(),
                                             cornerRadius = themeShapes.heroCorner,
                                             containerColor = Color(0x9E141418),
                                             borderColor = Color.White.copy(alpha = 0.12f),
                                         ) {
                                             Row(
                                                 modifier = Modifier
                                                     .fillMaxWidth()
                                                     .padding(vertical = 12.dp, horizontal = 8.dp),
                                                 verticalAlignment = Alignment.CenterVertically,
                                             ) {
                                                 HeroTelemetryCell(
                                                     label = "Progress",
                                                     value = progressMetric,
                                                     valueColor = accent,
                                                     modifier = Modifier.weight(1f),
                                                 )
                                                 HeroTelemetryDivider()
                                                 HeroTelemetryCell(
                                                     label = if (isMovieType) "Watches" else bundle.activeUnitPlural,
                                                     value = countMetric,
                                                     modifier = Modifier.weight(1f),
                                                 )
                                                 HeroTelemetryDivider()
                                                 HeroTelemetryCell(
                                                     label = "Score",
                                                     value = scoreMetric,
                                                     modifier = Modifier.weight(1f),
                                                 )
                                                 HeroTelemetryDivider()
                                                 HeroTelemetryCell(
                                                     label = "Time",
                                                     value = loggedRuntimeText,
                                                     modifier = Modifier.weight(1f),
                                                 )
                                             }
                                         }
                                     }
                                 }
                             }

                         item(key = "progress_telemetry_card", contentType = "progress_telemetry") {
                             FrostedGlassCard(
                                 modifier = Modifier
                                     .fillMaxWidth()
                                     .padding(horizontal = 20.dp, vertical = 10.dp),
                                 cornerRadius = themeShapes.heroCorner,
                                 containerColor = Color(0xB8141418),
                                 borderColor = Color.White.copy(alpha = 0.12f),
                             ) {
                                 if (media.mediaType == MediaType.MOVIE) {
                                     MovieTrackingSection(
                                         bundle = bundle,
                                         onToggleWatched = { watched ->
                                             haptics.confirm()
                                             sound.play(if (watched) TriackSoundEffect.COMPLETE else TriackSoundEffect.TOGGLE_OFF)
                                             onIntent(
                                                 MediaDetailIntent.UpdateMovieWatched(
                                                     watched = watched,
                                                     watchedAtEpochMillis = bundle.status.completedAtEpochMillis,
                                                     rewatchCount = bundle.status.rewatchCount,
                                                 ),
                                             )
                                         },
                                         onOpenDatePicker = {
                                             sound.play(TriackSoundEffect.SHEET_OPEN)
                                             showDatePicker = true
                                         },
                                         onChangeRewatchCount = { nextRewatches ->
                                             haptics.tick()
                                             sound.play(TriackSoundEffect.STEP)
                                             onIntent(
                                                 MediaDetailIntent.UpdateMovieWatched(
                                                     watched = true,
                                                     watchedAtEpochMillis = bundle.status.completedAtEpochMillis,
                                                     rewatchCount = nextRewatches,
                                                 ),
                                             )
                                         },
                                     )
                                 } else {
                                     UnitProgressTrackingSection(
                                         bundle = bundle,
                                         onIntent = onIntent,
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
                                                 color = Color.White.copy(alpha = 0.86f),
                                                 maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                                 overflow = TextOverflow.Ellipsis,
                                             )
                                             if (isTruncatable) {
                                                 val expandInteraction = remember { MutableInteractionSource() }
                                                 Text(
                                                     text = if (synopsisExpanded) "Show less" else "Read more",
                                                     style = TriackTypography.NumericMeta,
                                                     color = themePalette.accent,
                                                     modifier = Modifier
                                                         .clip(TriackShapes.ChipShape)
                                                         .clickable(
                                                             interactionSource = expandInteraction,
                                                             indication = LocalIndication.current,
                                                             role = Role.Button,
                                                         ) {
                                                             haptics.tick()
                                                             sound.play(TriackSoundEffect.CLICK)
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
                                                         .background(Color.White.copy(alpha = 0.08f))
                                                         .hairlineBorder(
                                                             shape = TriackShapes.ChipShape,
                                                             color = Color.White.copy(alpha = 0.12f),
                                                         )
                                                         .padding(horizontal = 10.dp, vertical = 5.dp),
                                                 ) {
                                                     Text(
                                                         text = genre,
                                                         style = TriackTypography.NumericMeta,
                                                         color = Color.White.copy(alpha = 0.82f),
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
                             markUpToModeEnabled = uiState.markUpToModeEnabled,
                             accentColor = accent,
                             haptics = haptics,
                             onToggleSeason = { season ->
                                 sound.play(TriackSoundEffect.CLICK)
                                 onIntent(MediaDetailIntent.ToggleSeasonAccordion(season))
                             },
                             onToggleMarkUpToMode = {
                                 sound.play(TriackSoundEffect.TAB_TICK)
                                 onIntent(MediaDetailIntent.ToggleMarkUpToMode)
                             },
                             onMarkEpisode = { unit, season ->
                                 sound.play(TriackSoundEffect.STEP)
                                 onIntent(MediaDetailIntent.MarkSingleEpisode(unit, season))
                             },
                             onMarkEpisodesUpTo = { unit, season ->
                                 sound.play(TriackSoundEffect.COMPLETE)
                                 onIntent(MediaDetailIntent.MarkEpisodesUpTo(unit, season))
                             },
                             onSelectChapterCell = { chapter ->
                                 sound.play(TriackSoundEffect.STEP)
                                 onIntent(MediaDetailIntent.SelectChapterCell(chapter))
                             },
                             onClearAnchor = {
                                 sound.play(TriackSoundEffect.CLICK)
                                 onIntent(MediaDetailIntent.ClearChapterAnchor)
                             },
                             onEditEpisodeCount = {
                                 sound.play(TriackSoundEffect.SHEET_OPEN)
                                 onIntent(MediaDetailIntent.OpenEditDetailsSheet)
                             },
                             reducedMotion = reducedMotion,
                         )

                         item(key = "management_panel", contentType = "management_panel") {
                             DetailManagementSection(
                                 bundle = bundle,
                                 onUpdateState = { state ->
                                     sound.play(TriackSoundEffect.TAB_TICK)
                                     onIntent(MediaDetailIntent.UpdateState(state))
                                 },
                                 onUpdateRating = { rating ->
                                     sound.play(TriackSoundEffect.STEP)
                                     onIntent(MediaDetailIntent.UpdateRating(rating))
                                 },
                                 onSaveNotes = { notes ->
                                     sound.play(TriackSoundEffect.COMPLETE)
                                     onIntent(MediaDetailIntent.UpdateNotes(notes))
                                 },
                                 onOpenEditDetails = {
                                     sound.play(TriackSoundEffect.SHEET_OPEN)
                                     onIntent(MediaDetailIntent.OpenEditDetailsSheet)
                                 },
                                 onRequestRemove = {
                                     sound.play(TriackSoundEffect.SHEET_OPEN)
                                     showRemoveConfirmDialog = true
                                 },
                             )
                         }
                     }
                        }

                        // Sticky scroll-pinned top header refracting scrolling detail content via Haze
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { base ->
                                    if (pinnedHeaderAlpha > 0.05f) {
                                        base.triackLiquidGlass(
                                            shape = RoundedCornerShape(0.dp),
                                            variant = LiquidGlassVariant.CHROME_CAPSULE,
                                            accentTint = Color(0xCC0A0A0E),
                                            elevation = 4.dp,
                                        )
                                    } else {
                                        base
                                    }
                                }
                                .windowInsetsPadding(WindowInsets.statusBars),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val backInteraction = remember { MutableInteractionSource() }
                                    FrostedCircleButton(
                                        onClick = {
                                            haptics.tick()
                                            sound.play(TriackSoundEffect.CLICK)
                                            onNavigateBack()
                                        },
                                        interactionSource = backInteraction,
                                        label = "Back",
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back",
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }

                                    if (showPinnedHeader || pinnedHeaderAlpha > 0.02f) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 10.dp)
                                                .graphicsLayer { alpha = pinnedHeaderAlpha },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = media.title,
                                                style = TriackTypography.CardTitleCompact,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = formatTabularText(
                                                    if (media.mediaType == MediaType.MOVIE) {
                                                        bundle.status.state.displayName
                                                    } else {
                                                        "${bundle.status.currentUnit}/${bundle.effectiveTotalUnits ?: "—"} ${bundle.activeUnitPlural.lowercase()}"
                                                    },
                                                ),
                                                style = TriackTypography.NumericMeta.tabular,
                                                color = accent,
                                                maxLines = 1,
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val editInteraction = remember { MutableInteractionSource() }
                                        FrostedCircleButton(
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.SHEET_OPEN)
                                                onIntent(MediaDetailIntent.OpenEditDetailsSheet)
                                            },
                                            interactionSource = editInteraction,
                                            label = "Edit Details",
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit Details",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }

                                        val pinInteraction = remember { MutableInteractionSource() }
                                        FrostedCircleButton(
                                            onClick = {
                                                haptics.tick()
                                                sound.play(
                                                    if (bundle.status.isPinned) {
                                                        TriackSoundEffect.TOGGLE_OFF
                                                    } else {
                                                        TriackSoundEffect.TOGGLE_ON
                                                    },
                                                )
                                                onIntent(MediaDetailIntent.TogglePin)
                                            },
                                            interactionSource = pinInteraction,
                                            label = if (bundle.status.isPinned) "Unpin title" else "Pin to top",
                                        ) {
                                            Icon(
                                                imageVector = if (bundle.status.isPinned) {
                                                    Icons.Rounded.Bookmark
                                                } else {
                                                    Icons.Rounded.BookmarkBorder
                                                },
                                                contentDescription = "Pin to top",
                                                tint = if (bundle.status.isPinned) themePalette.accent else Color.White,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                }

                                if (pinnedHeaderAlpha > 0.05f) {
                                    TriackHairlineDivider(
                                        color = Color.White.copy(alpha = 0.14f * pinnedHeaderAlpha),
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

                        if (uiState.isEditDetailsSheetOpen) {
                            EditMediaDetailsSheet(
                                bundle = bundle,
                                onDismiss = { onIntent(MediaDetailIntent.CloseEditDetailsSheet) },
                                onSave = { title, totalUnits, totalPages, totalSeasons, posterUrl, creator ->
                                    onIntent(
                                        MediaDetailIntent.SaveMediaDetails(
                                            title = title,
                                            totalUnits = totalUnits,
                                            totalPages = totalPages,
                                            totalSeasons = totalSeasons,
                                            posterUrl = posterUrl,
                                            creatorOrStudio = creator,
                                        ),
                                    )
                                },
                            )
                        }

                        if (showDatePicker) {
                            val datePickerState = rememberDatePickerState(
                                initialSelectedDateMillis = bundle.status.completedAtEpochMillis
                                    ?: System.currentTimeMillis(),
                            )
                            DatePickerDialog(
                                onDismissRequest = { showDatePicker = false },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showDatePicker = false
                                            onIntent(
                                                MediaDetailIntent.UpdateMovieWatched(
                                                    watched = true,
                                                    watchedAtEpochMillis = datePickerState.selectedDateMillis,
                                                    rewatchCount = bundle.status.rewatchCount,
                                                ),
                                            )
                                        },
                                    ) {
                                        Text("Set Date")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDatePicker = false }) {
                                        Text("Cancel")
                                    }
                                },
                            ) {
                                DatePicker(state = datePickerState)
                            }
                        }

                        if (showRemoveConfirmDialog) {
                            AlertDialog(
                                onDismissRequest = { showRemoveConfirmDialog = false },
                                containerColor = Color(0xFF1A1A20),
                                titleContentColor = Color.White,
                                textContentColor = Color.White.copy(alpha = 0.78f),
                                title = { Text("Remove from Library?", style = TriackTypography.SectionTitle) },
                                text = {
                                    Text(
                                        "Removes \"${media.title}\" and all logged progress from your local Library. You can undo immediately.",
                                        style = TriackTypography.Body,
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showRemoveConfirmDialog = false
                                            haptics.reject()
                                            onIntent(MediaDetailIntent.RemoveFromLibrary)
                                        },
                                    ) {
                                        Text("Remove", color = TriackColors.CrimsonRuby)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showRemoveConfirmDialog = false }) {
                                        Text("Cancel", color = Color.White)
                                    }
                                },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitProgressTrackingSection(
    bundle: MediaDetailBundle,
    onIntent: (MediaDetailIntent) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val maxUnit = bundle.effectiveTotalUnits ?: maxOf(bundle.status.currentUnit + 50, 100)
    var directUnitText by rememberSaveable(bundle.media.id, bundle.status.currentUnit, bundle.status.bookUnitMode) {
        mutableStateOf(bundle.status.currentUnit.toString())
    }
    var sliderDraft by remember(bundle.status.currentUnit) {
        mutableFloatStateOf(bundle.status.currentUnit.toFloat())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (bundle.media.mediaType == MediaType.BOOK) {
            SlidingSegmentedPillBar(
                labels = BookTrackingUnit.entries.map { "Track by ${it.plural}" },
                selectedIndex = bundle.status.bookUnitMode.ordinal,
                onSelectIndex = { idx ->
                    val chosen = BookTrackingUnit.entries[idx]
                    if (chosen != bundle.status.bookUnitMode) {
                        haptics.tick()
                        onIntent(MediaDetailIntent.ToggleBookUnitMode(chosen))
                    }
                },
                containerColor = Color.White.copy(alpha = 0.08f),
                indicatorColor = Color.White,
                selectedTextColor = Color(0xFF0A0A0A),
                unselectedTextColor = Color.White.copy(alpha = 0.78f),
                borderColor = Color.White.copy(alpha = 0.14f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                RollingNumberText(
                    value = bundle.status.currentUnit,
                    style = TriackTypography.BentoMetricMedium,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = bundle.effectiveTotalUnits?.let {
                        val unitWord = if (it == 1) bundle.activeUnitSingular else bundle.activeUnitPlural
                        "of $it ${unitWord.lowercase()}"
                    } ?: bundle.activeUnitPlural.lowercase(),
                    style = TriackTypography.NumericMeta,
                    color = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                text = formatTabularText("${(bundle.progressFraction * 100f).toInt()}%"),
                style = TriackTypography.NumericMeta.tabular,
                color = palette.accent,
            )
        }

        LinearProgressIndicator(
            progress = { bundle.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = palette.accent,
            trackColor = Color.White.copy(alpha = 0.12f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        // Tactile -1 / +1 Stepper + Direct Unit Number Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val minusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .triackPressScale(minusInteraction)
                    .triackFocusRing(shape = CircleShape)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .hairlineBorder(shape = CircleShape, color = Color.White.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = minusInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Decrease ${bundle.activeUnitSingular}",
                    ) {
                        haptics.tick()
                        sound.play(TriackSoundEffect.STEP)
                        onIntent(MediaDetailIntent.StepUnit(-1))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = Color.White)
            }

            OutlinedTextField(
                value = directUnitText,
                onValueChange = { raw -> directUnitText = raw.filter(Char::isDigit) },
                label = { Text(bundle.activeUnitSingular) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                    cursorColor = palette.accent,
                ),
            )

            val setInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 52.dp, minHeight = 44.dp)
                    .triackPressScale(setInteraction)
                    .triackFocusRing(shape = TriackShapes.PillShape)
                    .clip(TriackShapes.PillShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .hairlineBorder(shape = TriackShapes.PillShape, color = Color.White.copy(alpha = 0.16f))
                    .clickable(
                        interactionSource = setInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                    ) {
                        val parsed = directUnitText.toIntOrNull()
                        if (parsed != null) {
                            haptics.confirm()
                            sound.play(TriackSoundEffect.COMPLETE)
                            onIntent(MediaDetailIntent.JumpToUnit(parsed, bundle.status.currentSeason))
                        } else {
                            haptics.reject()
                            sound.play(TriackSoundEffect.REJECT)
                        }
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "Set", style = TriackTypography.ChipLabel, color = Color.White)
            }

            val plusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(44.dp)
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
                        haptics.confirm()
                        sound.play(TriackSoundEffect.STEP)
                        onIntent(MediaDetailIntent.StepUnit(1))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = palette.onAccent)
            }
        }

        Slider(
            value = sliderDraft.coerceIn(0f, maxUnit.toFloat().coerceAtLeast(1f)),
            onValueChange = { raw ->
                val snapped = raw.roundToInt().toFloat()
                if (snapped != sliderDraft) {
                    haptics.tick()
                    sound.play(TriackSoundEffect.STEP)
                    sliderDraft = snapped
                    directUnitText = snapped.toInt().toString()
                }
            },
            onValueChangeFinished = {
                onIntent(
                    MediaDetailIntent.JumpToUnit(
                        targetUnit = sliderDraft.roundToInt(),
                        seasonNumber = bundle.status.currentSeason,
                    ),
                )
            },
            valueRange = 0f..maxUnit.toFloat().coerceAtLeast(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = palette.accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
            ),
        )

        SwipeToMarkPill(
            nextUnitLabel = "${bundle.activeUnitSingular} ${bundle.nextUnitNumber}",
            accentColor = palette.accent,
            isCompleted = bundle.status.state == TrackingState.COMPLETED && bundle.isAtFinalUnit,
            onSwipeConfirmed = { onIntent(MediaDetailIntent.SwipeMarkNext) },
            onOpenPrecisionStepper = { onIntent(MediaDetailIntent.OpenPrecisionStepper) },
            onRewatch = { onIntent(MediaDetailIntent.StartRewatch) },
        )
    }
}

@Composable
private fun MovieTrackingSection(
    bundle: MediaDetailBundle,
    onToggleWatched: (Boolean) -> Unit,
    onOpenDatePicker: () -> Unit,
    onChangeRewatchCount: (Int) -> Unit,
) {
    val isWatched = bundle.status.state == TrackingState.COMPLETED
    val formattedDate = remember(bundle.status.completedAtEpochMillis) {
        val ts = bundle.status.completedAtEpochMillis ?: return@remember "Set watch date"
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(ts))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isWatched) "Watched" else "Unwatched",
                    style = TriackTypography.SectionTitle,
                    color = if (isWatched) TriackColors.SignatureVolt else Color.White,
                )
                val runtimeText = MediaNormalizer.formatRuntime(bundle.media.unitRuntimeMinutes)
                if (runtimeText.isNotEmpty()) {
                    Text(
                        text = runtimeText,
                        style = TriackTypography.NumericMeta,
                        color = Color.White.copy(alpha = 0.70f),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val watchedBtn = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 46.dp)
                        .triackPressScale(watchedBtn)
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .background(if (isWatched) TriackColors.SignatureVolt else Color.White)
                        .clickable(
                            interactionSource = watchedBtn,
                            indication = LocalIndication.current,
                            role = Role.Button,
                        ) {
                            onToggleWatched(!isWatched)
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isWatched) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF0A0A0A),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = if (isWatched) "Watched" else "Mark Watched",
                        style = TriackTypography.ButtonLabel,
                        color = Color(0xFF0A0A0A),
                    )
                }
            }
        }

        if (isWatched) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val dateInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .triackFocusRing(shape = TriackShapes.ControlShape)
                        .clip(TriackShapes.ControlShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .hairlineBorder(shape = TriackShapes.ControlShape, color = Color.White.copy(alpha = 0.14f))
                        .clickable(
                            interactionSource = dateInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onOpenDatePicker,
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = TriackColors.SignatureVolt,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = formattedDate,
                        style = TriackTypography.NumericMeta,
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(TriackShapes.ControlShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .hairlineBorder(shape = TriackShapes.ControlShape, color = Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val minusInt = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .triackFocusRing(shape = CircleShape)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = minusInt,
                                indication = LocalIndication.current,
                                enabled = bundle.status.rewatchCount > 0,
                                role = Role.Button,
                            ) {
                                onChangeRewatchCount((bundle.status.rewatchCount - 1).coerceAtLeast(0))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease rewatches", tint = Color.White, modifier = Modifier.size(16.dp))
                    }

                    val totalWatches = (bundle.status.rewatchCount + 1).coerceAtLeast(1)
                    Text(
                        text = formatTabularText("Watched ${totalWatches}×"),
                        style = TriackTypography.NumericMeta.tabular,
                        color = Color.White,
                    )

                    val plusInt = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .triackFocusRing(shape = CircleShape)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = plusInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                            ) {
                                onChangeRewatchCount(bundle.status.rewatchCount + 1)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Log rewatch", tint = TriackColors.SignatureVolt, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailManagementSection(
    bundle: MediaDetailBundle,
    onUpdateState: (TrackingState) -> Unit,
    onUpdateRating: (Float?) -> Unit,
    onSaveNotes: (String) -> Unit,
    onOpenEditDetails: () -> Unit,
    onRequestRemove: () -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    var ratingDraft by remember(bundle.status.userRating) {
        mutableFloatStateOf(bundle.status.userRating ?: 0f)
    }
    var notesDraft by rememberSaveable(bundle.media.id, bundle.status.notes) {
        mutableStateOf(bundle.status.notes)
    }

    FrostedGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = Color(0xB8141418),
        borderColor = Color.White.copy(alpha = 0.12f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Status & Notes",
                style = TriackTypography.SectionTitle,
                color = Color.White,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackingState.entries.forEach { stateOption ->
                    val selected = bundle.status.state == stateOption
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .triackPressScale(interaction)
                            .triackFocusRing(shape = TriackShapes.PillShape)
                            .clip(TriackShapes.PillShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.08f))
                            .hairlineBorder(
                                shape = TriackShapes.PillShape,
                                color = Color.White.copy(alpha = 0.14f),
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                            ) {
                                haptics.tick()
                                onUpdateState(stateOption)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stateOption.displayName,
                            style = TriackTypography.NumericMeta,
                            color = if (selected) Color(0xFF0A0A0A) else Color.White,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Personal Score",
                        style = TriackTypography.CardTitleCompact,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Text(
                        text = formatTabularText(
                            if (ratingDraft <= 0.1f) {
                                "Unrated"
                            } else {
                                String.format(Locale.US, "%.1f / 10", ratingDraft)
                            },
                        ),
                        style = TriackTypography.ChipLabel,
                        color = TriackColors.SignatureVolt,
                    )
                }
                Slider(
                    value = ratingDraft,
                    onValueChange = { raw ->
                        val snapped = (raw * 2f).roundToInt() / 2f
                        if (snapped != ratingDraft) {
                            haptics.tick()
                            ratingDraft = snapped
                        }
                    },
                    onValueChangeFinished = {
                        onUpdateRating(ratingDraft.takeIf { it > 0.1f })
                    },
                    valueRange = 0f..10f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = TriackColors.SignatureVolt,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                    ),
                )
            }

            OutlinedTextField(
                value = notesDraft,
                onValueChange = { notesDraft = it },
                label = { Text("Personal Notes & Review") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                    cursorColor = TriackColors.SignatureVolt,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val saveNotesInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 46.dp)
                        .triackPressScale(saveNotesInteraction)
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .background(Color.White)
                        .clickable(
                            interactionSource = saveNotesInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                        ) {
                            haptics.confirm()
                            onSaveNotes(notesDraft)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Save Notes",
                        style = TriackTypography.ButtonLabel,
                        color = Color(0xFF0A0A0A),
                    )
                }

                val editInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 46.dp)
                        .triackPressScale(editInteraction)
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .hairlineBorder(shape = TriackShapes.PillShape, color = Color.White.copy(alpha = 0.16f))
                        .clickable(
                            interactionSource = editInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onOpenEditDetails,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Edit Details",
                        style = TriackTypography.ChipLabel,
                        color = Color.White,
                    )
                }
            }

            val removeInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp)
                    .triackPressScale(removeInteraction)
                    .triackFocusRing(shape = TriackShapes.PillShape)
                    .clip(TriackShapes.PillShape)
                    .background(TriackColors.CrimsonRuby.copy(alpha = 0.16f))
                    .hairlineBorder(
                        shape = TriackShapes.PillShape,
                        color = TriackColors.CrimsonRuby.copy(alpha = 0.42f),
                    )
                    .clickable(
                        interactionSource = removeInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = onRequestRemove,
                    )
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = TriackColors.CrimsonRuby,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Remove from Library",
                    style = TriackTypography.ChipLabel,
                    color = TriackColors.CrimsonRuby,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditMediaDetailsSheet(
    bundle: MediaDetailBundle,
    onDismiss: () -> Unit,
    onSave: (title: String, totalUnits: Int?, totalPages: Int?, totalSeasons: Int?, posterUrl: String?, creatorOrStudio: String?) -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable(bundle.media.id) { mutableStateOf(bundle.media.title) }
    var creator by rememberSaveable(bundle.media.id) { mutableStateOf(bundle.media.creatorOrStudio.orEmpty()) }
    var totalUnitsRaw by rememberSaveable(bundle.media.id) {
        mutableStateOf(bundle.media.totalUnits?.toString().orEmpty())
    }
    var totalPagesRaw by rememberSaveable(bundle.media.id) {
        mutableStateOf(bundle.media.totalPages?.toString().orEmpty())
    }
    var totalSeasonsRaw by rememberSaveable(bundle.media.id) {
        mutableStateOf((bundle.media.totalSeasons ?: 1).toString())
    }
    var posterUrl by rememberSaveable(bundle.media.id) {
        mutableStateOf(bundle.media.posterUrl.orEmpty())
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.White,
        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
        cursorColor = TriackColors.SignatureVolt,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color(0xFF141418),
        contentColor = Color.White,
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
                text = "Edit Title Details",
                style = TriackTypography.SectionTitle,
                color = Color.White,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = creator,
                onValueChange = { creator = it },
                label = { Text("Creator / Author / Studio") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = totalUnitsRaw,
                    onValueChange = { totalUnitsRaw = it.filter(Char::isDigit) },
                    label = { Text("Total ${bundle.media.mediaType.unitPlural}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                if (bundle.media.mediaType == MediaType.BOOK) {
                    OutlinedTextField(
                        value = totalPagesRaw,
                        onValueChange = { totalPagesRaw = it.filter(Char::isDigit) },
                        label = { Text("Total Pages") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                } else if (bundle.media.mediaType.isEpisodicScreen) {
                    OutlinedTextField(
                        value = totalSeasonsRaw,
                        onValueChange = { totalSeasonsRaw = it.filter(Char::isDigit) },
                        label = { Text("Seasons") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            OutlinedTextField(
                value = posterUrl,
                onValueChange = { posterUrl = it },
                label = { Text("Custom Cover URL") },
                placeholder = { Text("https://...") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            val saveInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .triackPressScale(saveInteraction)
                    .triackFocusRing(shape = TriackShapes.PillShape)
                    .clip(TriackShapes.PillShape)
                    .background(TriackColors.SignatureVolt)
                    .clickable(
                        interactionSource = saveInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                    ) {
                        haptics.confirm()
                        onSave(
                            title,
                            totalUnitsRaw.toIntOrNull(),
                            totalPagesRaw.toIntOrNull(),
                            totalSeasonsRaw.toIntOrNull(),
                            posterUrl,
                            creator,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Save Details",
                    style = TriackTypography.ButtonLabel,
                    color = Color(0xFF0A0A0A),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun HeroTelemetryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = formatTabularText(value),
            style = TriackTypography.CardTitle.tabular.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = label,
            style = TriackTypography.NumericMeta,
            color = Color.White.copy(alpha = 0.62f),
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroTelemetryDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(Color.White.copy(alpha = 0.12f)),
    )
}

@Composable
private fun FrostedCircleButton(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource,
    label: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .triackPressScale(interactionSource)
            .triackFocusRing(shape = CircleShape)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .triackLiquidGlass(
                    shape = CircleShape,
                    variant = LiquidGlassVariant.CHROME_CAPSULE,
                    accentTint = Color(0x9E101016),
                    elevation = 6.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
