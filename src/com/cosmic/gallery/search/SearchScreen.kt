/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.search

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.cellsList
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.components.LoadingMedia
import com.cosmic.gallery.core.presentation.components.SelectionSheet
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.presentation.common.components.MediaGrid
import com.cosmic.gallery.feature_node.presentation.location.PlaceTile
import com.cosmic.gallery.ui.glass.BackButton
import com.cosmic.gallery.ui.glass.Between
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassCard
import com.cosmic.gallery.ui.glass.Heading
import com.cosmic.gallery.ui.glass.Line
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.PinchGrid
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.bleed
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.glass.rememberPinchGridState
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass

/** Where to look for a photo. Before anything is asked for it shows what was looked for lately, and the places photos are from. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    paddingValues: PaddingValues,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onPlace: (String, String) -> Unit,
    onOpen: (Media.UriMedia) -> Unit,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.found.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    BackHandler(query.isNotEmpty()) { viewModel.query.value = "" }

    val selector = LocalMediaSelector.current
    val isSelecting by selector.isSelectionActive.collectAsStateWithLifecycle()
    val selected by selector.selectedMedia.collectAsStateWithLifecycle()
    BackHandler(isSelecting, selector::clearSelection)
    DisposableEffect(Unit) { onDispose(selector::clearSelection) }

    var cells by Settings.Misc.rememberGridSize()
    val pinch = rememberPinchGridState(cellsList, cells)
    LaunchedEffect(pinch.isZooming) { if (!pinch.isZooming) cells = cellsList.indexOf(pinch.currentCells) }

    val top = paddingValues.calculateTopPadding() + 76.dp
    val bottom = paddingValues.calculateBottomPadding() + 24.dp
    Box(Modifier.fillMaxSize()) {
        when {
            query.isBlank() -> Before(viewModel, PaddingValues(16.dp, top, 16.dp, bottom), onPlace) {
                keyboard?.hide()
                viewModel.query.value = it
            }
            state.isLoading -> LoadingMedia(Modifier.padding(top = top))
            state.media.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = top, bottom = bottom).imePadding(), Alignment.Center) {
                EmptyMedia(title = stringResource(R.string.nothing_found), icon = Icons.Outlined.ImageSearch)
            }
            else -> PinchGrid(pinch, Modifier.behindGlass { pinch.gridState.firstVisibleItemScrollOffset + pinch.gridState.firstVisibleItemIndex }) {
                MediaGrid(
                    items = state.mappedMedia,
                    paddingValues = PaddingValues(6.dp, top, 6.dp, bottom + 60.dp),
                    canScroll = !pinch.isZooming,
                    canSelect = true,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope,
                    above = null,
                    onOpen = {
                        viewModel.remember(query)
                        onOpen(it)
                    },
                )
            }
        }
        Floating {
            Row(
                Modifier.fillMaxWidth().padding(top = paddingValues.calculateTopPadding()).padding(horizontal = 12.dp, vertical = 10.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                BackButton(size = 52.dp)
                Field(
                    query,
                    Modifier.weight(1f).focusRequester(focus),
                    onSearch = {
                        keyboard?.hide()
                        viewModel.remember(query)
                    },
                ) { viewModel.query.value = it }
            }
        }
        SelectionSheet(all = state.media, chosen = state.media.filter { it.id in selected }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Field(query: String, modifier: Modifier, onSearch: () -> Unit, onChange: (String) -> Unit) = OnGlass {
    val ink = LocalContentColor.current
    BasicTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.height(52.dp).pane(26.dp, GlassKind.CHIP),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink),
        cursorBrush = SolidColor(LocalLook.current.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    ) { field ->
        Row(Modifier.padding(start = 16.dp, end = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.search_hint), color = ink.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                field()
            }
            if (query.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear), Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun Before(viewModel: SearchViewModel, padding: PaddingValues, onPlace: (String, String) -> Unit, onAsk: (String) -> Unit) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val places by viewModel.places.collectAsStateWithLifecycle()
    val seen by viewModel.seen.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().behindGlass(), contentPadding = padding) {
        seen?.takeIf { !it.isAll || it.part != null }?.let { item(key = "seen") { SeenCard(it, viewModel::lookAtAll) } }
        if (history.isNotEmpty()) item(key = "history") {
            Column {
                Heading(stringResource(R.string.lately))
                GlassCard {
                    history.take(6).forEachIndexed { i, asked ->
                        if (i > 0) Between()
                        Line(asked, icon = Icons.Outlined.History, onClick = { onAsk(asked) }) {
                            IconButton({ viewModel.forget(asked) }) { Icon(Icons.Outlined.Close, stringResource(R.string.forget_search, asked), Modifier.size(18.dp)) }
                        }
                    }
                }
            }
        }
        if (seen != null) item(key = "ideas") {
            Column {
                Heading(stringResource(R.string.try_this))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stringArrayResource(R.array.search_ideas).forEach { idea -> PillButton(idea) { onAsk(idea) } }
                }
            }
        }
        if (places.isNotEmpty()) item(key = "places") {
            Column {
                Heading(stringResource(R.string.locations))
                LazyRow(Modifier.bleed(16.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(places.take(12), key = { "${it.city}/${it.country}" }) { PlaceTile(it, Modifier.size(130.dp, 170.dp), onPlace) }
                }
            }
        }
    }
}

/** Tells how many photos can already be found by what is on them. */
@Composable
fun SeenCard(seen: Seen, onLook: () -> Unit) = GlassCard(padding = PaddingValues(18.dp)) {
    Text(stringResource(if (seen.isAll) R.string.seen_all else R.string.seen_some), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.seen_line, seen.count, seen.all),
        Modifier.padding(top = 4.dp, bottom = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val done by animateFloatAsState(if (seen.all == 0) 1f else seen.count.toFloat() / seen.all, label = "done")
    Box(Modifier.fillMaxWidth().height(8.dp).background(LocalContentColor.current.copy(alpha = 0.12f), CircleShape)) {
        Box(Modifier.fillMaxWidth(done).fillMaxHeight().background(LocalLook.current.accent, CircleShape))
    }
    if (seen.part == null && !seen.isAll) PillButton(stringResource(R.string.look_now), Modifier.padding(top = 14.dp).fillMaxWidth(), icon = Icons.Outlined.AutoAwesome, onClick = onLook)
}
