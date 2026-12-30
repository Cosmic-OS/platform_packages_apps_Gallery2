/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaDistributor
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.presentation.albums.AlbumsViewModel
import com.cosmic.gallery.feature_node.presentation.picker.PickPhotos
import com.cosmic.gallery.feature_node.presentation.util.AppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.formatSize
import com.cosmic.gallery.feature_node.presentation.util.rememberRemover
import com.cosmic.gallery.ui.glass.Line
import com.cosmic.gallery.ui.glass.Rows
import com.cosmic.gallery.ui.glass.StateSheet
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** All that can be done with an album. */
@Composable
fun AlbumSheet(state: AppBottomSheetState, album: Album, viewModel: AlbumsViewModel, onLock: () -> Unit) {
    val scope = rememberCoroutineScope()
    val handler = LocalMediaRepository.current
    val hasCover by handler.hasAlbumThumbnail(album.id).collectAsStateWithLifecycle(false)
    val distributor = LocalMediaDistributor.current
    val remover = rememberRemover()
    val picker = rememberLauncherForActivityResult(PickPhotos(isOne = true, type = "image/*")) { chosen ->
        chosen.firstOrNull()?.let { scope.launch { handler.updateAlbumThumbnail(album.id, it) } }
    }
    StateSheet(state) { close ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Cover(album, Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)))
            Column {
                Text(album.label, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResource(R.plurals.item_count, album.count.toInt(), album.count) + " · " + formatSize(album.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Rows(
            { Line(stringResource(if (album.isPinned) R.string.unpin else R.string.pin), icon = Icons.Outlined.PushPin, onClick = { close { viewModel.togglePin(album) } }) },
            { Line(stringResource(if (album.isLocked) R.string.unlock_album else R.string.lock_album), icon = if (album.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock, onClick = { close(onLock) }) },
            { Line(stringResource(R.string.change_thumbnail), icon = Icons.Outlined.Wallpaper, onClick = { close { picker.launch(Unit) } }) },
            if (hasCover) ({ Line(stringResource(R.string.default_cover), icon = Icons.Outlined.Restore, onClick = { close { scope.launch { handler.deleteAlbumThumbnail(album.id) } } }) }) else null,
            { Line(stringResource(R.string.hide_album), icon = Icons.Outlined.VisibilityOff, onClick = { close { viewModel.setHidden(album, true) } }) },
            { Line(stringResource(R.string.move_album_to_trash), icon = Icons.Outlined.Delete, colour = MaterialTheme.colorScheme.error, onClick = { close { scope.launch { remover.remove(distributor.everything.first().filter { it.albumID == album.id }) } } }) },
        )
        Spacer(Modifier.height(10.dp))
    }
}
