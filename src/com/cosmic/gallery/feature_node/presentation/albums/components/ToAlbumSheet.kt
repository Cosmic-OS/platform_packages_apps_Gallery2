/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums.components

import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaDistributor
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.rememberLock
import com.cosmic.gallery.core.workers.copyMedia
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.domain.util.volume
import com.cosmic.gallery.feature_node.presentation.util.AppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberWriter
import com.cosmic.gallery.feature_node.presentation.util.tell
import com.cosmic.gallery.ui.glass.Answers
import com.cosmic.gallery.ui.glass.GlassField
import com.cosmic.gallery.ui.glass.SheetTitle
import com.cosmic.gallery.ui.glass.StateSheet
import kotlinx.coroutines.launch

/** Puts [media] into another album, or a copy of it. */
@Composable
fun ToAlbumSheet(state: AppBottomSheetState, media: List<Media>, isCopy: Boolean, onDone: () -> Unit = {}) {
    val albums by LocalMediaDistributor.current.albumsFlow.collectAsStateWithLifecycle()
    val repository = LocalMediaRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nameSheet = rememberAppBottomSheetState()
    val writer = rememberWriter(onDone)
    var wanted by remember { mutableStateOf<Album?>(null) }

    fun put(path: String, volume: String?) {
        if (isCopy) {
            repository.copyMedia(media, path, volume)
            context.tell(R.string.copying)
            return onDone()
        }
        writer.change(media) { media.map { repository.moveMedia(it, path) }.all { it } }
    }

    val lock = rememberLock(wanted?.label.orEmpty(), stringResource(R.string.unlock_album_biometric_subtitle)) { wanted?.let { put(it.relativePath, it.volumeName) } }

    // The phone's storage only takes photos in some folders, and videos in some more.
    val top = remember(media) { if (media.all { it.isVideo }) listOf("DCIM", "Pictures", "Movies") else listOf("DCIM", "Pictures") }
    val from = media.firstOrNull()
    val able = remember(albums, media, isCopy) {
        albums.albums.filter { it.relativePath.substringBefore('/') in top && (isCopy || (media.all { one -> one.volume == it.volume } && media.any { one -> one.albumID != it.id })) }
    }
    StateSheet(state) { close ->
        SheetTitle(stringResource(if (isCopy) R.string.copy_to_album else R.string.move_to_another_album), pluralStringResource(R.plurals.item_count, media.size, media.size))
        LazyVerticalGrid(
            GridCells.Adaptive(96.dp),
            Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "new") { AlbumTile(Album.NewAlbum.copy(label = stringResource(R.string.new_album))) { close { scope.launch { nameSheet.show() } } } }
            items(able, key = { it.id }) { album ->
                AlbumTile(album) {
                    close {
                        wanted = album
                        if (album.isLocked) lock.authenticate() else put(album.relativePath, album.volumeName)
                    }
                }
            }
        }
    }
    NameSheet(nameSheet, stringResource(R.string.new_album), "", stringResource(R.string.album_name), stringResource(R.string.create)) { name ->
        put("${if (from?.volume?.contains("emulated") == false && !isCopy) "DCIM" else "Pictures"}/$name/", if (isCopy) null else from?.volume?.volumeName)
    }
}

private val String.volumeName get() = if ("emulated" in this) MediaStore.VOLUME_EXTERNAL_PRIMARY else substringAfterLast('/').lowercase()

private val Album.volumeName get() = volume.volumeName

/** Asks for the name of something. What can't be in a name of a file is left out. */
@Composable
fun NameSheet(state: AppBottomSheetState, title: String, first: String, label: String, yes: String, onName: (String) -> Unit) {
    var name by rememberSaveable(state.isVisible, first) { mutableStateOf(first) }
    StateSheet(state) { close ->
        SheetTitle(title)
        GlassField(name, label, Modifier.padding(horizontal = 22.dp), isSingle = true) { name = it.filter { letter -> letter !in "/\\:*?\"<>|" && !letter.isISOControl() } }
        Answers(yes, { close { onName(name.trim()) } }, stringResource(R.string.action_cancel), { close {} }, enabled = name.isNotBlank() && !name.trim().startsWith('.') && name.trim() != first)
    }
}
