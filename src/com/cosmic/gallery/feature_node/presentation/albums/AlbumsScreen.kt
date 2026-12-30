/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.cosmic.gallery.R
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.albumCellsList
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.components.Error
import com.cosmic.gallery.core.rememberLock
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.AlbumState
import com.cosmic.gallery.feature_node.presentation.albums.components.AlbumSheet
import com.cosmic.gallery.feature_node.presentation.albums.components.AlbumTile
import com.cosmic.gallery.feature_node.presentation.albums.components.SortButton
import com.cosmic.gallery.feature_node.presentation.main.open
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.ui.core.Icons as GalleryIcons
import com.cosmic.gallery.ui.core.icons.Albums
import com.cosmic.gallery.ui.glass.Answers
import com.cosmic.gallery.ui.glass.AskSheet
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.PinchGrid
import com.cosmic.gallery.ui.glass.SheetTitle
import com.cosmic.gallery.ui.glass.StateSheet
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.bleed
import com.cosmic.gallery.ui.glass.rememberPinchGridState
import kotlinx.coroutines.launch

/** All albums: the pinned ones first and bigger, then the others in the order that is chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    state: AlbumState,
    paddingValues: PaddingValues,
    isScrolling: MutableState<Boolean>,
    onOpen: (Album) -> Unit,
) {
    val viewModel = hiltViewModel<AlbumsViewModel>()
    val scope = rememberCoroutineScope()
    var cells by Settings.Album.rememberAlbumGridSize()
    var sort by Settings.Album.rememberLastSort()
    val pinch = rememberPinchGridState(albumCellsList, cells)
    LaunchedEffect(pinch.isZooming) { if (!pinch.isZooming) cells = albumCellsList.indexOf(pinch.currentCells) }
    LaunchedEffect(pinch.gridState.isScrollInProgress) { isScrolling.value = pinch.gridState.isScrollInProgress }

    // The album that a sheet or a question is about.
    var about by remember { mutableStateOf<Album?>(null) }
    var afterwards by remember { mutableStateOf<(Album) -> Unit>({}) }
    val sheet = rememberAppBottomSheetState()
    val lockSheet = rememberAppBottomSheetState()
    val noLockSheet = rememberAppBottomSheetState()
    val lock = rememberLock(about?.label.orEmpty(), stringResource(R.string.unlock_album_biometric_subtitle)) { about?.let(afterwards) }
    fun afterUnlocking(album: Album, then: (Album) -> Unit) {
        about = album
        afterwards = then
        if (lock.isSupported) lock.authenticate() else scope.launch { noLockSheet.show() }
    }
    about?.let { album ->
        AlbumSheet(sheet, album, viewModel) {
            if (album.isLocked) afterUnlocking(album, viewModel::toggleAlbumLock) else scope.launch { (if (lock.isSupported) lockSheet else noLockSheet).show() }
        }
        AskSheet(lockSheet, stringResource(R.string.lock_album), stringResource(R.string.lock_album_disclaimer), stringResource(R.string.lock_album)) { viewModel.toggleAlbumLock(album) }
    }
    StateSheet(noLockSheet) { close ->
        SheetTitle(stringResource(R.string.locked), stringResource(R.string.locked_album_security_error))
        Answers(stringResource(R.string.ok), { close {} })
    }

    val open: (Album) -> Unit = { if (it.isLocked) afterUnlocking(it, onOpen) else onOpen(it) }
    val ask: (Album) -> Unit = { about = it; scope.launch { sheet.show() } }

    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(canScroll = { !pinch.isZooming })
    Scaffold(
        Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            PageBar(stringResource(R.string.nav_albums), bar, line = state.albums.size.takeIf { it > 0 }?.toString(), leaving = null) { SortButton(sort) { sort = it } }
        },
    ) { inside ->
        when {
            state.error.isNotEmpty() -> Error(Modifier.padding(inside), errorMessage = state.error)
            state.albums.isEmpty() && !state.isLoading -> Box(Modifier.fillMaxSize().padding(inside), Alignment.Center) { EmptyMedia(title = stringResource(R.string.no_albums), icon = GalleryIcons.Albums) }
            else -> PinchGrid(pinch, Modifier.behindGlass { pinch.gridState.firstVisibleItemScrollOffset + pinch.gridState.firstVisibleItemIndex }) {
                LazyVerticalGrid(
                    columns = gridCells,
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = inside.calculateTopPadding() + 6.dp, bottom = paddingValues.calculateBottomPadding() + 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    userScrollEnabled = !pinch.isZooming,
                ) {
                    if (state.albumsPinned.isNotEmpty()) {
                        item(key = "pinned", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(Modifier.bleed(16.dp).padding(bottom = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(state.albumsPinned, key = { it.id }) { AlbumTile(it, Modifier.width(196.dp).animateItem(), onLongClick = { ask(it) }) { open(it) } }
                            }
                        }
                    }
                    items(state.albumsUnpinned, key = { it.id }) { album ->
                        AlbumTile(album, Modifier.animateItem(), onLongClick = { ask(album) }) { open(album) }
                    }
                }
            }
        }
    }
}
