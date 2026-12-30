/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.common

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.Settings.Misc.rememberGridSize
import com.cosmic.gallery.core.cellsList
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.components.Error
import com.cosmic.gallery.core.presentation.components.LoadingMedia
import com.cosmic.gallery.core.presentation.components.SelectionSheet
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaItem
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.common.components.MediaGrid
import com.cosmic.gallery.feature_node.presentation.common.components.TimelineScroller
import com.cosmic.gallery.ui.glass.BackButton
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.PinchGrid
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.rememberPinchGridState

/** A title and all the photos that belong to it. The timeline, albums, places and the bin are pages like this. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun <T : Media> PhotoPage(
    title: String,
    state: MediaState<T>,
    paddingValues: PaddingValues,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onOpen: (T) -> Unit,
    line: String? = if (state.media.isEmpty()) null else pluralStringResource(R.plurals.item_count, state.media.size, state.media.size),
    isMain: Boolean = false,
    keepsChosen: Boolean = isMain,
    canSelect: Boolean = true,
    withDays: Boolean = true,
    withMonths: Boolean = false,
    isScrolling: MutableState<Boolean>? = null,
    empty: @Composable () -> Unit = { EmptyMedia() },
    above: (@Composable () -> Unit)? = null,
    choosing: (@Composable BoxScope.(chosen: List<T>) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    var cells by rememberGridSize()
    val pinch = rememberPinchGridState(cellsList, cells)
    LaunchedEffect(pinch.isZooming) { if (!pinch.isZooming) cells = cellsList.indexOf(pinch.currentCells) }

    val selector = LocalMediaSelector.current
    val isSelecting by selector.isSelectionActive.collectAsStateWithLifecycle()
    val selected by selector.selectedMedia.collectAsStateWithLifecycle()
    BackHandler(isSelecting, selector::clearSelection)
    if (!keepsChosen) DisposableEffect(Unit) { onDispose(selector::clearSelection) }
    if (isScrolling != null) LaunchedEffect(pinch.gridState.isScrollInProgress) { isScrolling.value = pinch.gridState.isScrollInProgress }

    val items = remember(state, withDays, withMonths) {
        when {
            !withDays -> state.media.map { MediaItem.MediaViewItem("media_${it.id}", it) }
            withMonths -> state.mappedMediaWithMonthly
            else -> state.mappedMedia
        }
    }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(canScroll = { !pinch.isZooming })
    val direction = LocalLayoutDirection.current
    Box(Modifier.fillMaxSize().padding(start = paddingValues.calculateStartPadding(direction), end = paddingValues.calculateEndPadding(direction))) {
        Scaffold(
            Modifier.nestedScroll(bar.nestedScrollConnection),
            topBar = {
                PageBar(
                    title = if (isSelecting) pluralStringResource(R.plurals.selected_count, selected.size, selected.size) else title,
                    scrollBehavior = bar,
                    line = if (isSelecting) null else line,
                    leaving = when {
                        isSelecting -> ({ GlassButton(Icons.Outlined.Close, stringResource(R.string.selection_dialog_close_cd), onClick = selector::clearSelection) })
                        isMain -> null
                        else -> ({ BackButton() })
                    },
                    actions = actions,
                )
            },
        ) { inside ->
            Box(Modifier.fillMaxSize()) {
                when {
                    state.isLoading -> LoadingMedia(Modifier.padding(inside))
                    state.error.isNotEmpty() -> Box(Modifier.padding(inside)) { Error(errorMessage = state.error) }
                    state.media.isEmpty() -> Box(Modifier.fillMaxSize().padding(inside).padding(bottom = 96.dp), Alignment.Center) { empty() }
                    else -> {
                        PinchGrid(pinch, Modifier.behindGlass { pinch.gridState.firstVisibleItemScrollOffset + pinch.gridState.firstVisibleItemIndex }) {
                            MediaGrid(
                                items = items,
                                paddingValues = PaddingValues(start = 6.dp, end = 6.dp, top = inside.calculateTopPadding(), bottom = paddingValues.calculateBottomPadding() + 128.dp),
                                canScroll = !pinch.isZooming,
                                canSelect = canSelect,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedContentScope = animatedContentScope,
                                above = above,
                                onOpen = onOpen,
                            )
                        }
                        TimelineScroller(pinch.gridState, items, Modifier.padding(top = inside.calculateTopPadding() + 12.dp, bottom = paddingValues.calculateBottomPadding() + 120.dp))
                    }
                }
            }
        }
        if (choosing != null) choosing(state.media.filter { it.id in selected })
        else SelectionSheet(all = state.media, chosen = remember(state.media, selected) { state.media.filter { it.id in selected } }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}
