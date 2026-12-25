package com.triack.app.presentation.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.triack.app.core.designsystem.components.SlidingSegmentedPillBar
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.model.HomeDiscoveryCategory
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.LibraryLayoutMode
import com.triack.app.domain.security.VaultKey
import com.triack.app.domain.sync.CloudSyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsVaultRoute(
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
        onNavigateBack = onNavigateBack,
        onIntent = viewModel::onIntent,
    )
}

@Composable
fun SettingsVaultScreen(
    uiState: SettingsVaultUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onIntent: (SettingsVaultIntent) -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val haptics = LocalTriackHaptics.current
    val uriHandler = LocalUriHandler.current
    val credentials = uiState.credentials
    val prefs = uiState.preferences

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
    var aniListClientIdDraft by rememberSaveable(credentials.aniListClientId) {
        mutableStateOf(credentials.aniListClientId.orEmpty())
    }
    var googleClientIdDraft by rememberSaveable(credentials.googleClientIdOverride, uiState.configuredGoogleClientId) {
        mutableStateOf(credentials.googleClientIdOverride ?: uiState.configuredGoogleClientId)
    }
    var aniListTokenDraft by rememberSaveable { mutableStateOf("") }

    var showTmdbSecret by rememberSaveable { mutableStateOf(false) }
    var showGoogleBooksSecret by rememberSaveable { mutableStateOf(false) }
    var showAniListSecret by rememberSaveable { mutableStateOf(false) }
    var showMetronSecret by rememberSaveable { mutableStateOf(false) }
    var showPurgeConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.textPrimary,
        unfocusedBorderColor = palette.border,
        focusedLabelColor = palette.textPrimary,
        unfocusedLabelColor = palette.textSecondary,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    Scaffold(
        containerColor = palette.canvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 28.dp)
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape) {
                        haptics.tick()
                        onNavigateBack()
                        true
                    } else {
                        false
                    }
                }
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .triackPressScale(backInteraction)
                        .triackFocusRing(shape = CircleShape)
                        .clip(CircleShape)
                        .background(palette.card)
                        .hairlineBorder(shape = CircleShape, color = palette.border)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = "Back",
                            onClick = onNavigateBack,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Settings",
                        style = TriackTypography.HeroTitle,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "Preferences, Cloud Sync & Encrypted Vault",
                        style = TriackTypography.BodyCompact,
                        color = palette.textSecondary,
                    )
                }
            }

            // PREFERENCES SECTION
            SectionHeaderTitle(text = "Preferences")
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Theme",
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
                                        onIntent(SettingsVaultIntent.SetDefaultHomeCategory(entries[prev]))
                                    },
                                    onNext = {
                                        val entries = HomeDiscoveryCategory.entries
                                        val next = (prefs.defaultHomeCategory.ordinal + 1) % entries.size
                                        haptics.tick()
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
                                        onIntent(SettingsVaultIntent.SetDefaultHomeCategory(cat))
                                    },
                                )
                            }
                        }
                    }

                    TriackHairlineDivider()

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

            // ACCOUNT & SYNC SECTION
            SectionHeaderTitle(text = "Account & Sync")
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                            Box(modifier = Modifier.weight(1f)) {
                                VaultPrimaryButton(
                                    label = "Sync Now",
                                    onClick = {
                                        haptics.confirm()
                                        onIntent(SettingsVaultIntent.SyncNow)
                                    },
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                VaultSecondaryButton(
                                    label = "Sign Out",
                                    onClick = {
                                        haptics.tick()
                                        onIntent(SettingsVaultIntent.SignOutGoogle)
                                    },
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Sign in with Google to back up your library and progress to your private Drive AppData folder.",
                            style = TriackTypography.BodyCompact,
                            color = palette.textSecondary,
                        )
                        OutlinedTextField(
                            value = googleClientIdDraft,
                            onValueChange = { googleClientIdDraft = it },
                            label = { Text("Google OAuth Client ID (Optional)") },
                            placeholder = { Text("12345-abc.apps.googleusercontent.com") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (googleClientIdDraft != (credentials.googleClientIdOverride ?: uiState.configuredGoogleClientId)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    VaultSecondaryButton(
                                        label = "Save Client ID",
                                        onClick = {
                                            haptics.confirm()
                                            onIntent(SettingsVaultIntent.SaveGoogleClientId(googleClientIdDraft))
                                        },
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                VaultPrimaryButton(
                                    label = "Sign in with Google",
                                    onClick = {
                                        haptics.confirm()
                                        onIntent(SettingsVaultIntent.LaunchGoogleSignIn)
                                    },
                                )
                            }
                        }
                    }

                    TriackHairlineDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Include my API keys in encrypted Google Drive backup",
                                style = TriackTypography.CardTitleCompact,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "Kept local-only by default. Opt in to transfer keys across devices.",
                                style = TriackTypography.NumericMeta,
                                color = palette.textSecondary,
                            )
                        }
                        Switch(
                            checked = prefs.includeKeysInCloudSync,
                            onCheckedChange = { enabled ->
                                haptics.tick()
                                onIntent(SettingsVaultIntent.ToggleIncludeKeysInSync(enabled))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.accent,
                                uncheckedThumbColor = palette.textSecondary,
                                uncheckedTrackColor = palette.elevated,
                                uncheckedBorderColor = palette.border,
                            ),
                        )
                    }

                    TriackHairlineDivider()

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            VaultSecondaryButton(
                                label = "Export JSON",
                                icon = Icons.Rounded.Upload,
                                onClick = {
                                    haptics.tick()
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
                                    onIntent(SettingsVaultIntent.RequestImportJson)
                                },
                            )
                        }
                    }
                }
            }

            // API KEYS / VAULT SECTION
            SectionHeaderTitle(text = "API Keys & Vault (AES-256-GCM)")

            // TMDB
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(
                        title = "Movies & TV Key (TMDB)",
                        connected = credentials.hasTmdbKey,
                        guideLabel = "Get Free Key",
                        onOpenGuide = { uriHandler.openUri("https://www.themoviedb.org/settings/api") },
                    )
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
                    KeyVerdictBadge(uiState.keyTestVerdicts[VaultKey.TMDB_API_KEY])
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
                                    onIntent(SettingsVaultIntent.TestTmdbKey(tmdbDraft))
                                },
                            )
                        }
                    }
                }
            }

            // Metron
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(
                        title = "Comics Credentials (Metron)",
                        connected = credentials.hasMetronCredentials,
                        guideLabel = "Free Account",
                        onOpenGuide = { uriHandler.openUri("https://metron.cloud/accounts/signup/") },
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
                                label = "Test Key",
                                onClick = {
                                    haptics.tick()
                                    onIntent(SettingsVaultIntent.TestMetronCredentials(metronUserDraft, metronPassDraft))
                                },
                            )
                        }
                    }
                }
            }

            // Google Books (Optional)
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(
                        title = "Enhanced Books Key (Optional)",
                        connected = credentials.hasGoogleBooksKey,
                        guideLabel = "Get Key",
                        onOpenGuide = {
                            uriHandler.openUri("https://console.cloud.google.com/apis/library/books.googleapis.com")
                        },
                    )
                    Text(
                        text = "Books search and covers work free without any key; add Google Books for expanded volume metadata.",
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
                                    onIntent(SettingsVaultIntent.TestGoogleBooksKey(googleBooksDraft))
                                },
                            )
                        }
                    }
                }
            }

            // AniList
            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(
                        title = "Anime & Manga Account (Optional)",
                        connected = credentials.hasAniListToken,
                        guideLabel = "Dev Console",
                        onOpenGuide = { uriHandler.openUri("https://anilist.co/settings/developer") },
                    )
                    Text(
                        text = when (val auth = uiState.aniListAuthState) {
                            is AniListAuthState.Connected ->
                                "Linked${auth.viewer?.username?.let { " as $it" } ?: ""}"
                            is AniListAuthState.Validating -> "Verifying session token…"
                            is AniListAuthState.Error -> auth.message
                            is AniListAuthState.Disconnected -> "Callback URI: triack://auth/anilist"
                        },
                        style = TriackTypography.BodyCompact,
                        color = if (uiState.aniListAuthState is AniListAuthState.Error) {
                            palette.destructive
                        } else {
                            palette.textSecondary
                        },
                    )
                    OutlinedTextField(
                        value = aniListClientIdDraft,
                        onValueChange = { aniListClientIdDraft = it },
                        label = { Text("OAuth Client ID") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            VaultPrimaryButton(
                                label = "OAuth Browser",
                                onClick = {
                                    haptics.confirm()
                                    onIntent(SettingsVaultIntent.LaunchAniListOAuth(aniListClientIdDraft))
                                },
                            )
                        }
                        if (credentials.hasAniListToken) {
                            val revokeInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(revokeInteraction)
                                    .clip(TriackShapes.PillShape)
                                    .background(palette.destructive.copy(alpha = 0.14f))
                                    .hairlineBorder(
                                        shape = TriackShapes.PillShape,
                                        color = palette.destructive.copy(alpha = 0.45f),
                                    )
                                    .clickable(
                                        interactionSource = revokeInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                    ) {
                                        haptics.tick()
                                        onIntent(SettingsVaultIntent.DisconnectAniList)
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Revoke",
                                    style = TriackTypography.ChipLabel,
                                    color = palette.destructive,
                                )
                            }
                        }
                    }

                    TriackHairlineDivider()

                    OutlinedTextField(
                        value = aniListTokenDraft,
                        onValueChange = { aniListTokenDraft = it },
                        label = { Text("Or Paste Bearer Token") },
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

            // Purge Vault Keys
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

            Spacer(modifier = Modifier.height(36.dp))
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
                    text = "This removes all saved API keys and tokens from encrypted device storage.",
                    style = TriackTypography.Body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPurgeConfirmDialog = false
                        haptics.reject()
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
private fun SectionHeaderTitle(text: String) {
    val palette = TriackThemeTokens.palette
    Text(
        text = text,
        style = TriackTypography.SectionTitle,
        color = palette.textPrimary,
        modifier = Modifier.padding(top = 4.dp),
    )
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
            .triackFocusRing(shape = TriackShapes.PillShape)
            .clip(TriackShapes.PillShape)
            .background(if (selected) palette.activePillBg else palette.elevated)
            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
private fun KeyVerdictBadge(verdict: KeyVerificationState?) {
    if (verdict == null) return
    val palette = TriackThemeTokens.palette
    val (text, color) = when (verdict) {
        is KeyVerificationState.Testing -> "Testing key…" to palette.textSecondary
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
            .triackFocusRing(shape = TriackShapes.PillShape)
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
