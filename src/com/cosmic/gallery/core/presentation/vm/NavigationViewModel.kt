/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.presentation.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.util.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Holds what the pages show, so that going from one to another doesn't load it again. */
@HiltViewModel
class NavigationViewModel @Inject constructor(private val distributor: MediaDistributor) : ViewModel() {

    val albumsState = distributor.albumsFlow
    val timelineMediaState = distributor.timelineMediaFlow
    val trashedMediaState = distributor.trashMediaFlow
    val favoriteMediaState = distributor.favoritesMediaFlow

    private val opened = HashMap<String, StateFlow<MediaState<Media.UriMedia>>>()

    fun album(id: Long) = opened.getOrPut("album/$id") { distributor.albumTimelineMediaFlow(id) }

    fun place(city: String, country: String) = opened.getOrPut("place/$city/$country") { distributor.locationBasedMedia(city, country).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaState()) }

    /** The photos of the page that is called [name]. */
    fun from(name: String): StateFlow<MediaState<Media.UriMedia>> = when {
        name == Screen.FAVORITES -> favoriteMediaState
        name == Screen.TRASH -> trashedMediaState
        name.startsWith("album/") -> album(name.substringAfter('/').toLongOrNull() ?: -1)
        name.startsWith("place/") -> name.split('/', limit = 3).let { place(it[1], it.getOrElse(2) { "" }) }
        else -> timelineMediaState
    }
}
