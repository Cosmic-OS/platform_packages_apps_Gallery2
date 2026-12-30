/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class LibraryViewModel @Inject constructor(repository: MediaRepository, distributor: MediaDistributor) : ViewModel() {

    private fun <T> Flow<T>.kept(first: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    val places = distributor.locationsMediaFlow.kept(emptyList())
    val favorites = distributor.favoritesMediaFlow.map { it.media.size }.kept(0)
    val trashed = distributor.trashMediaFlow.map { it.media.size }.kept(0)
    val hidden = repository.getHiddenAlbums().map { it.size }.kept(0)
}
