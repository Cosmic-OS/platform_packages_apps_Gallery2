/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.standalone

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

@HiltViewModel
class StandaloneViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: MediaRepository,
    private val distributor: MediaDistributor,
) : ViewModel() {

    /** The photo to begin with. */
    val first = MutableStateFlow(-1L)

    private var shown: StateFlow<MediaState<Media.UriMedia>>? = null

    /** Follows the photos at [uris] while they change. The phone's storage may not know them all. With [withAlbum] those next to the first come too. */
    fun show(uris: List<Uri>, withAlbum: Boolean): StateFlow<MediaState<Media.UriMedia>> = shown ?: flow {
        val known = repository.find(uris)
        val ids = known.mapTo(HashSet()) { it.id }
        val strange = withContext(Dispatchers.IO) { uris.filter { uri -> runCatching { ContentUris.parseId(uri) }.getOrNull() !in ids || uri.authority != MediaStore.AUTHORITY }.mapIndexedNotNull { i, uri -> Media.createFromUri(context, uri, i) } }
        val start = known.firstOrNull { ContentUris.parseId(it.uri) == runCatching { ContentUris.parseId(uris[0]) }.getOrNull() } ?: strange.firstOrNull() ?: known.firstOrNull()
        first.value = start?.id ?: -1
        emitAll(
            distributor.everything.map { all ->
                val album = if (withAlbum && start != null && start in known) all.filter { it.albumID == start.albumID } else emptyList()
                MediaState(media = album.ifEmpty { strange + repository.find(known.map { it.uri }) }, isLoading = false)
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaState()).also { shown = it }
}
