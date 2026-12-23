package com.triack.app.presentation.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.components.EditorialPosterPlate
import com.triack.app.core.designsystem.components.TonalPanel
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.domain.model.MediaNormalizer
import com.triack.app.presentation.library.LibraryViewModel

@Composable
fun HomeRoute(
    onOpenMediaDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
    libraryViewModel: LibraryViewModel = hiltViewModel(),
) {
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val palette = TriackThemeTokens.palette

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item(key = "home_header", contentType = "home_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Home",
                    style = TriackTypography.HeroTitle,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Continue tracking or explore new titles",
                    style = TriackTypography.BodyCompact,
                    color = palette.textSecondary,
                )
            }
        }

        if (libraryState.upNextItems.isNotEmpty()) {
            item(key = "home_active_shelf", contentType = "active_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Jump Back In",
                            style = TriackTypography.SectionTitle,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "View All",
                            style = TriackTypography.ChipLabel,
                            color = palette.textSecondary,
                            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenLibrary),
                        )
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = libraryState.upNextItems,
                            key = { "home_up_${it.media.id}" },
                            contentType = { "home_poster" },
                        ) { bundle ->
                            val interaction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .triackPressScale(interaction)
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = LocalIndication.current,
                                        role = Role.Button,
                                    ) {
                                        onOpenMediaDetail(bundle.media.id)
                                    },
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EditorialPosterPlate(
                                    title = bundle.media.title,
                                    mediaType = bundle.media.mediaType,
                                    posterUrl = bundle.media.posterUrl,
                                    releaseYear = bundle.media.releaseYear,
                                    creatorOrStudio = MediaNormalizer.sanitizeCreator(bundle.media.creatorOrStudio),
                                    progressFraction = bundle.progressFraction,
                                    progressColor = palette.accent,
                                    cornerRadius = TriackShapes.PosterCorner,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f),
                                )
                                Text(
                                    text = bundle.media.title,
                                    style = TriackTypography.CardTitleCompact,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "home_explore_card", contentType = "explore_cta") {
            TonalPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                cornerRadius = TriackShapes.HeroCorner,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Search across movies, TV, anime, manga, comics, and books",
                        style = TriackTypography.Body,
                        color = palette.textPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val searchInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .triackPressScale(searchInteraction)
                                .clip(TriackShapes.PillShape)
                                .background(palette.activePillBg)
                                .clickable(
                                    interactionSource = searchInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = onOpenSearch,
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Open Search",
                                style = TriackTypography.ButtonLabel,
                                color = palette.activePillContent,
                            )
                        }
                        val libInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .triackPressScale(libInteraction)
                                .clip(TriackShapes.PillShape)
                                .background(palette.elevated)
                                .hairlineBorder(shape = TriackShapes.PillShape, color = palette.border)
                                .clickable(
                                    interactionSource = libInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = onOpenLibrary,
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Open Library",
                                style = TriackTypography.ChipLabel,
                                color = palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
