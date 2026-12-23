package com.triack.app.presentation.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.AniListAuthState

@Composable
fun SettingsVaultRoute(
    onNavigateBack: () -> Unit,
    viewModel: SettingsVaultViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsVaultEffect.LaunchAniListCustomTabs ->
                    viewModel.launchCustomTabsAuth(context, effect.clientId)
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
    val credentials = uiState.credentials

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
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .triackPressScale(backInteraction)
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
                        text = "Settings & Vault",
                        style = TriackTypography.HeroTitle,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "Device-encrypted BYOK credentials (AES-256-GCM)",
                        style = TriackTypography.BodyCompact,
                        color = palette.textSecondary,
                    )
                }
            }

            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(title = "Movies & TV Key", connected = credentials.hasTmdbKey)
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
                    VaultPrimaryButton(
                        label = "Save Movies & TV Key",
                        onClick = {
                            haptics.confirm()
                            onIntent(SettingsVaultIntent.SaveTmdbKey(tmdbDraft))
                        },
                    )
                }
            }

            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(title = "Comics Credentials", connected = credentials.hasMetronCredentials)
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
                    VaultSecondaryButton(
                        label = "Save Comics Credentials",
                        onClick = {
                            haptics.confirm()
                            onIntent(SettingsVaultIntent.SaveMetronCredentials(metronUserDraft, metronPassDraft))
                        },
                    )
                }
            }

            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(title = "Enhanced Books Key (Optional)", connected = credentials.hasGoogleBooksKey)
                    Text(
                        text = "Books search and covers work out of the box with no key; add a Google Books key for expanded volume descriptions and metadata.",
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
                    VaultSecondaryButton(
                        label = "Save Books Key",
                        onClick = {
                            haptics.confirm()
                            onIntent(SettingsVaultIntent.SaveGoogleBooksKey(googleBooksDraft))
                        },
                    )
                }
            }

            TonalPanel(cornerRadius = TriackShapes.HeroCorner) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultRowHeader(title = "Anime & Manga Account", connected = credentials.hasAniListToken)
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
                            TriackColors.CrimsonRuby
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
                                    .background(TriackColors.CrimsonRuby.copy(alpha = 0.14f))
                                    .hairlineBorder(
                                        shape = TriackShapes.PillShape,
                                        color = TriackColors.CrimsonRuby.copy(alpha = 0.45f),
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
                                    color = TriackColors.CrimsonRuby,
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

            val purgeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .triackPressScale(purgeInteraction)
                    .clip(TriackShapes.PillShape)
                    .background(TriackColors.CrimsonRuby.copy(alpha = 0.12f))
                    .hairlineBorder(
                        shape = TriackShapes.PillShape,
                        color = TriackColors.CrimsonRuby.copy(alpha = 0.38f),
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
                        tint = TriackColors.CrimsonRuby,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "Purge All Stored Vault Keys",
                        style = TriackTypography.ChipLabel,
                        color = TriackColors.CrimsonRuby,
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
                        color = TriackColors.CrimsonRuby,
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
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (connected) TriackColors.JadeMint else palette.textTertiary),
            )
            Text(
                text = if (connected) "Connected" else "Not Set",
                style = TriackTypography.NumericMeta,
                color = if (connected) TriackColors.JadeMint else palette.textSecondary,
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
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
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
    onClick: () -> Unit,
) {
    val palette = TriackThemeTokens.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .clip(TriackShapes.PillShape)
            .background(palette.elevated)
            .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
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
            style = TriackTypography.ChipLabel,
            color = palette.textPrimary,
        )
    }
}
