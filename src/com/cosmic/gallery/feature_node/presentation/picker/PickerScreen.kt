/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.picker

import android.content.ClipDescription
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.rememberLock
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.domain.util.MediaOrder
import com.cosmic.gallery.feature_node.presentation.albums.components.AlbumTile
import com.cosmic.gallery.feature_node.presentation.common.PhotoPage
import com.cosmic.gallery.feature_node.presentation.main.open
import com.cosmic.gallery.feature_node.presentation.util.mapMediaToItem
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.HashSet
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PickerViewModel @Inject constructor(private val distributor: MediaDistributor) : ViewModel() {

    private val types = MutableStateFlow<List<String>>(emptyList())

    /** What may be chosen, whichever album it is in. */
    private val able = combine(distributor.visible, types) { media, types -> media.filter { one -> types.any { ClipDescription.compareMimeTypes(one.mimeType, it) } } }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    val all: StateFlow<List<Media.UriMedia>> = able.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val timeline: StateFlow<MediaState<Media.UriMedia>> = combine(able, distributor.open) { media, open ->
        val ids = open.mapTo(HashSet()) { it.id }
        mapMediaToItem(MediaOrder.Default.sortMedia(media.filter { it.id in ids }))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaState())

    val albums: StateFlow<List<Album>> = combine(able, distributor.albumsFlow) { media, albums ->
        val counts = media.groupingBy { it.albumID }.eachCount()
        albums.albums.mapNotNull { album -> counts[album.id]?.let { album.copy(count = it.toLong()) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun of(album: Long): Flow<MediaState<Media.UriMedia>> = able.map { all -> mapMediaToItem(MediaOrder.Default.sortMedia(all.filter { it.albumID == album })) }

    fun show(wanted: List<String>) {
        types.value = wanted
    }
}

private const val PHOTOS = -1L
private const val ALBUMS = -2L

/** Photos and albums to choose from. If only [isOne] is wanted the first that is touched is it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun PickerScreen(types: List<String>, isOne: Boolean, onClose: () -> Unit, onPicked: (List<Media.UriMedia>) -> Unit) {
    val viewModel = hiltViewModel<PickerViewModel>()
    LaunchedEffect(types) { viewModel.show(types) }
    val selector = LocalMediaSelector.current
    val selected by selector.selectedMedia.collectAsStateWithLifecycle()
    val all by viewModel.all.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableLongStateOf(PHOTOS) }
    var tab by rememberSaveable { mutableLongStateOf(PHOTOS) }
    var wanted by remember { mutableStateOf<Album?>(null) }
    val lock = rememberLock(wanted?.label.orEmpty(), stringResource(R.string.unlock_album_biometric_subtitle)) { wanted?.let { page = it.id } }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val pick: (Media.UriMedia) -> Unit = { if (isOne) onPicked(listOf(it)) else selector.toggle(it.id) }
    BackHandler(page != tab) { page = tab }

    Box(Modifier.fillMaxSize()) {
        SharedTransitionLayout {
            val shared = this
            AnimatedContent(page, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) }, label = "picker") { now ->
                if (now == ALBUMS) {
                    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                    val grid = rememberLazyGridState()
                    Scaffold(Modifier.nestedScroll(bar.nestedScrollConnection), topBar = { PageBar(stringResource(R.string.nav_albums), bar, leaving = null) { CloseButton(onClose) } }) { inside ->
                        LazyVerticalGrid(
                            GridCells.Adaptive(150.dp),
                            Modifier.fillMaxSize().behindGlass { grid.firstVisibleItemScrollOffset + grid.firstVisibleItemIndex },
                            grid,
                            PaddingValues(start = 16.dp, end = 16.dp, top = inside.calculateTopPadding() + 6.dp, bottom = insets.calculateBottomPadding() + 180.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(albums, key = { it.id }) { album ->
                                AlbumTile(album, Modifier.animateItem()) {
                                    wanted = album
                                    if (album.isLocked) lock.authenticate() else page = album.id
                                }
                            }
                        }
                    }
                } else {
                    val state by remember(now) { if (now == PHOTOS) viewModel.timeline else viewModel.of(now) }.collectAsStateWithLifecycle(MediaState())
                    PhotoPage(
                        title = if (now == PHOTOS) stringResource(if (isOne) R.string.choose_photo else R.string.choose_photos) else albums.firstOrNull { it.id == now }?.label.orEmpty(),
                        state = state,
                        paddingValues = insets,
                        sharedTransitionScope = shared,
                        animatedContentScope = this,
                        onOpen = pick,
                        isMain = now == PHOTOS,
                        keepsChosen = true,
                        canSelect = !isOne,
                        choosing = {},
                    ) { CloseButton(onClose) }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = insets.calculateBottomPadding() + 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            AnimatedVisibility(selected.isNotEmpty()) {
                Floating {
                    OnGlass {
                        PillButton(pluralStringResource(R.plurals.add_count, selected.size, selected.size), Modifier.widthIn(min = 200.dp), chosen = true) {
                            all.filter { it.id in selected }.takeIf { it.isNotEmpty() }?.let(onPicked)
                        }
                    }
                }
            }
            if (page == tab) Floating {
                OnGlass {
                    Row(Modifier.width(260.dp).height(58.dp).pane(29.dp, GlassKind.SHEET).padding(5.dp).selectableGroup()) {
                        listOf(PHOTOS to R.string.photos, ALBUMS to R.string.nav_albums).forEach { (which, name) ->
                            val isOn = tab == which
                            val look = LocalLook.current
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .then(if (isOn) Modifier.pane(24.dp, GlassKind.CHOSEN, look.accent) else Modifier)
                                    .clip(RoundedCornerShape(24.dp))
                                    .selectable(isOn, role = Role.Tab) { tab = which; page = which },
                                Alignment.Center,
                            ) { Text(stringResource(name), color = if (isOn) look.onAccent else look.cardInk, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) = GlassButton(Icons.Outlined.Close, stringResource(R.string.close), onClick = onClose)
