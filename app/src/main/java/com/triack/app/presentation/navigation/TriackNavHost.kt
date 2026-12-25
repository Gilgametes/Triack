package com.triack.app.presentation.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.triack.app.core.designsystem.components.BottomNavFadeOverlay
import com.triack.app.core.designsystem.components.FloatingGlassNavigationPill
import com.triack.app.core.designsystem.components.hairlineBorder
import com.triack.app.core.designsystem.theme.LocalAnimatedVisibilityScope
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.LocalSharedTransitionScope
import com.triack.app.core.designsystem.theme.LocalTriackHaptics
import com.triack.app.core.designsystem.theme.TriackMotion
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.core.designsystem.theme.triackDirectionalKeys
import com.triack.app.core.designsystem.theme.triackFocusRing
import com.triack.app.core.designsystem.theme.triackPressScale
import com.triack.app.presentation.dashboard.DashboardRoute
import com.triack.app.presentation.detail.MediaDetailRoute
import com.triack.app.presentation.detail.MediaDetailViewModel
import com.triack.app.presentation.home.HomeRoute
import com.triack.app.presentation.library.LibraryRoute
import com.triack.app.presentation.search.SearchRoute
import com.triack.app.presentation.settings.SettingsVaultRoute

enum class TriackDockTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LIBRARY("library", "Library", Icons.Rounded.Bookmarks),
    SEARCH("search", "Search", Icons.Rounded.Search),
    PROFILE("profile", "Profile", Icons.Rounded.Person),
    ;

    companion object {
        fun fromRoute(route: String?): TriackDockTab? = entries.firstOrNull { it.route == route }
    }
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
    var libraryAddTrigger by remember { mutableIntStateOf(0) }

    val activeDockTab = TriackDockTab.fromRoute(currentRoute)
    val showFloatingNav = activeDockTab != null

    fun navigateToTab(tab: TriackDockTab) {
        if (currentRoute != tab.route) {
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

    SharedTransitionLayout(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = TriackDockTab.HOME.route,
                    enterTransition = {
                        if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            val fromIdx = TriackDockTab.fromRoute(initialState.destination.route)?.ordinal
                            val toIdx = TriackDockTab.fromRoute(targetState.destination.route)?.ordinal
                            when {
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) 1 else -1
                                    slideInHorizontally(TriackMotion.smoothSettleSpring()) { (it * 0.14f * dir).toInt() } +
                                        fadeIn(TriackMotion.smoothSettleSpring())
                                }
                                targetState.destination.route == ROUTE_SETTINGS_VAULT -> {
                                    slideInHorizontally(TriackMotion.smoothSettleSpring()) { (it * 0.16f).toInt() } +
                                        fadeIn(TriackMotion.smoothSettleSpring())
                                }
                                else -> {
                                    fadeIn(TriackMotion.smoothSettleSpring()) +
                                        scaleIn(initialScale = 0.985f, animationSpec = TriackMotion.smoothSettleSpring())
                                }
                            }
                        }
                    },
                    exitTransition = {
                        if (reducedMotion) {
                            ExitTransition.None
                        } else {
                            val fromIdx = TriackDockTab.fromRoute(initialState.destination.route)?.ordinal
                            val toIdx = TriackDockTab.fromRoute(targetState.destination.route)?.ordinal
                            if (fromIdx != null && toIdx != null && fromIdx != toIdx) {
                                val dir = if (toIdx > fromIdx) -1 else 1
                                slideOutHorizontally(TriackMotion.snapSpring()) { (it * 0.10f * dir).toInt() } +
                                    fadeOut(TriackMotion.snapSpring())
                            } else {
                                fadeOut(TriackMotion.snapSpring())
                            }
                        }
                    },
                    popEnterTransition = {
                        if (reducedMotion) {
                            EnterTransition.None
                        } else if (initialState.destination.route == ROUTE_SETTINGS_VAULT) {
                            slideInHorizontally(TriackMotion.smoothSettleSpring()) { -(it * 0.14f).toInt() } +
                                fadeIn(TriackMotion.smoothSettleSpring())
                        } else {
                            fadeIn(TriackMotion.smoothSettleSpring())
                        }
                    },
                    popExitTransition = {
                        if (reducedMotion) {
                            ExitTransition.None
                        } else if (initialState.destination.route == ROUTE_SETTINGS_VAULT) {
                            slideOutHorizontally(TriackMotion.snapSpring()) { (it * 0.16f).toInt() } +
                                fadeOut(TriackMotion.snapSpring())
                        } else {
                            fadeOut(TriackMotion.snapSpring()) +
                                scaleOut(targetScale = 0.98f, animationSpec = TriackMotion.snapSpring())
                        }
                    },
                ) {
                    composable(TriackDockTab.HOME.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            HomeRoute(
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
                                },
                                onOpenVaultSettings = {
                                    navController.navigate(ROUTE_SETTINGS_VAULT)
                                },
                            )
                        }
                    }

                    composable(TriackDockTab.LIBRARY.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            LibraryRoute(
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
                                },
                                onOpenSearch = { navigateToTab(TriackDockTab.SEARCH) },
                                openAddTrigger = libraryAddTrigger,
                            )
                        }
                    }

                    composable(TriackDockTab.SEARCH.route) {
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

                    composable(TriackDockTab.PROFILE.route) {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            DashboardRoute(
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS_VAULT)
                                },
                                onOpenMediaDetail = { mediaId ->
                                    navController.navigate("detail/${Uri.encode(mediaId)}")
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
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    TriackFloatingBottomDock(
                        activeTab = activeDockTab ?: TriackDockTab.HOME,
                        onSelectTab = ::navigateToTab,
                        showContextualAction = activeDockTab == TriackDockTab.LIBRARY,
                        contextualActionLabel = "Add custom title",
                        onContextualAction = {
                            haptics.confirm()
                            libraryAddTrigger += 1
                        },
                    )
                }
            }
        }
    }
}

