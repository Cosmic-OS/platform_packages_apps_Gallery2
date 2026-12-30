/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.compose.runtime.Immutable

/** What a page of photos shows. Of photos that belong together only one is in [pagerMedia], and [mediaGroups] has the others by its id. */
@Immutable
data class MediaState<Type : Media>(
    val media: List<Type> = emptyList(),
    val pagerMedia: List<Type> = emptyList(),
    val mediaGroups: Map<Long, List<Type>> = emptyMap(),
    val mappedMedia: List<MediaItem<Type>> = emptyList(),
    val mappedMediaWithMonthly: List<MediaItem<Type>> = emptyList(),
    val error: String = "",
    val isLoading: Boolean = true,
)
