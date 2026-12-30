/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.main

import androidx.annotation.OptIn
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.cosmic.gallery.R
import com.cosmic.gallery.core.FilterKind
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.vm.NavigationViewModel
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.albums.AlbumsScreen
import com.cosmic.gallery.feature_node.presentation.albums.components.SortButton
import com.cosmic.gallery.feature_node.presentation.common.PhotoPage
import com.cosmic.gallery.feature_node.presentation.library.LibraryScreen
import com.cosmic.gallery.feature_node.presentation.location.PlacesScreen
import com.cosmic.gallery.feature_node.presentation.mediaview.MediaViewScreen
import com.cosmic.gallery.feature_node.presentation.settings.HiddenAlbumsScreen
import com.cosmic.gallery.feature_node.presentation.settings.SettingsScreen
import com.cosmic.gallery.feature_node.presentation.trashed.TrashScreen
import com.cosmic.gallery.feature_node.presentation.util.Screen
import com.cosmic.gallery.search.SearchScreen
import com.cosmic.gallery.search.SearchViewModel
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.vault.VaultScreen

/** Goes to a main page as if it had been there all along, and to any other above it. */
fun NavController.open(route: String) = navigate(route) {
    launchSingleTop = true
    if (route !in MAIN_PAGES) return@navigate
    popUpTo(graph.findStartDestination().id) { saveState = true }
    restoreState = true
}

private fun NavBackStackEntry.text(name: String) = arguments?.getString(name).orEmpty()

/** All pages, and which of them follows which. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Navigation(navController: NavHostController, paddingValues: PaddingValues, isScrolling: MutableState<Boolean>) {
    val viewModel = hiltViewModel<NavigationViewModel>()
    val search = hiltViewModel<SearchViewModel>()
    val albums by viewModel.albumsState.collectAsStateWithLifecycle()
    val timeline by viewModel.timelineMediaState.collectAsStateWithLifecycle()

    SharedTransitionLayout {
        val shared = this
        NavHost(
            navController,
            startDestination = Screen.TIMELINE,
            enterTransition = { fadeIn(tween(240)) + scaleIn(tween(320), 0.97f) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = { fadeOut(tween(200)) + scaleOut(tween(280), targetScale = 0.97f) },
        ) {
            composable(Screen.TIMELINE) {
                val byMonth by Settings.Misc.rememberTimelineGroupByMonth()
                PhotoPage(
                    title = stringResource(R.string.nav_timeline),
                    state = timeline,
                    paddingValues = paddingValues,
                    sharedTransitionScope = shared,
                    animatedContentScope = this,
                    onOpen = { navController.open(Screen.view(it.id, Screen.TIMELINE)) },
                    isMain = true,
                    withMonths = !byMonth,
                    isScrolling = isScrolling,
                ) { SettingsButton(navController) }
            }
            composable(Screen.ALBUMS) { AlbumsScreen(albums, paddingValues, isScrolling) { navController.open(Screen.album(it.id, it.label)) } }
            composable(Screen.LIBRARY) { LibraryScreen(paddingValues, isScrolling, onOpen = navController::open) { SettingsButton(navController) } }
            composable(Screen.SEARCH) { SearchScreen(search, paddingValues, shared, this, { city, country -> navController.open(Screen.place(city, country)) }) { navController.open(Screen.view(it.id, Screen.SEARCH)) } }
            composable(Screen.SETTINGS) { SettingsScreen(paddingValues, search) { navController.open(Screen.HIDDEN) } }
            composable(Screen.HIDDEN) { HiddenAlbumsScreen(paddingValues) }
            composable(Screen.PLACES) { PlacesScreen(paddingValues) { city, country -> navController.open(Screen.place(city, country)) } }
            composable(Screen.VAULT) { VaultScreen(paddingValues) { navController.popBackStack() } }
            composable(Screen.FAVORITES) {
                val state by viewModel.favoriteMediaState.collectAsStateWithLifecycle()
                PhotoPage(
                    title = stringResource(R.string.favorites),
                    state = state,
                    paddingValues = paddingValues,
                    sharedTransitionScope = shared,
                    animatedContentScope = this,
                    onOpen = { navController.open(Screen.view(it.id, Screen.FAVORITES)) },
                    empty = { EmptyMedia(title = stringResource(R.string.no_favorites), icon = Icons.Outlined.FavoriteBorder) },
                )
            }
            composable(Screen.TRASH) {
                val state by viewModel.trashedMediaState.collectAsStateWithLifecycle()
                TrashScreen(state, paddingValues, shared, this) { navController.open(Screen.view(it.id, Screen.TRASH)) }
            }
            composable(Screen.ALBUM, listOf(navArgument("id") { type = NavType.LongType }, navArgument("name") { defaultValue = "" })) { entry ->
                val id = entry.arguments?.getLong("id") ?: -1
                val state by viewModel.album(id).collectAsStateWithLifecycle(MediaState())
                var sort by Settings.Album.rememberAlbumMediaSort()
                PhotoPage(
                    title = entry.text("name"),
                    state = state,
                    paddingValues = paddingValues,
                    sharedTransitionScope = shared,
                    animatedContentScope = this,
                    onOpen = { navController.open(Screen.view(it.id, "album/$id")) },
                    withDays = sort.kind != FilterKind.NAME,
                ) { SortButton(sort) { sort = it } }
            }
            composable(Screen.PLACE, listOf(navArgument("city") { defaultValue = "" }, navArgument("country") { defaultValue = "" })) { entry ->
                val city = entry.text("city")
                val country = entry.text("country")
                val state by viewModel.place(city, country).collectAsStateWithLifecycle(MediaState())
                PhotoPage(
                    title = city,
                    state = state,
                    paddingValues = paddingValues,
                    sharedTransitionScope = shared,
                    animatedContentScope = this,
                    onOpen = { navController.open(Screen.view(it.id, "place/$city/$country")) },
                    line = country,
                )
            }
            composable(Screen.VIEW, listOf(navArgument("id") { type = NavType.LongType }, navArgument("from") { defaultValue = Screen.TIMELINE })) { entry ->
                val from = entry.text("from")
                val state by remember(from) { if (from == Screen.SEARCH) search.found else viewModel.from(from) }.collectAsStateWithLifecycle(MediaState())
                MediaViewScreen(state, entry.arguments?.getLong("id") ?: -1, shared, this) { navController.popBackStack() }
            }
        }
    }
}

@Composable
private fun SettingsButton(navController: NavController) = GlassButton(Icons.Outlined.Settings, stringResource(R.string.settings_title)) { navController.open(Screen.SETTINGS) }
