package com.triack.app.presentation.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.formatTabularText
import com.triack.app.core.designsystem.theme.tabular
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaDetailBundle
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.domain.sync.CloudSyncStatus
import com.triack.app.presentation.dashboard.components.CompletedTitlesBentoCard
import com.triack.app.presentation.dashboard.components.GenreDonutChartCard
import com.triack.app.presentation.dashboard.components.ObsidianActivityHeatmapCard
import com.triack.app.presentation.dashboard.components.StreakMetricBentoCard
import com.triack.app.presentation.dashboard.components.TotalHoursBentoCard
import com.triack.app.presentation.dashboard.components.UnitsLoggedBentoCard
import com.triack.app.presentation.dashboard.components.WeeklyActivityChartCard
import java.time.Year
import kotlinx.collections.immutable.ImmutableList

@Composable
fun DashboardRoute(
    onOpenSettings: () -> Unit = {},
    onOpenMediaDetail: (String) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DashboardEffect.LaunchGoogleSignIn -> viewModel.launchGoogleSignIn(context)
                is DashboardEffect.NavigateToSyncSettings -> onOpenSettings()
                is DashboardEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
        onOpenSettings = onOpenSettings,
        onOpenMediaDetail = onOpenMediaDetail,
    )
}

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onIntent: (DashboardIntent) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenMediaDetail: (String) -> Unit = {},
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val prefs = uiState.preferences
    val isSignedIn = !prefs.googleAccountEmail.isNullOrBlank()
    val avatarModel = prefs.avatarUrl?.takeIf { it.isNotBlank() } ?: prefs.googleAccountPhotoUrl

    Scaffold(
        containerColor = palette.canvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 104.dp)
                        .fillMaxWidth()
                        .clip(TriackShapes.ControlShape)
                        .background(palette.elevated)
                        .hairlineBorder(shape = TriackShapes.ControlShape, color = palette.border)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
            if (uiState.isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(150.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShimmerSkeletonCard(modifier = Modifier.weight(1f).height(120.dp))
                        ShimmerSkeletonCard(modifier = Modifier.weight(1f).height(120.dp))
                    }
                    ShimmerSkeletonCard(modifier = Modifier.fillMaxWidth().height(200.dp))
                }
            } else {
                val snapshot = uiState.snapshot

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = 124.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(
                        span = { GridItemSpan(2) },
                        key = "profile_topbar",
                        contentType = "header",
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Profile",
                                    style = TriackTypography.HeroTitle,
                                    color = palette.textPrimary,
                                )
                                SyncStatusChip(
                                    syncStatus = uiState.syncStatus,
                                    onClick = {
                                        if (isSignedIn) {
                                            haptics.tick()
                                            onIntent(DashboardIntent.SyncNow)
                                        } else {
                                            haptics.tick()
                                            onOpenSettings()
                                        }
                                    },
                                )
                            }

                            val settingsInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .triackPressScale(settingsInteraction)
                                    .triackFocusRing(shape = CircleShape)
                                    .clip(CircleShape)
                                    .background(palette.card)
                                    .hairlineBorder(shape = CircleShape, color = palette.border)
                                    .clickable(
                                        interactionSource = settingsInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                        onClickLabel = "Settings",
                                    ) {
                                        haptics.tick()
                                        onOpenSettings()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Profile Hero Card
                    item(
                        span = { GridItemSpan(2) },
                        key = "profile_hero_card",
                        contentType = "profile_hero",
                    ) {
                        TonalPanel(
                            cornerRadius = TriackShapes.HeroCorner,
                            containerColor = palette.card,
                            borderColor = palette.border,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(palette.elevated)
                                            .hairlineBorder(shape = CircleShape, color = palette.border),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!avatarModel.isNullOrBlank()) {
                                            AsyncImage(
                                                model = avatarModel,
                                                contentDescription = "${prefs.displayName} avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(
                                                text = prefs.displayName.take(1).uppercase(),
                                                style = TriackTypography.DisplayTitle,
                                                color = palette.accent,
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = prefs.displayName,
                                            style = TriackTypography.SectionTitle,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = prefs.handle,
                                            style = TriackTypography.NumericMeta,
                                            color = palette.textTertiary,
                                            maxLines = 1,
                                        )
                                        prefs.googleAccountEmail?.let { email ->
                                            Text(
                                                text = email,
                                                style = TriackTypography.NumericMeta,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    val editInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 36.dp)
                                            .triackPressScale(editInteraction)
                                            .triackFocusRing(shape = TriackShapes.PillShape)
                                            .clip(TriackShapes.PillShape)
                                            .background(palette.elevated)
                                            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                                            .clickable(
                                                interactionSource = editInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                            ) {
                                                haptics.tick()
                                                onIntent(DashboardIntent.OpenEditProfile)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Edit",
                                            style = TriackTypography.NumericMeta,
                                            color = palette.textPrimary,
                                        )
                                    }
                                }

                                if (prefs.bio.isNotBlank()) {
                                    Text(
                                        text = prefs.bio,
                                        style = TriackTypography.BodyCompact,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (!isSignedIn) {
                        item(
                            span = { GridItemSpan(2) },
                            key = "google_signin_prompt",
                            contentType = "sync_prompt",
                        ) {
                            EditorialRevealItem(index = 0, key = "profile_cards") {
                                TonalPanel(
                                    cornerRadius = TriackShapes.HeroCorner,
                                    containerColor = palette.card,
                                    borderColor = palette.border,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = "Sign in with Google to sync across devices",
                                                style = TriackTypography.CardTitleCompact,
                                                color = palette.textPrimary,
                                            )
                                            Text(
                                                text = "Private Drive AppData backup · Local-first merge",
                                                style = TriackTypography.NumericMeta,
                                                color = palette.textSecondary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        val signInInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 42.dp)
                                                .triackPressScale(signInInteraction)
                                                .triackFocusRing(shape = TriackShapes.PillShape)
                                                .clip(TriackShapes.PillShape)
                                                .background(palette.activePillBg)
                                                .clickable(
                                                    interactionSource = signInInteraction,
                                                    indication = LocalIndication.current,
                                                    role = Role.Button,
                                                ) {
                                                    haptics.confirm()
                                                    onIntent(DashboardIntent.RequestGoogleSignIn)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Sign in",
                                                style = TriackTypography.ChipLabel,
                                                color = palette.activePillContent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Favorite 4 Showcase
                    item(
                        span = { GridItemSpan(2) },
                        key = "favorite_4_shelf",
                        contentType = "favorite_4",
                    ) {
                        EditorialRevealItem(index = 1, key = "profile_cards") {
                            FavoriteFourShowcaseCard(
                                favorites = uiState.favoriteBundles,
                                onOpenDetail = { mediaId ->
                                    haptics.tick()
                                    onOpenMediaDetail(mediaId)
                                },
                                onOpenPicker = {
                                    haptics.tick()
                                    onIntent(DashboardIntent.OpenFavoritePicker)
                                },
                            )
                        }
                    }

                    // Yearly Goal Card
                    item(
                        span = { GridItemSpan(2) },
                        key = "yearly_goal_card",
                        contentType = "yearly_goal",
                    ) {
                        EditorialRevealItem(index = 2, key = "profile_cards") {
                            YearlyGoalCard(
                                completedThisYear = uiState.completedThisYear,
                                target = prefs.yearlyGoalTarget,
                                onEditGoal = {
                                    haptics.tick()
                                    onIntent(DashboardIntent.OpenGoalDialog)
                                },
                            )
                        }
                    }

                    if (snapshot.totalUnitsLogged == 0L) {
                        item(
                            span = { GridItemSpan(2) },
                            key = "showcase_prompt",
                            contentType = "prompt_card",
                        ) {
                            TonalPanel(
                                cornerRadius = TriackShapes.HeroCorner,
                                containerColor = palette.card,
                                borderColor = palette.border,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "No activity recorded yet",
                                            style = TriackTypography.CardTitle,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = "Load sample history to populate streaks and charts.",
                                            style = TriackTypography.BodyCompact,
                                            color = palette.textSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.size(12.dp))
                                    val seedInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 46.dp)
                                            .triackPressScale(seedInteraction)
                                            .triackFocusRing(shape = TriackShapes.PillShape)
                                            .clip(TriackShapes.PillShape)
                                            .background(palette.activePillBg)
                                            .clickable(
                                                interactionSource = seedInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                            ) {
                                                haptics.confirm()
                                                onIntent(DashboardIntent.LoadShowcaseData)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Load Samples",
                                            style = TriackTypography.ChipLabel,
                                            color = palette.activePillContent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2x2 Bento Telemetry Grid
                    item(
                        span = { GridItemSpan(1) },
                        key = "bento_streak_card",
                        contentType = "metric_bento",
                    ) {
                        EditorialRevealItem(index = 3, key = "profile_cards") {
                            StreakMetricBentoCard(streakDays = snapshot.currentStreakDays)
                        }
                    }

                    item(
                        span = { GridItemSpan(1) },
                        key = "bento_hours_card",
                        contentType = "metric_bento",
                    ) {
                        EditorialRevealItem(index = 4, key = "profile_cards") {
                            TotalHoursBentoCard(totalHoursConsumed = snapshot.totalHoursConsumed)
                        }
                    }

                    item(
                        span = { GridItemSpan(1) },
                        key = "bento_units_card",
                        contentType = "metric_bento",
                    ) {
                        EditorialRevealItem(index = 5, key = "profile_cards") {
                            UnitsLoggedBentoCard(totalUnitsLogged = snapshot.totalUnitsLogged)
                        }
                    }

                    item(
                        span = { GridItemSpan(1) },
                        key = "bento_completed_card",
                        contentType = "metric_bento",
                    ) {
                        EditorialRevealItem(index = 6, key = "profile_cards") {
                            CompletedTitlesBentoCard(completedTitlesCount = snapshot.completedTitlesCount)
                        }
                    }

                    // Weekly Dot-Matrix Cadence Grid
                    item(
                        span = { GridItemSpan(2) },
                        key = "weekly_chart_card",
                        contentType = "weekly_chart",
                    ) {
                        EditorialRevealItem(index = 7, key = "profile_cards") {
                            WeeklyActivityChartCard(
                                points = snapshot.weeklyActivity,
                                selectedDayIndex = uiState.selectedWeeklyDayIndex,
                                onSelectDay = { idx -> onIntent(DashboardIntent.SelectWeeklyDay(idx)) },
                            )
                        }
                    }

                    // Media & Genre Breakdown
                    item(
                        span = { GridItemSpan(2) },
                        key = "genre_breakdown_card",
                        contentType = "genre_breakdown",
                    ) {
                        EditorialRevealItem(index = 8, key = "profile_cards") {
                            GenreDonutChartCard(
                                slices = snapshot.genreSlices,
                                selectedIndex = uiState.selectedGenreIndex,
                                activeSlice = uiState.activeGenreSlice,
                                onSelectSlice = { idx ->
                                    onIntent(DashboardIntent.SelectGenreSlice(idx))
                                },
                            )
                        }
                    }

                    // 90-Day Dot-Matrix Heatmap
                    item(
                        span = { GridItemSpan(2) },
                        key = "heatmap_card",
                        contentType = "heatmap",
                    ) {
                        EditorialRevealItem(index = 9, key = "profile_cards") {
                            ObsidianActivityHeatmapCard(
                                cells = snapshot.heatmapCells,
                                selectedCell = uiState.selectedHeatmapCell,
                                onSelectCell = { cell ->
                                    onIntent(DashboardIntent.SelectHeatmapCell(cell))
                                },
                            )
                        }
                    }
                }
            }

            if (uiState.isEditProfileOpen) {
                EditProfileSheet(
                    initialName = prefs.displayName,
                    initialHandle = prefs.handle,
                    initialBio = prefs.bio,
                    initialAvatarUrl = avatarModel.orEmpty(),
                    onDismiss = { onIntent(DashboardIntent.CloseEditProfile) },
                    onSave = { name, handle, bio, avatar ->
                        onIntent(DashboardIntent.SaveProfile(name, handle, bio, avatar))
                    },
                )
            }

            if (uiState.isFavoritePickerOpen) {
                FavoriteFourPickerSheet(
                    candidates = uiState.libraryCandidates,
                    selectedIds = prefs.favoriteMediaIds,
                    onToggleFavorite = { mediaId -> onIntent(DashboardIntent.ToggleFavoriteMedia(mediaId)) },
                    onDismiss = { onIntent(DashboardIntent.CloseFavoritePicker) },
                )
            }

            if (uiState.isGoalDialogOpen) {
                YearlyGoalDialog(
                    currentTarget = prefs.yearlyGoalTarget,
                    onDismiss = { onIntent(DashboardIntent.CloseGoalDialog) },
                    onSave = { target -> onIntent(DashboardIntent.SaveYearlyGoal(target)) },
                )
            }
        }
    }
}

@Composable
private fun SyncStatusChip(
    syncStatus: CloudSyncStatus,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val (label, icon, tint) = when (syncStatus) {
        is CloudSyncStatus.Synced -> Triple("Synced", Icons.Rounded.CloudDone, palette.success)
        is CloudSyncStatus.Syncing -> Triple("Syncing…", Icons.Rounded.Sync, palette.accent)
        is CloudSyncStatus.Error -> Triple("Sync Error", Icons.Rounded.CloudOff, palette.destructive)
        is CloudSyncStatus.LocalOnly -> Triple("Local Only", Icons.Rounded.CloudOff, palette.textTertiary)
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .triackFocusRing(shape = TriackShapes.PillShape)
            .clip(TriackShapes.PillShape)
            .background(palette.card)
            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = TriackTypography.NumericMeta,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun FavoriteFourShowcaseCard(
    favorites: ImmutableList<MediaDetailBundle>,
    onOpenDetail: (String) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    TonalPanel(
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = palette.card,
        borderColor = palette.border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Favorite 4",
                    style = TriackTypography.CardTitle,
                    color = palette.textPrimary,
                )
                val editInteraction = remember { MutableInteractionSource() }
                Text(
                    text = if (favorites.isEmpty()) "Pin Favorites" else "Edit",
                    style = TriackTypography.NumericMeta,
                    color = palette.accent,
                    modifier = Modifier
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .clickable(
                            interactionSource = editInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onOpenPicker,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (slot in 0 until 4) {
                    val bundle = favorites.getOrNull(slot)
                    if (bundle != null) {
                        val slotShape = RoundedCornerShape(10.dp)
                        EditorialPosterPlate(
                            title = bundle.media.title,
                            mediaType = bundle.media.mediaType,
                            posterUrl = bundle.media.posterUrl,
                            releaseYear = bundle.media.releaseYear,
                            creatorOrStudio = bundle.media.creatorOrStudio,
                            compactFallback = true,
                            cornerRadius = 10.dp,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(2f / 3f)
                                .triackFocusRing(shape = slotShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = bundle.media.title,
                                ) {
                                    onOpenDetail(bundle.media.id)
                                },
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(2f / 3f)
                                .triackFocusRing(shape = RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.elevated)
                                .hairlineBorder(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.border,
                                )
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Pin favorite title",
                                    onClick = onOpenPicker,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Favorite",
                                tint = palette.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearlyGoalCard(
    completedThisYear: Int,
    target: Int,
    onEditGoal: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val safeTarget = target.coerceAtLeast(1)
    val year = remember { Year.now().value }
    val segments = 10
    val filledSegments = ((completedThisYear.toFloat() / safeTarget.toFloat()) * segments)
        .toInt()
        .coerceIn(0, segments)

    TonalPanel(
        cornerRadius = TriackShapes.HeroCorner,
        containerColor = palette.card,
        borderColor = palette.border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Yearly Goal",
                    style = TriackTypography.CardTitle,
                    color = palette.textPrimary,
                )
                val editInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "Set Target",
                    style = TriackTypography.NumericMeta,
                    color = palette.accent,
                    modifier = Modifier
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .clickable(
                            interactionSource = editInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onEditGoal,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = formatTabularText("$completedThisYear / $safeTarget"),
                    style = TriackTypography.BentoMetricMedium,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Completed in $year",
                    style = TriackTypography.NumericMeta,
                    color = palette.textSecondary,
                )
            }

            // Sleek 10-segment goal bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (i in 0 until segments) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (i < filledSegments) palette.accent else palette.elevated),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    initialName: String,
    initialHandle: String,
    initialBio: String,
    initialAvatarUrl: String,
    onDismiss: () -> Unit,
    onSave: (displayName: String, handle: String, bio: String, avatarUrl: String?) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by rememberSaveable { mutableStateOf(initialName) }
    var handle by rememberSaveable { mutableStateOf(initialHandle) }
    var bio by rememberSaveable { mutableStateOf(initialBio) }
    var avatarUrl by rememberSaveable { mutableStateOf(initialAvatarUrl) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            avatarUrl = uri.toString()
        }
    }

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
                text = "Edit Profile",
                style = TriackTypography.SectionTitle,
                color = palette.textPrimary,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .background(palette.card)
                        .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                        .clickable(role = Role.Button) {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Choose Photo",
                            style = TriackTypography.ChipLabel,
                            color = palette.textPrimary,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = handle,
                onValueChange = { handle = it },
                label = { Text("Handle") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio") },
                maxLines = 3,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = avatarUrl,
                onValueChange = { avatarUrl = it },
                label = { Text("Avatar Image URL (Optional)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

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
                        onSave(displayName, handle, bio, avatarUrl.trim().takeIf { it.isNotEmpty() })
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Save Profile",
                    style = TriackTypography.ButtonLabel,
                    color = palette.activePillContent,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoriteFourPickerSheet(
    candidates: ImmutableList<MediaDetailBundle>,
    selectedIds: ImmutableList<String>,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.elevated,
        contentColor = palette.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) snap() else TriackMotion.sheetMorphSpring(),
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Select Favorite 4",
                    style = TriackTypography.SectionTitle,
                    color = palette.textPrimary,
                )
                Text(
                    text = "${selectedIds.size} / 4",
                    style = TriackTypography.NumericMeta.tabular,
                    color = palette.accent,
                )
            }

            if (candidates.isEmpty()) {
                Text(
                    text = "Track titles in your Library first to pin them to your Favorite 4 shelf.",
                    style = TriackTypography.Body,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = candidates,
                        key = { it.media.id },
                    ) { bundle ->
                        val isPinned = bundle.media.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .triackFocusRing(shape = TriackShapes.ControlShape)
                                .clip(TriackShapes.ControlShape)
                                .background(if (isPinned) palette.card else Color.Transparent)
                                .hairlineBorder(
                                    shape = TriackShapes.ControlShape,
                                    color = if (isPinned) palette.accent else palette.border,
                                )
                                .clickable(role = Role.Button) {
                                    haptics.tick()
                                    onToggleFavorite(bundle.media.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bundle.media.title,
                                    style = TriackTypography.CardTitleCompact,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = MediaNormalizer.formatLibrarySubtitle(bundle),
                                    style = TriackTypography.NumericMeta,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Pinned",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun YearlyGoalDialog(
    currentTarget: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    var draft by rememberSaveable { mutableStateOf(currentTarget.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevated,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = "Set Yearly Completion Goal",
                style = TriackTypography.SectionTitle,
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.filter(Char::isDigit) },
                label = { Text("Titles per year (1–500)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val target = (draft.toIntOrNull() ?: currentTarget).coerceIn(1, 500)
                    onSave(target)
                },
            ) {
                Text("Save", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textPrimary)
            }
        },
    )
}
