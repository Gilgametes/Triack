package com.triack.app.presentation.search.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.TriackHairlineDivider
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.AniListAuthState
import com.triack.app.domain.security.ApiCredentialsSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiVaultBottomSheet(
    credentials: ApiCredentialsSnapshot,
    aniListAuthState: AniListAuthState,
    onDismiss: () -> Unit,
    onSaveTmdbKey: (String) -> Unit,
    onSaveMetronCredentials: (String, String) -> Unit,
    onLaunchAniListOAuth: (clientId: String) -> Unit,
    onValidateManualToken: (token: String) -> Unit,
    onDisconnectAniList: () -> Unit,
    onClearVault: () -> Unit,
) {
    val haptics = LocalTriackHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var tmdbDraft by rememberSaveable(credentials.tmdbApiKey) {
        mutableStateOf(credentials.tmdbApiKey.orEmpty())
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
    var showAniListSecret by rememberSaveable { mutableStateOf(false) }
    var showMetronSecret by rememberSaveable { mutableStateOf(false) }
    var showPurgeConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TriackColors.ChampagneAmber,
        unfocusedBorderColor = TriackColors.Hairline,
        focusedLabelColor = TriackColors.SilverMist,
        unfocusedLabelColor = TriackColors.SubtleGraphite,
        focusedTextColor = TriackColors.ObsidianPearl,
        unfocusedTextColor = TriackColors.ObsidianPearl,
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = TriackColors.ChampagneAmber,
                    modifier = Modifier.size(18.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "API Key Vault",
                        style = TriackTypography.SectionTitle,
                    )
                    Text(
                        text = "Encrypted with Android Keystore (AES-256-GCM)",
                        style = TriackTypography.BodyCompact,
                    )
                }
            }

            TonalPanel(
                cornerRadius = TriackShapes.CardCorner,
                containerColor = TriackColors.SurfaceLowest,
                borderColor = TriackColors.Hairline,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultSectionHeader(title = "TMDB (Cinema & TV)", connected = credentials.hasTmdbKey)
                    OutlinedTextField(
                        value = tmdbDraft,
                        onValueChange = { tmdbDraft = it },
                        label = { Text("TMDB API v3 Key") },
                        singleLine = true,
                        visualTransformation = if (showTmdbSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            SecretToggleIconButton(
                                visible = showTmdbSecret,
                                contentDescription = if (showTmdbSecret) "Hide TMDB key" else "Show TMDB key",
                                onToggle = { showTmdbSecret = !showTmdbSecret },
                            )
                        },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    VaultPrimaryActionButton(
                        label = "Save TMDB Key",
                        onClick = {
                            haptics.confirm()
                            onSaveTmdbKey(tmdbDraft)
                        },
                    )
                }
            }

            TonalPanel(
                cornerRadius = TriackShapes.CardCorner,
                containerColor = TriackColors.SurfaceLowest,
                borderColor = TriackColors.Hairline,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultSectionHeader(
                        title = "AniList OAuth (Anime & Manga)",
                        connected = credentials.hasAniListToken,
                    )
                    Text(
                        text = when (aniListAuthState) {
                            is AniListAuthState.Connected ->
                                "Authenticated${aniListAuthState.viewer?.username?.let { " as $it" } ?: ""}"
                            is AniListAuthState.Validating -> "Verifying AniList token…"
                            is AniListAuthState.Error -> aniListAuthState.message
                            is AniListAuthState.Disconnected -> "Callback URI: triack://auth/anilist (Public search works without token)"
                        },
                        style = TriackTypography.BodyCompact,
                        color = if (aniListAuthState is AniListAuthState.Error) {
                            TriackColors.CrimsonRuby
                        } else {
                            TriackColors.MutedTitanium
                        },
                    )
                    OutlinedTextField(
                        value = aniListClientIdDraft,
                        onValueChange = { aniListClientIdDraft = it },
                        label = { Text("AniList OAuth Client ID") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            VaultPrimaryActionButton(
                                label = "OAuth Browser",
                                onClick = {
                                    haptics.confirm()
                                    onLaunchAniListOAuth(aniListClientIdDraft)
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
                                        onDisconnectAniList()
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

                    TriackHairlineDivider(color = TriackColors.HairlineSubtle)

                    OutlinedTextField(
                        value = aniListTokenDraft,
                        onValueChange = { aniListTokenDraft = it },
                        label = { Text("Or Paste Bearer Token") },
                        singleLine = true,
                        visualTransformation = if (showAniListSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            SecretToggleIconButton(
                                visible = showAniListSecret,
                                contentDescription = if (showAniListSecret) "Hide AniList token" else "Show AniList token",
                                onToggle = { showAniListSecret = !showAniListSecret },
                            )
                        },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    VaultSecondaryActionButton(
                        label = "Validate & Store Token",
                        onClick = {
                            haptics.confirm()
                            onValidateManualToken(aniListTokenDraft)
                        },
                    )
                }
            }

            TonalPanel(
                cornerRadius = TriackShapes.CardCorner,
                containerColor = TriackColors.SurfaceLowest,
                borderColor = TriackColors.Hairline,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultSectionHeader(title = "Metron (Western Comics)", connected = credentials.hasMetronCredentials)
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
                            SecretToggleIconButton(
                                visible = showMetronSecret,
                                contentDescription = if (showMetronSecret) "Hide Metron password" else "Show Metron password",
                                onToggle = { showMetronSecret = !showMetronSecret },
                            )
                        },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    VaultSecondaryActionButton(
                        label = "Save Metron Credentials",
                        onClick = {
                            haptics.confirm()
                            onSaveMetronCredentials(metronUserDraft, metronPassDraft)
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
                Text(
                    text = "Purge All Stored Vault Keys",
                    style = TriackTypography.ChipLabel,
                    color = TriackColors.CrimsonRuby,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showPurgeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeConfirmDialog = false },
            containerColor = TriackColors.InteractiveCard,
            titleContentColor = TriackColors.ObsidianPearl,
            textContentColor = TriackColors.MutedTitanium,
            title = {
                Text(
                    text = "Erase All Vault Keys?",
                    style = TriackTypography.SectionTitle,
                )
            },
            text = {
                Text(
                    text = "This removes your TMDB API key, AniList session token, and Metron credentials from device storage.",
                    style = TriackTypography.Body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPurgeConfirmDialog = false
                        haptics.reject()
                        onClearVault()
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
                        color = TriackColors.ObsidianPearl,
                    )
                }
            },
        )
    }
}

@Composable
private fun SecretToggleIconButton(
    visible: Boolean,
    contentDescription: String,
    onToggle: () -> Unit,
) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = contentDescription,
            tint = TriackColors.MutedTitanium,
        )
    }
}

@Composable
private fun VaultSectionHeader(
    title: String,
    connected: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TriackTypography.CardTitleCompact,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (connected) TriackColors.JadeMint else TriackColors.SubtleGraphite),
            )
            Text(
                text = if (connected) "Stored" else "Optional",
                style = TriackTypography.NumericMeta,
                color = if (connected) TriackColors.JadeMint else TriackColors.MutedTitanium,
            )
        }
    }
}

@Composable
private fun VaultPrimaryActionButton(
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .clip(TriackShapes.PillShape)
            .background(TriackColors.ActionIvory)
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
            color = TriackColors.VoidCanvas,
        )
    }
}

@Composable
private fun VaultSecondaryActionButton(
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .triackPressScale(interaction)
            .clip(TriackShapes.PillShape)
            .background(TriackColors.InteractiveCard)
            .hairlineBorder(shape = TriackShapes.PillShape, color = TriackColors.Hairline)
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
            color = TriackColors.ObsidianPearl,
        )
    }
}
