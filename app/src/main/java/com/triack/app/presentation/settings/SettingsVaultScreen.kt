package com.triack.app.presentation.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.triack.app.core.designsystem.audio.LocalTriackSound
import com.triack.app.core.designsystem.audio.SoundProfile
import com.triack.app.core.designsystem.audio.TriackSoundEffect
import com.triack.app.core.designsystem.components.LiquidGlassIconCircle
import com.triack.app.core.designsystem.components.LiquidGlassPillButton
import com.triack.app.core.designsystem.components.LiquidGlassVariant
import com.triack.app.core.designsystem.components.SlidingSegmentedPillBar
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.components.triackLiquidGlass
import com.triack.app.core.designsystem.theme.LocalTriackHazeState
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.TmdbAuthState
import com.triack.app.data.auth.TmdbDeepLinkBus
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AccentPreset
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.CardCornerStyle
import com.triack.app.domain.preferences.GlassIntensity
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.preferences.MotionPreference
import com.triack.app.domain.preferences.TriackStartTab
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncStatus
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SettingsVaultRoute(
    focusSection: String? = null,
    onNavigateBack: () -> Unit,
    viewModel: SettingsVaultViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { destUri ->
        if (destUri != null) {
            viewModel.writeExportJsonToUri(context, destUri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { sourceUri ->
        if (sourceUri != null) {
            viewModel.importBackupJsonFromUri(context, sourceUri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsVaultEffect.LaunchAniListCustomTabs ->
                    viewModel.launchCustomTabsAuth(context, effect.clientId)
                is SettingsVaultEffect.LaunchTmdbWebsiteFlow ->
                    viewModel.launchTmdbWebsiteLogin(context)
                is SettingsVaultEffect.LaunchGoogleSignInFlow ->
                    viewModel.launchGoogleSignIn(context)
                is SettingsVaultEffect.LaunchExportJsonDocument ->
                    exportLauncher.launch("triack-backup.json")
                is SettingsVaultEffect.LaunchImportJsonDocument ->
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                is SettingsVaultEffect.ShowMessage ->
                    snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    SettingsVaultScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        focusSection = focusSection,
        onNavigateBack = onNavigateBack,
        onIntent = viewModel::onIntent,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsVaultScreen(
    uiState: SettingsVaultUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onIntent: (SettingsVaultIntent) -> Unit,
    focusSection: String? = null,
) {
    val palette = TriackThemeTokens.palette
    val shapes = TriackThemeTokens.shapes
    val haptics = LocalTriackHaptics.current
    val sound = LocalTriackSound.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentials = uiState.credentials
    val prefs = uiState.preferences

    val screenHazeState = rememberHazeState()
    val listState = rememberLazyListState()

    var tmdbDraft by rememberSaveable(credentials.tmdbApiKey) {
        mutableStateOf(credentials.tmdbApiKey.orEmpty())
    }
    var googleBooksDraft by rememberSaveable(credentials.googleBooksApiKey) {
        mutableStateOf(credentials.googleBooksApiKey.orEmpty())
    }
    var metronUserDraft by rememberSaveable(credentials.metronUsername) {
        mutableStateOf(credentials.metronUsername.orEmpty())
    }
    var metronPassDraft by rememberSaveable(credentials.metronPassword) {
        mutableStateOf(credentials.metronPassword.orEmpty())
    }
    var aniListClientIdDraft by rememberSaveable(credentials.aniListClientId, uiState.configuredAniListClientId) {
        mutableStateOf(credentials.aniListClientId ?: uiState.configuredAniListClientId)
    }
    var googleClientIdDraft by rememberSaveable(credentials.googleClientIdOverride, uiState.configuredGoogleClientId) {
        mutableStateOf(credentials.googleClientIdOverride ?: uiState.configuredGoogleClientId)
    }
    var aniListTokenDraft by rememberSaveable { mutableStateOf("") }
    var volumeDraft by remember(prefs.soundVolume) { mutableFloatStateOf(prefs.soundVolume) }

    var showTmdbSecret by rememberSaveable { mutableStateOf(false) }
    var showGoogleBooksSecret by rememberSaveable { mutableStateOf(false) }
    var showAniListSecret by rememberSaveable { mutableStateOf(false) }
    var showMetronSecret by rememberSaveable { mutableStateOf(false) }
    var showPurgeConfirmDialog by rememberSaveable { mutableStateOf(false) }

    var expandTmdbManual by rememberSaveable { mutableStateOf(false) }
    var expandAniListManual by rememberSaveable { mutableStateOf(false) }
    var expandGoogleClientId by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(focusSection) {
        if (focusSection == "customize") {
            listState.animateScrollToItem(0)
        } else if (focusSection == "vault") {
            listState.animateScrollToItem(4)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedLabelColor = palette.textPrimary,
        unfocusedLabelColor = palette.textSecondary,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    CompositionLocalProvider(LocalTriackHazeState provides screenHazeState) {
        Scaffold(
            containerColor = palette.canvas,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 28.dp)
                            .fillMaxWidth()
                            .triackLiquidGlass(
                                shape = shapes.cardShape,
                                variant = LiquidGlassVariant.CHROME_CAPSULE,
                            )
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
                    .background(palette.canvas)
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas)
                        .hazeSource(state = screenHazeState)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .navigationBarsPadding()
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 78.dp,
                        bottom = 48.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 1. CUSTOMIZATION STUDIO (Theme, Accent, Liquid Glass, Shapes, Motion, Layout)
                    item(key = "studio_header") {
                        SectionHeaderTitle(
                            text = "Customization Studio",
                            icon = Icons.Rounded.Palette,
                        )
                    }

                    item(key = "studio_appearance") {
                        TonalPanel(
                            cornerRadius = shapes.heroCorner,
                            borderColor = if (focusSection == "customize") {
                                palette.accent.copy(alpha = 0.50f)
                            } else {
                                palette.border
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                // Theme Mode
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Theme Surface",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = AppThemeMode.entries.map { it.label },
                                        selectedIndex = prefs.themeMode.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = AppThemeMode.entries[idx]
                                            if (chosen != prefs.themeMode) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetThemeMode(chosen))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Accent Palette Swatches
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Signature Accent",
                                            style = TriackTypography.CardTitleCompact,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = prefs.accentPreset.label,
                                            style = TriackTypography.NumericMeta,
                                            color = palette.accent,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AccentPreset.entries.forEach { preset ->
                                            val swatchColor = Color(
                                                if (palette.isDark) preset.darkAccentHex else preset.lightAccentHex,
                                            )
                                            val onSwatchColor = Color(
                                                if (palette.isDark) preset.darkOnAccentHex else preset.lightOnAccentHex,
                                            )
                                            val selected = prefs.accentPreset == preset
                                            val interaction = remember { MutableInteractionSource() }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .triackPressScale(interaction)
                                                    .triackFocusRing(shape = shapes.controlShape)
                                                    .clip(shapes.controlShape)
                                                    .clickable(
                                                        interactionSource = interaction,
                                                        indication = LocalIndication.current,
                                                        role = Role.RadioButton,
                                                        onClick = {
                                                            haptics.tick()
                                                            sound.play(TriackSoundEffect.TOGGLE_ON)
                                                            onIntent(SettingsVaultIntent.SetAccentPreset(preset))
                                                        },
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .hairlineBorder(
                                                            shape = CircleShape,
                                                            borderWidth = if (selected) 2.5.dp else 1.dp,
                                                            color = if (selected) palette.textPrimary else palette.border,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "${preset.label} selected",
                                                            tint = onSwatchColor,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = preset.label,
                                                    style = TriackTypography.NumericMeta,
                                                    color = if (selected) palette.textPrimary else palette.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                }

                                TriackHairlineDivider()

                                // Liquid Glass Refraction Depth
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Liquid Glass Finish",
                                            style = TriackTypography.CardTitleCompact,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = prefs.glassIntensity.label,
                                            style = TriackTypography.NumericMeta,
                                            color = palette.textSecondary,
                                        )
                                    }
                                    SlidingSegmentedPillBar(
                                        labels = GlassIntensity.entries.map { it.label },
                                        selectedIndex = prefs.glassIntensity.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = GlassIntensity.entries[idx]
                                            if (chosen != prefs.glassIntensity) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetGlassIntensity(chosen))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Card Geometry
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Corner Geometry",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = CardCornerStyle.entries.map { it.label },
                                        selectedIndex = prefs.cardCornerStyle.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = CardCornerStyle.entries[idx]
                                            if (chosen != prefs.cardCornerStyle) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetCardCornerStyle(chosen))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Motion Feel
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Motion & Physics",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = MotionPreference.entries.map { it.label },
                                        selectedIndex = prefs.motionPreference.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = MotionPreference.entries[idx]
                                            if (chosen != prefs.motionPreference) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetMotionPreference(chosen))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Start Tab
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Launch Tab",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = TriackStartTab.entries.map { it.label },
                                        selectedIndex = prefs.startTab.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = TriackStartTab.entries[idx]
                                            if (chosen != prefs.startTab) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetStartTab(chosen))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Poster Grid Density
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Poster Grid Density",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = listOf("2 Columns", "3 Columns", "4 Columns"),
                                        selectedIndex = (prefs.gridColumnCount - 2).coerceIn(0, 2),
                                        onSelectIndex = { idx ->
                                            val cols = idx + 2
                                            if (cols != prefs.gridColumnCount) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetGridColumnCount(cols))
                                            }
                                        },
                                    )
                                }

                                TriackHairlineDivider()

                                // Floating Dock Labels Toggle
                                SettingsToggleRow(
                                    title = "Floating Dock Labels",
                                    subtitle = "Hide text beneath icons for a compact translucent pill",
                                    checked = prefs.showDockLabels,
                                    onCheckedChange = { show ->
                                        haptics.tick()
                                        sound.play(if (show) TriackSoundEffect.TOGGLE_ON else TriackSoundEffect.TOGGLE_OFF)
                                        onIntent(SettingsVaultIntent.SetShowDockLabels(show))
                                    },
                                )

                                TriackHairlineDivider()

                                // Default Home Category
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Default Home Category",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .triackDirectionalKeys(
                                                onPrevious = {
                                                    val entries = HomeDiscoveryCategory.entries
                                                    val prev = (prefs.defaultHomeCategory.ordinal - 1 + entries.size) % entries.size
                                                    haptics.tick()
                                                    sound.play(TriackSoundEffect.TAB_TICK)
                                                    onIntent(SettingsVaultIntent.SetDefaultHomeCategory(entries[prev]))
                                                },
                                                onNext = {
                                                    val entries = HomeDiscoveryCategory.entries
                                                    val next = (prefs.defaultHomeCategory.ordinal + 1) % entries.size
                                                    haptics.tick()
                                                    sound.play(TriackSoundEffect.TAB_TICK)
                                                    onIntent(SettingsVaultIntent.SetDefaultHomeCategory(entries[next]))
                                                },
                                            ),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        HomeDiscoveryCategory.entries.forEach { cat ->
                                            SettingsOptionPill(
                                                label = cat.label,
                                                selected = prefs.defaultHomeCategory == cat,
                                                onClick = {
                                                    haptics.tick()
                                                    sound.play(TriackSoundEffect.TAB_TICK)
                                                    onIntent(SettingsVaultIntent.SetDefaultHomeCategory(cat))
                                                },
                                            )
                                        }
                                    }
                                }

                                TriackHairlineDivider()

                                // Default Library Layout
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Default Library Layout",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    SlidingSegmentedPillBar(
                                        labels = LibraryLayoutMode.entries.map { it.label },
                                        selectedIndex = prefs.libraryLayoutMode.ordinal,
                                        onSelectIndex = { idx ->
                                            val chosen = LibraryLayoutMode.entries[idx]
                                            if (chosen != prefs.libraryLayoutMode) {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SetLibraryLayoutMode(chosen))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 2. SOUND & HAPTICS STUDIO
                    item(key = "studio_audio_header") {
                        SectionHeaderTitle(
                            text = "Sound & Haptics Studio",
                            icon = Icons.Rounded.GraphicEq,
                        )
                    }

                    item(key = "studio_audio") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                SettingsToggleRow(
                                    title = "Tactile Sound Effects",
                                    subtitle = "Subtle procedural glass ticks, steppers, and completion chimes",
                                    checked = prefs.soundEffectsEnabled,
                                    onCheckedChange = { enabled ->
                                        haptics.tick()
                                        if (!enabled) {
                                            sound.play(TriackSoundEffect.TOGGLE_OFF)
                                        }
                                        onIntent(SettingsVaultIntent.SetSoundEffectsEnabled(enabled))
                                    },
                                )

                                TriackHairlineDivider()

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Sound Character",
                                        style = TriackTypography.CardTitleCompact,
                                        color = palette.textPrimary,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SoundProfile.entries.forEach { profile ->
                                            SettingsOptionPill(
                                                label = profile.label,
                                                selected = prefs.soundProfile == profile,
                                                onClick = {
                                                    haptics.tick()
                                                    onIntent(SettingsVaultIntent.SetSoundProfile(profile))
                                                },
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
                                            text = "Effect Volume",
                                            style = TriackTypography.CardTitleCompact,
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = "${(volumeDraft * 100f).roundToInt()}%",
                                            style = TriackTypography.MonoMeta,
                                            color = palette.accent,
                                        )
                                    }
                                    Slider(
                                        value = volumeDraft,
                                        onValueChange = { volumeDraft = it },
                                        onValueChangeFinished = {
                                            onIntent(SettingsVaultIntent.SetSoundVolume(volumeDraft))
                                            val previewProfile = if (prefs.soundProfile == SoundProfile.SILENT) {
                                                SoundProfile.CRYSTAL
                                            } else {
                                                prefs.soundProfile
                                            }
                                            sound.preview(TriackSoundEffect.STEP, previewProfile, volumeDraft)
                                        },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.accent,
                                            activeTrackColor = palette.accent,
                                            inactiveTrackColor = palette.elevated,
                                        ),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val previewProfile = if (prefs.soundProfile == SoundProfile.SILENT) {
                                        SoundProfile.CRYSTAL
                                    } else {
                                        prefs.soundProfile
                                    }
                                    val previewVol = volumeDraft.coerceAtLeast(0.45f)
                                    LiquidGlassPillButton(
                                        label = "Test Tap",
                                        leadingIcon = Icons.Rounded.MusicNote,
                                        onClick = {
                                            sound.preview(TriackSoundEffect.CLICK, previewProfile, previewVol)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    LiquidGlassPillButton(
                                        label = "Test Chime",
                                        leadingIcon = Icons.Rounded.AutoAwesome,
                                        emphasized = true,
                                        onClick = {
                                            sound.preview(TriackSoundEffect.COMPLETE, previewProfile, previewVol)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                TriackHairlineDivider()

                                SettingsToggleRow(
                                    title = "Haptic Feedback",
                                    subtitle = "Micro-vibrations aligned with steppers and gestures",
                                    checked = prefs.hapticsEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) haptics.confirm()
                                        sound.play(if (enabled) TriackSoundEffect.TOGGLE_ON else TriackSoundEffect.TOGGLE_OFF)
                                        onIntent(SettingsVaultIntent.SetHapticsEnabled(enabled))
                                    },
                                )

                                TriackHairlineDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Restore visual & audio defaults",
                                        style = TriackTypography.NumericMeta,
                                        color = palette.textSecondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LiquidGlassPillButton(
                                        label = "Reset",
                                        leadingIcon = Icons.Rounded.RestartAlt,
                                        onClick = {
                                            haptics.tick()
                                            onIntent(SettingsVaultIntent.ResetCustomizationDefaults)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 3. ACCOUNT & CLOUD SYNC SECTION
                    item(key = "sync_header") {
                        SectionHeaderTitle(
                            text = "Cloud Sync & Backups",
                            icon = Icons.Rounded.CloudDone,
                        )
                    }

                    item(key = "sync_card") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val isGoogleConnected = !prefs.googleAccountEmail.isNullOrBlank()
                                VaultRowHeader(
                                    title = "Google Drive AppData",
                                    connected = isGoogleConnected,
                                )

                                if (isGoogleConnected) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        prefs.googleAccountPhotoUrl?.let { photo ->
                                            AsyncImage(
                                                model = photo,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prefs.googleAccountName ?: prefs.googleAccountEmail.orEmpty(),
                                                style = TriackTypography.CardTitleCompact,
                                                color = palette.textPrimary,
                                            )
                                            Text(
                                                text = prefs.googleAccountEmail.orEmpty(),
                                                style = TriackTypography.NumericMeta,
                                                color = palette.textSecondary,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = palette.success,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    val lastSyncedText = remember(prefs.lastSyncedAtEpochMillis, uiState.syncStatus) {
                                        when (val st = uiState.syncStatus) {
                                            is CloudSyncStatus.Syncing -> "Syncing…"
                                            is CloudSyncStatus.Error -> "Last sync failed: ${st.message}"
                                            is CloudSyncStatus.Synced -> {
                                                val ts = st.lastSyncedAtEpochMillis.takeIf { it > 0L }
                                                    ?: prefs.lastSyncedAtEpochMillis
                                                if (ts != null && ts > 0L) {
                                                    "Last synced ${SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ts))}"
                                                } else {
                                                    "Ready to sync"
                                                }
                                            }
                                            is CloudSyncStatus.LocalOnly -> "Not synced yet"
                                        }
                                    }
                                    Text(
                                        text = lastSyncedText,
                                        style = TriackTypography.NumericMeta,
                                        color = palette.textSecondary,
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        LiquidGlassPillButton(
                                            label = "Sync Now",
                                            emphasized = true,
                                            onClick = {
                                                haptics.confirm()
                                                onIntent(SettingsVaultIntent.SyncNow)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        LiquidGlassPillButton(
                                            label = "Sign Out",
                                            onClick = {
                                                haptics.tick()
                                                onIntent(SettingsVaultIntent.SignOutGoogle)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Sign in on Google's page and return automatically to back up your library, progress, and preferences.",
                                        style = TriackTypography.BodyCompact,
                                        color = palette.textSecondary,
                                    )
                                    LiquidGlassPillButton(
                                        label = "Sign in with Google →",
                                        leadingIcon = Icons.Rounded.Link,
                                        emphasized = true,
                                        onClick = {
                                            haptics.confirm()
                                            onIntent(SettingsVaultIntent.LaunchGoogleSignIn)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    DisclosureToggleRow(
                                        label = if (uiState.configuredGoogleClientId.isEmpty()) {
                                            "Configure Google OAuth Client ID"
                                        } else {
                                            "Custom OAuth Client ID"
                                        },
                                        expanded = expandGoogleClientId || uiState.configuredGoogleClientId.isEmpty(),
                                        onToggle = { expandGoogleClientId = !expandGoogleClientId },
                                    )
                                    AnimatedVisibility(
                                        visible = expandGoogleClientId || uiState.configuredGoogleClientId.isEmpty(),
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically(),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = googleClientIdDraft,
                                                onValueChange = { googleClientIdDraft = it },
                                                label = { Text("Google OAuth Client ID") },
                                                placeholder = { Text("12345-abc.apps.googleusercontent.com") },
                                                singleLine = true,
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            if (googleClientIdDraft != (credentials.googleClientIdOverride ?: uiState.configuredGoogleClientId)) {
                                                VaultSecondaryButton(
                                                    label = "Save Client ID",
                                                    onClick = {
                                                        haptics.confirm()
                                                        onIntent(SettingsVaultIntent.SaveGoogleClientId(googleClientIdDraft))
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                TriackHairlineDivider()

                                SettingsToggleRow(
                                    title = "Include API keys in cloud backup",
                                    subtitle = "Local-only by default. Opt in to transfer keys between devices.",
                                    checked = prefs.includeKeysInCloudSync,
                                    onCheckedChange = { enabled ->
                                        haptics.tick()
                                        sound.play(if (enabled) TriackSoundEffect.TOGGLE_ON else TriackSoundEffect.TOGGLE_OFF)
                                        onIntent(SettingsVaultIntent.ToggleIncludeKeysInSync(enabled))
                                    },
                                )

                                TriackHairlineDivider()

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultSecondaryButton(
                                            label = "Export JSON",
                                            icon = Icons.Rounded.Upload,
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.CLICK)
                                                onIntent(SettingsVaultIntent.RequestExportJson)
                                            },
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultSecondaryButton(
                                            label = "Import JSON",
                                            icon = Icons.Rounded.Download,
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.CLICK)
                                                onIntent(SettingsVaultIntent.RequestImportJson)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. CONNECTED WEBSITES & API VAULT (One-Click OAuth Redirects)
                    item(key = "vault_header") {
                        SectionHeaderTitle(
                            text = "Connected Accounts & API Vault",
                            icon = Icons.Rounded.Lock,
                        )
                    }

                    // AniList (1-click Website OAuth)
                    item(key = "vault_anilist") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val aniConnected = credentials.hasAniListToken
                                VaultRowHeader(
                                    title = "AniList (Anime, Manga & Donghua)",
                                    connected = aniConnected,
                                    guideLabel = "Dev Console",
                                    onOpenGuide = { openCustomTab(context, "https://anilist.co/settings/developer") },
                                )
                                Text(
                                    text = when (val auth = uiState.aniListAuthState) {
                                        is AniListAuthState.Connected ->
                                            "Connected${auth.viewer?.username?.let { " as @$it" } ?: ""} via anilist.co redirect"
                                        is AniListAuthState.Validating -> "Verifying website login…"
                                        is AniListAuthState.Error -> auth.message
                                        is AniListAuthState.Disconnected ->
                                            if (uiState.configuredAniListClientId.isNotEmpty() || aniListClientIdDraft.isNotBlank()) {
                                                "Tap below to log in on AniList.co and bounce straight back into Triack."
                                            } else {
                                                "Enter your free AniList OAuth Client ID once (redirect URI: ${AniListDeepLinkBus.REDIRECT_URI}), then log in with 1 tap."
                                            }
                                    },
                                    style = TriackTypography.BodyCompact,
                                    color = if (uiState.aniListAuthState is AniListAuthState.Error) {
                                        palette.destructive
                                    } else {
                                        palette.textSecondary
                                    },
                                )

                                if (uiState.configuredAniListClientId.isEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedTextField(
                                            value = aniListClientIdDraft,
                                            onValueChange = { aniListClientIdDraft = it },
                                            label = { Text("AniList Client ID") },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f),
                                        )
                                        LiquidGlassIconCircle(
                                            icon = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy redirect URI",
                                            onClick = {
                                                copyToClipboard(context, "AniList Redirect URI", AniListDeepLinkBus.REDIRECT_URI)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Copied ${AniListDeepLinkBus.REDIRECT_URI}")
                                                }
                                            },
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LiquidGlassPillButton(
                                        label = if (aniConnected) "Switch Account on AniList.co →" else "Continue on AniList.co →",
                                        leadingIcon = Icons.Rounded.Link,
                                        emphasized = !aniConnected,
                                        onClick = {
                                            haptics.confirm()
                                            onIntent(SettingsVaultIntent.LaunchAniListOAuth(aniListClientIdDraft))
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (aniConnected) {
                                        DangerPillButton(
                                            label = "Revoke",
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.TOGGLE_OFF)
                                                onIntent(SettingsVaultIntent.DisconnectAniList)
                                            },
                                        )
                                    }
                                }

                                DisclosureToggleRow(
                                    label = "Manual Token / Client ID",
                                    expanded = expandAniListManual,
                                    onToggle = { expandAniListManual = !expandAniListManual },
                                )
                                AnimatedVisibility(
                                    visible = expandAniListManual,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically(),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (uiState.configuredAniListClientId.isNotEmpty()) {
                                            OutlinedTextField(
                                                value = aniListClientIdDraft,
                                                onValueChange = { aniListClientIdDraft = it },
                                                label = { Text("AniList Client ID") },
                                                singleLine = true,
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        OutlinedTextField(
                                            value = aniListTokenDraft,
                                            onValueChange = { aniListTokenDraft = it },
                                            label = { Text("Paste Bearer Token") },
                                            singleLine = true,
                                            visualTransformation = if (showAniListSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                SecretToggleIcon(
                                                    visible = showAniListSecret,
                                                    description = if (showAniListSecret) "Hide token" else "Show token",
                                                    onToggle = { showAniListSecret = !showAniListSecret },
                                                )
                                            },
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        VaultSecondaryButton(
                                            label = "Validate & Store Token",
                                            onClick = {
                                                haptics.confirm()
                                                onIntent(SettingsVaultIntent.ValidateManualAniListToken(aniListTokenDraft))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // TMDB (1-Click Website Login + API Key)
                    item(key = "vault_tmdb") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val tmdbSessionConnected = uiState.tmdbAuthState is TmdbAuthState.Connected
                                val tmdbReady = tmdbSessionConnected || uiState.hasEffectiveTmdbKey
                                VaultRowHeader(
                                    title = "Movies & TV (TMDB)",
                                    connected = tmdbReady,
                                    guideLabel = "Get Key",
                                    onOpenGuide = { openCustomTab(context, "https://www.themoviedb.org/settings/api") },
                                )
                                Text(
                                    text = when (val tmdb = uiState.tmdbAuthState) {
                                        is TmdbAuthState.Connected ->
                                            "Signed in on TheMovieDB.org${tmdb.username?.let { " as @$it" } ?: ""}"
                                        is TmdbAuthState.Authorizing ->
                                            "Complete sign-in on TheMovieDB.org (${TmdbDeepLinkBus.REDIRECT_URI})…"
                                        is TmdbAuthState.Error -> tmdb.message
                                        is TmdbAuthState.Disconnected -> if (uiState.hasEffectiveTmdbKey) {
                                            "API key active. Tap below to approve in browser and bounce right back."
                                        } else {
                                            "Get your free v3 key on TMDB, paste it in 1 tap, then log in straight from the website."
                                        }
                                    },
                                    style = TriackTypography.BodyCompact,
                                    color = if (uiState.tmdbAuthState is TmdbAuthState.Error) {
                                        palette.destructive
                                    } else {
                                        palette.textSecondary
                                    },
                                )

                                if (uiState.hasEffectiveTmdbKey) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidGlassPillButton(
                                            label = if (tmdbSessionConnected) "Reconnect on TheMovieDB.org →" else "Continue on TheMovieDB.org →",
                                            leadingIcon = Icons.Rounded.Link,
                                            emphasized = !tmdbSessionConnected,
                                            onClick = {
                                                haptics.confirm()
                                                onIntent(SettingsVaultIntent.LaunchTmdbWebsiteLogin)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (tmdbSessionConnected) {
                                            DangerPillButton(
                                                label = "Sign Out",
                                                onClick = {
                                                    haptics.tick()
                                                    sound.play(TriackSoundEffect.TOGGLE_OFF)
                                                    onIntent(SettingsVaultIntent.DisconnectTmdbSession)
                                                },
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidGlassPillButton(
                                            label = "Open TMDB Key Page →",
                                            leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                            emphasized = true,
                                            onClick = {
                                                openCustomTab(context, "https://www.themoviedb.org/settings/api")
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        LiquidGlassPillButton(
                                            label = "Paste & Save",
                                            leadingIcon = Icons.Rounded.ContentPaste,
                                            onClick = {
                                                val clip = readClipboardText(context).orEmpty().trim()
                                                if (clip.isEmpty()) {
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Clipboard is empty — copy your key on themoviedb.org first")
                                                    }
                                                } else {
                                                    tmdbDraft = clip
                                                    haptics.confirm()
                                                    onIntent(SettingsVaultIntent.SaveTmdbKey(clip))
                                                }
                                            },
                                        )
                                    }
                                }

                                KeyVerdictBadge(uiState.keyTestVerdicts[VaultKey.TMDB_API_KEY])

                                DisclosureToggleRow(
                                    label = "TMDB API v3 Key & Verify",
                                    expanded = expandTmdbManual || !uiState.hasEffectiveTmdbKey,
                                    onToggle = { expandTmdbManual = !expandTmdbManual },
                                )
                                AnimatedVisibility(
                                    visible = expandTmdbManual || !uiState.hasEffectiveTmdbKey,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically(),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = tmdbDraft,
                                            onValueChange = { tmdbDraft = it },
                                            label = { Text("TMDB API v3 Key") },
                                            singleLine = true,
                                            visualTransformation = if (showTmdbSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                SecretToggleIcon(
                                                    visible = showTmdbSecret,
                                                    description = if (showTmdbSecret) "Hide TMDB key" else "Show TMDB key",
                                                    onToggle = { showTmdbSecret = !showTmdbSecret },
                                                )
                                            },
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                VaultPrimaryButton(
                                                    label = "Save Key",
                                                    onClick = {
                                                        haptics.confirm()
                                                        onIntent(SettingsVaultIntent.SaveTmdbKey(tmdbDraft))
                                                    },
                                                )
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                VaultSecondaryButton(
                                                    label = "Test Key",
                                                    onClick = {
                                                        haptics.tick()
                                                        sound.play(TriackSoundEffect.CLICK)
                                                        onIntent(SettingsVaultIntent.TestTmdbKey(tmdbDraft))
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Metron (Western Comics)
                    item(key = "vault_metron") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VaultRowHeader(
                                    title = "Western Comics (Metron)",
                                    connected = credentials.hasMetronCredentials,
                                    guideLabel = "Create Account",
                                    onOpenGuide = { openCustomTab(context, "https://metron.cloud/accounts/signup/") },
                                )
                                LiquidGlassPillButton(
                                    label = "Open Metron.cloud Sign Up / Account →",
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    onClick = { openCustomTab(context, "https://metron.cloud/accounts/login/") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = metronUserDraft,
                                    onValueChange = { metronUserDraft = it },
                                    label = { Text("Metron Username") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = metronPassDraft,
                                    onValueChange = { metronPassDraft = it },
                                    label = { Text("Metron Password") },
                                    singleLine = true,
                                    visualTransformation = if (showMetronSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        SecretToggleIcon(
                                            visible = showMetronSecret,
                                            description = if (showMetronSecret) "Hide password" else "Show password",
                                            onToggle = { showMetronSecret = !showMetronSecret },
                                        )
                                    },
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                KeyVerdictBadge(uiState.keyTestVerdicts[VaultKey.METRON_USERNAME])
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultPrimaryButton(
                                            label = "Save Login",
                                            onClick = {
                                                haptics.confirm()
                                                onIntent(SettingsVaultIntent.SaveMetronCredentials(metronUserDraft, metronPassDraft))
                                            },
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultSecondaryButton(
                                            label = "Verify",
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.CLICK)
                                                onIntent(SettingsVaultIntent.TestMetronCredentials(metronUserDraft, metronPassDraft))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Enhanced Books Key (Optional)
                    item(key = "vault_books") {
                        TonalPanel(cornerRadius = shapes.heroCorner) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                VaultRowHeader(
                                    title = "Enhanced Books Key (Optional)",
                                    connected = credentials.hasGoogleBooksKey,
                                    guideLabel = "Get Key",
                                    onOpenGuide = {
                                        openCustomTab(context, "https://console.cloud.google.com/apis/library/books.googleapis.com")
                                    },
                                )
                                Text(
                                    text = "Books search and covers work free out of the box; optionally connect Google Books for richer volume metadata.",
                                    style = TriackTypography.BodyCompact,
                                    color = palette.textSecondary,
                                )
                                OutlinedTextField(
                                    value = googleBooksDraft,
                                    onValueChange = { googleBooksDraft = it },
                                    label = { Text("Google Books API Key") },
                                    singleLine = true,
                                    visualTransformation = if (showGoogleBooksSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        SecretToggleIcon(
                                            visible = showGoogleBooksSecret,
                                            description = if (showGoogleBooksSecret) "Hide Google Books key" else "Show Google Books key",
                                            onToggle = { showGoogleBooksSecret = !showGoogleBooksSecret },
                                        )
                                    },
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                KeyVerdictBadge(uiState.keyTestVerdicts[VaultKey.GOOGLE_BOOKS_API_KEY])
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultPrimaryButton(
                                            label = "Save Key",
                                            onClick = {
                                                haptics.confirm()
                                                onIntent(SettingsVaultIntent.SaveGoogleBooksKey(googleBooksDraft))
                                            },
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        VaultSecondaryButton(
                                            label = "Test Key",
                                            onClick = {
                                                haptics.tick()
                                                sound.play(TriackSoundEffect.CLICK)
                                                onIntent(SettingsVaultIntent.TestGoogleBooksKey(googleBooksDraft))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Purge Vault Keys
                    item(key = "vault_purge") {
                        val purgeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .triackPressScale(purgeInteraction)
                                .clip(TriackShapes.PillShape)
                                .background(palette.destructive.copy(alpha = 0.12f))
                                .hairlineBorder(
                                    shape = TriackShapes.PillShape,
                                    color = palette.destructive.copy(alpha = 0.38f),
                                )
                                .clickable(
                                    interactionSource = purgeInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                ) {
                                    haptics.tick()
                                    sound.play(TriackSoundEffect.CLICK)
                                    showPurgeConfirmDialog = true
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.destructive,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Purge All Stored Vault Keys",
                                    style = TriackTypography.ChipLabel,
                                    color = palette.destructive,
                                )
                            }
                        }
                    }
                }

                // Soft top edge fade so scrolled cards dissolve smoothly under the Liquid Glass bar
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(86.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to palette.canvas.copy(alpha = 0.96f),
                                0.62f to palette.canvas.copy(alpha = 0.68f),
                                1f to Color.Transparent,
                            ),
                        ),
                )

                // Floating Liquid Glass Header Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidGlassIconCircle(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        sizeDp = 46.dp,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .triackLiquidGlass(
                                shape = CircleShape,
                                variant = LiquidGlassVariant.CHROME_CAPSULE,
                                elevation = 8.dp,
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = if (focusSection == "customize") "Customize Studio" else "Settings & Vault",
                            style = TriackTypography.CardTitleCompact,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "Glass UI, Tactile Audio, Sync & Website Logins",
                            style = TriackTypography.NumericMeta,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }

    if (showPurgeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeConfirmDialog = false },
            containerColor = palette.elevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = "Erase All Vault Keys?",
                    style = TriackTypography.SectionTitle,
                )
            },
            text = {
                Text(
                    text = "This removes all saved API keys and website login sessions from encrypted device storage.",
                    style = TriackTypography.Body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPurgeConfirmDialog = false
                        haptics.reject()
                        sound.play(TriackSoundEffect.REJECT)
                        onIntent(SettingsVaultIntent.ClearVaultKeys)
                    },
                ) {
                    Text(
                        text = "Erase Keys",
                        style = TriackTypography.ButtonLabel,
                        color = palette.destructive,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeConfirmDialog = false }) {
                    Text(
                        text = "Cancel",
                        style = TriackTypography.ButtonLabel,
                        color = palette.textPrimary,
                    )
                }
            },
        )
    }
}

@Composable
private fun SectionHeaderTitle(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val palette = TriackThemeTokens.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = TriackTypography.SectionTitle,
            color = palette.textPrimary,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = TriackTypography.CardTitleCompact,
                color = palette.textPrimary,
            )
            Text(
                text = subtitle,
                style = TriackTypography.NumericMeta,
                color = palette.textSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.elevated,
                uncheckedBorderColor = palette.border,
            ),
        )
    }
}

@Composable
private fun DisclosureToggleRow(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val sound = LocalTriackSound.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TriackShapes.ControlShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    sound.play(TriackSoundEffect.CLICK)
                    onToggle()
                },
            )
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = TriackTypography.NumericMeta,
            color = palette.textSecondary,
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingsOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = palette.accent)
            .clip(TriackShapes.PillShape)
            .background(if (selected) palette.activePillBg else palette.elevated)
            .hairlineBorder(
                shape = TriackShapes.PillShape,
                color = if (selected) palette.activePillBg else palette.border,
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 13.dp, vertical = 8.dp),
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

@Composable
private fun DangerPillButton(
    label: String,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = palette.destructive)
            .clip(TriackShapes.PillShape)
            .background(palette.destructive.copy(alpha = 0.14f))
            .hairlineBorder(
                shape = TriackShapes.PillShape,
                color = palette.destructive.copy(alpha = 0.45f),
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TriackTypography.ChipLabel,
            color = palette.destructive,
        )
    }
}

@Composable
private fun KeyVerdictBadge(verdict: KeyVerificationState?) {
    if (verdict == null) return
    val palette = TriackThemeTokens.palette
    val (text, color) = when (verdict) {
        is KeyVerificationState.Testing -> "Testing connection…" to palette.textSecondary
        is KeyVerificationState.Verified -> verdict.message to palette.success
        is KeyVerificationState.Failed -> verdict.message to palette.destructive
    }
    Text(
        text = text,
        style = TriackTypography.NumericMeta,
        color = color,
    )
}

@Composable
private fun SecretToggleIcon(
    visible: Boolean,
    description: String,
    onToggle: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = description,
            tint = palette.textSecondary,
        )
    }
}

@Composable
private fun VaultRowHeader(
    title: String,
    connected: Boolean,
    guideLabel: String? = null,
    onOpenGuide: (() -> Unit)? = null,
) {
    val palette = TriackThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TriackTypography.CardTitleCompact,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (guideLabel != null && onOpenGuide != null) {
                Row(
                    modifier = Modifier
                        .triackFocusRing(shape = TriackShapes.PillShape)
                        .clip(TriackShapes.PillShape)
                        .clickable(role = Role.Button, onClick = onOpenGuide)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = guideLabel,
                        style = TriackTypography.NumericMeta,
                        color = palette.accent,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (connected) palette.success else palette.textTertiary),
            )
            Text(
                text = if (connected) "Connected" else "Not Set",
                style = TriackTypography.NumericMeta,
                color = if (connected) palette.success else palette.textSecondary,
            )
        }
    }
}

@Composable
private fun VaultPrimaryButton(
    label: String,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = TriackShapes.PillShape, ringColor = palette.accent)
            .clip(TriackShapes.PillShape)
            .background(palette.activePillBg)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TriackTypography.ButtonLabel,
            color = palette.activePillContent,
        )
    }
}

@Composable
private fun VaultSecondaryButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .triackPressScale(interaction)
            .triackFocusRing(shape = TriackShapes.PillShape)
            .clip(TriackShapes.PillShape)
            .background(palette.elevated)
            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = TriackTypography.ChipLabel,
            color = palette.textPrimary,
        )
    }
}

private fun openCustomTab(context: Context, url: String) {
    runCatching {
        val colorParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(0xFF0A0A0A.toInt())
            .setNavigationBarColor(0xFF0A0A0A.toInt())
            .build()
        CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorParams)
            .setShowTitle(true)
            .build()
            .launchUrl(context, Uri.parse(url))
    }.onFailure {
        runCatching {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
    val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()
}
