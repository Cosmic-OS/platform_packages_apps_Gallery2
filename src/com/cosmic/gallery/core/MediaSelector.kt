/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import androidx.compose.runtime.staticCompositionLocalOf
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow

val LocalMediaSelector = staticCompositionLocalOf<MediaSelector> { error("Not in the gallery") }

/** Which photos are chosen just now. */
@Singleton
class MediaSelector @Inject constructor() {

    val selectedMedia = MutableStateFlow<Set<Long>>(emptySet())
    val isSelectionActive = MutableStateFlow(false)

    fun rawUpdateSelection(ids: Set<Long>) {
        selectedMedia.value = ids
        isSelectionActive.value = ids.isNotEmpty()
    }

    fun toggle(id: Long) = rawUpdateSelection(selectedMedia.value.let { if (id in it) it - id else it + id })

    fun addToSelection(ids: Collection<Long>) = rawUpdateSelection(selectedMedia.value + ids)

    fun removeFromSelection(ids: Collection<Long>) = rawUpdateSelection(selectedMedia.value - ids.toSet())

    fun clearSelection() = rawUpdateSelection(emptySet())
}
