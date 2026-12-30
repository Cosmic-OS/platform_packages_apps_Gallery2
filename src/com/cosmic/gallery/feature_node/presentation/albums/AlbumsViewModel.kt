/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.LockedAlbum
import com.cosmic.gallery.feature_node.domain.model.PinnedAlbum
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumsViewModel @Inject constructor(private val repository: MediaRepository) : ViewModel() {

    private fun act(what: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { what() }
    }

    fun togglePin(album: Album) = act { PinnedAlbum(album.id).let { if (album.isPinned) repository.removePinnedAlbum(it) else repository.insertPinnedAlbum(it) } }

    fun toggleAlbumLock(album: Album) = act { LockedAlbum(album.id).let { if (album.isLocked) repository.removeLockedAlbum(it) else repository.insertLockedAlbum(it) } }

    fun setHidden(album: Album, hidden: Boolean) = act { repository.setHidden(album.id, hidden) }
}
