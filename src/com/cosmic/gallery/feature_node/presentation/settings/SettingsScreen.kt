/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.settings

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BurstMode
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MusicOff
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaDistributor
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.presentation.albums.AlbumsViewModel
import com.cosmic.gallery.feature_node.presentation.albums.components.AlbumTile
import com.cosmic.gallery.search.SearchViewModel
import com.cosmic.gallery.search.SeenCard
import com.cosmic.gallery.ui.glass.GlassCard
import com.cosmic.gallery.ui.glass.Heading
import com.cosmic.gallery.ui.glass.Line
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.Rows
import com.cosmic.gallery.ui.glass.SwitchLine
import com.cosmic.gallery.ui.glass.behindGlass

/** All that can be chosen, on one page. How the gallery looks is chosen with the theme of the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(paddingValues: PaddingValues, search: SearchViewModel, onHidden: () -> Unit) {
    val scroll = rememberScrollState()
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(Modifier.nestedScroll(bar.nestedScrollConnection), topBar = { PageBar(stringResource(R.string.settings_title), bar) }) { inside ->
        Column(Modifier.fillMaxSize().behindGlass { scroll.value }.verticalScroll(scroll).padding(inside).padding(start = 16.dp, end = 16.dp, bottom = paddingValues.calculateBottomPadding() + 24.dp)) {
            if (search.isAble) {
                var isByMeaning by Settings.Search.rememberByMeaning()
                val seen by search.seen.collectAsStateWithLifecycle()
                Heading(stringResource(R.string.search))
                GlassCard { SwitchLine(stringResource(R.string.search_by_meaning), isByMeaning, summary = stringResource(R.string.search_by_meaning_line), icon = Icons.Outlined.AutoAwesome) { isByMeaning = it } }
                seen?.let {
                    Spacer(Modifier.height(12.dp))
                    SeenCard(it, search::lookAtAll)
                }
            }

            var byMonth by Settings.Misc.rememberTimelineGroupByMonth()
            var isGrouped by Settings.Misc.rememberGroupSimilarMedia()
            var isBright by Settings.Misc.rememberFullBrightnessView()
            Heading(stringResource(R.string.photos))
            GlassCard {
                Rows(
                    { SwitchLine(stringResource(R.string.group_by_month), byMonth, icon = Icons.Outlined.CalendarMonth) { byMonth = it } },
                    { SwitchLine(stringResource(R.string.group_similar), isGrouped, summary = stringResource(R.string.group_similar_line), icon = Icons.Outlined.BurstMode) { isGrouped = it } },
                    { SwitchLine(stringResource(R.string.full_brightness), isBright, summary = stringResource(R.string.full_brightness_line), icon = Icons.Outlined.LightMode) { isBright = it } },
                )
            }

            var playsAtOnce by Settings.Misc.rememberVideoAutoplay()
            var quietsOthers by Settings.Misc.rememberAudioFocus()
            Heading(stringResource(R.string.videos))
            GlassCard {
                Rows(
                    { SwitchLine(stringResource(R.string.play_at_once), playsAtOnce, icon = Icons.Outlined.PlayCircle) { playsAtOnce = it } },
                    { SwitchLine(stringResource(R.string.quiet_others), quietsOthers, summary = stringResource(R.string.quiet_others_line), icon = Icons.Outlined.MusicOff) { quietsOthers = it } },
                )
            }

            var usesTrash by Settings.Misc.rememberTrashEnabled()
            var isSecret by Settings.Misc.rememberSecureMode()
            Heading(stringResource(R.string.safety))
            GlassCard {
                Rows(
                    { SwitchLine(stringResource(R.string.use_trash), usesTrash, summary = stringResource(R.string.use_trash_line), icon = Icons.Outlined.DeleteOutline) { usesTrash = it } },
                    { SwitchLine(stringResource(R.string.no_screenshots), isSecret, summary = stringResource(R.string.no_screenshots_line), icon = Icons.Outlined.ScreenLockPortrait) { isSecret = it } },
                    { Line(stringResource(R.string.hidden_albums), summary = stringResource(R.string.hidden_albums_line), icon = Icons.Outlined.VisibilityOff, onClick = onHidden) },
                )
            }
        }
    }
}

/** Albums that aren't shown anywhere else. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenAlbumsScreen(paddingValues: PaddingValues) {
    val viewModel = hiltViewModel<AlbumsViewModel>()
    val albums by LocalMediaDistributor.current.albumsFlow.collectAsStateWithLifecycle()
    val hidden = remember(albums) { albums.albums.mapTo(HashSet()) { it.id }.let { shown -> albums.albumsWithBlacklisted.filter { it.id !in shown } } }
    val grid = rememberLazyGridState()
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(Modifier.nestedScroll(bar.nestedScrollConnection), topBar = { PageBar(stringResource(R.string.hidden_albums), bar) }) { inside ->
        if (hidden.isEmpty()) return@Scaffold Box(Modifier.fillMaxSize().padding(inside).padding(horizontal = 32.dp), Alignment.Center) {
            EmptyMedia(title = stringResource(R.string.no_hidden_albums), icon = Icons.Outlined.VisibilityOff)
        }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize().behindGlass { grid.firstVisibleItemScrollOffset + grid.firstVisibleItemIndex },
            grid,
            PaddingValues(start = 16.dp, end = 16.dp, top = inside.calculateTopPadding() + 6.dp, bottom = paddingValues.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(hidden, key = { it.id }) { album ->
                Column(Modifier.animateItem()) {
                    AlbumTile(album) { viewModel.setHidden(album, false) }
                    PillButton(stringResource(R.string.show_again), Modifier.fillMaxWidth()) { viewModel.setHidden(album, false) }
                }
            }
        }
    }
}
