package com.triack.app.presentation.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.triack.app.core.designsystem.components.BottomNavFadeOverlay
import com.triack.app.core.designsystem.components.FloatingGlassNavigationPill
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.presentation.dashboard.DashboardRoute
import com.triack.app.presentation.detail.MediaDetailRoute
import com.triack.app.presentation.detail.MediaDetailViewModel
import com.triack.app.presentation.home.HomeRoute
import com.triack.app.presentation.library.LibraryRoute
import com.triack.app.presentation.search.SearchRoute
import com.triack.app.presentation.settings.SettingsVaultRoute

private enum class TopLevelTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LIBRARY("library", "Library", Icons.Rounded.Bookmarks),
    SEARCH("search", "Search", Icons.Rounded.Search),
    PROFILE("profile", "Profile", Icons.Rounded.Person),
}

private const val ROUTE_DETAIL_PATTERN = "detail/{${MediaDetailViewModel.ARG_MEDIA_ID}}"
private const val ROUTE_SETTINGS_VAULT = "settings/vault"

@Composable
fun TriackNavRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val haptics = LocalTriackHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val palette = TriackThemeTokens.palette

    val showFloatingNav = currentRoute == TopLevelTab.HOME.route ||
        currentRoute == TopLevelTab.LIBRARY.route ||
        currentRoute == TopLevelTab.SEARCH.route ||
        currentRoute == TopLevelTab.PROFILE.route

    SharedTransitionLayout(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = TopLevelTab.LIBRARY.route,
                    enterTransition = {
                        if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(TriackMotion.smoothSettleSpring()) +
                                scaleIn(initialScale = 0.98f, animationSpec = TriackMotion.smoothSettleSpring())
                        }
                    },
                    exitTransition = {
                        if (reducedMotion) {
                            ExitTransition.None
                        } else {
                            fadeOut(TriackMotion.snapSpring())
                        }
                    },
                    popEnterTransition = {
                        if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(TriackMotion.smoothSettleSpring())
                        }
                    },
                    popExitTransition = {
                        if (reducedMotion) {
                            ExitTransition.None
                        } else {
                            fadeOut(TriackMotion.snapSpring()) +
                                scaleOut(targetScale = 0.98f, animationSpec = TriackMotion.snapSpring())
                        }
                    },
                ) {
                    composable(TopLevelTab.HOME.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            HomeRoute(
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
                                },
                                onOpenSearch = {
                                    navController.navigate(TopLevelTab.SEARCH.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenLibrary = {
                                    navController.navigate(TopLevelTab.LIBRARY.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    }

                    composable(TopLevelTab.LIBRARY.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            LibraryRoute(
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
                                },
                                onOpenSearch = {
                                    navController.navigate(TopLevelTab.SEARCH.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    }

                    composable(TopLevelTab.SEARCH.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            SearchRoute(
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
                                },
                                onOpenVaultSettings = {
                                    navController.navigate(ROUTE_SETTINGS_VAULT)
                                },
                            )
                        }
                    }

                    composable(TopLevelTab.PROFILE.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            DashboardRoute(
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS_VAULT)
                                },
                            )
                        }
                    }

                    composable(ROUTE_SETTINGS_VAULT) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            SettingsVaultRoute(
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(
                        route = ROUTE_DETAIL_PATTERN,
                        arguments = listOf(
                            navArgument(MediaDetailViewModel.ARG_MEDIA_ID) {
                                type = NavType.StringType
                            },
                        ),
                    ) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            MediaDetailRoute(
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }
                }

                if (showFloatingNav) {
                    BottomNavFadeOverlay(
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                AnimatedVisibility(
                    visible = showFloatingNav,
                    enter = if (reducedMotion) {
                        EnterTransition.None
                    } else {
                        slideInVertically(
                            animationSpec = TriackMotion.tactileSpring(),
                            initialOffsetY = { it },
                        ) + fadeIn(TriackMotion.smoothSettleSpring())
                    },
                    exit = if (reducedMotion) {
                        ExitTransition.None
                    } else {
                        slideOutVertically(
                            animationSpec = TriackMotion.snapSpring(),
                            targetOffsetY = { it },
                        ) + fadeOut(TriackMotion.snapSpring())
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    FloatingGlassNavigationPill(
                        modifier = Modifier.selectableGroup(),
                    ) {
                        TopLevelTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val interaction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .triackPressScale(interactionSource = interaction)
                                    .clip(TriackShapes.PillShape)
                                    .background(
                                        if (selected) palette.activePillBg
                                        else Color.Transparent,
                                    )
                                    .selectable(
                                        selected = selected,
                                        interactionSource = interaction,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                    ) {
                                        if (!selected) {
                                            haptics.tick()
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) palette.activePillContent else palette.textSecondary,
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = tab.label,
                                    style = TriackTypography.ChipLabel.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) palette.activePillContent else palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