/**
 * Floating bottom dock adapted from OpenUI 1975833472 (Family Bottom Navigation Interaction):
 * - Fixed capsule dock anchored above the bottom safe-area inset
 * - Single sliding pill indicator gliding horizontally across uniform slots via spring physics
 * - Contextual trailing + action that springs in on Library and shrinks away on other tabs
 * - Directional keyboard (ArrowLeft / ArrowRight) and FocusRing accessibility support
 */
@Composable
fun TriackFloatingBottomDock(
    activeTab: TriackDockTab,
    onSelectTab: (TriackDockTab) -> Unit,
    showContextualAction: Boolean,
    onContextualAction: () -> Unit,
    modifier: Modifier = Modifier,
    contextualActionLabel: String = "Add custom title",
) {
    val palette = TriackThemeTokens.palette
    val reducedMotion = LocalReducedMotion.current
    val tabs = TriackDockTab.entries
    val selectedIndex = activeTab.ordinal

    Row(
        modifier = modifier
            .fillMaxWidth()
            .let { mod ->
                if (reducedMotion) mod else mod.animateContentSize(TriackMotion.dockIndicatorSpring())
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingGlassNavigationPill(
            modifier = Modifier
                .weight(1f, fill = false)
                .triackDirectionalKeys(
                    onPrevious = {
                        val prev = tabs[(selectedIndex - 1 + tabs.size) % tabs.size]
                        onSelectTab(prev)
                    },
                    onNext = {
                        val next = tabs[(selectedIndex + 1) % tabs.size]
                        onSelectTab(next)
                    },
                ),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val slotWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = if (reducedMotion) snap() else TriackMotion.dockIndicatorSpring(),
                    label = "dockActivePillOffset",
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(48.dp)
                        .clip(TriackShapes.PillShape)
                        .background(palette.activePillBg),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        val interaction = remember(tab) { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .triackPressScale(interactionSource = interaction)
                                .clip(TriackShapes.PillShape)
                                .triackFocusRing(
                                    shape = TriackShapes.PillShape,
                                    ringColor = palette.accent,
                                )
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = LocalIndication.current,
                                    role = Role.Tab,
                                ) {
                                    if (!selected) {
                                        onSelectTab(tab)
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (selected) palette.activePillContent else palette.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = tab.label,
                                style = TriackTypography.ChipLabel.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) palette.activePillContent else palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showContextualAction,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                expandHorizontally(TriackMotion.dockIndicatorSpring()) +
                    scaleIn(initialScale = 0.65f, animationSpec = TriackMotion.dockIndicatorSpring()) +
                    fadeIn(TriackMotion.smoothSettleSpring())
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                shrinkHorizontally(TriackMotion.snapSpring()) +
                    scaleOut(targetScale = 0.65f, animationSpec = TriackMotion.snapSpring()) +
                    fadeOut(TriackMotion.snapSpring())
            },
        ) {
            val actionInteraction = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .triackPressScale(actionInteraction)
                        .clip(CircleShape)
                        .background(palette.activePillBg)
                        .hairlineBorder(shape = CircleShape, color = palette.border)
                        .triackFocusRing(shape = CircleShape, ringColor = palette.accent)
                        .semantics { contentDescription = contextualActionLabel }
                        .clickable(
                            interactionSource = actionInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = contextualActionLabel,
                            onClick = onContextualAction,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = contextualActionLabel,
                        tint = palette.activePillContent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
