/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.compose.runtime.Immutable

/** What is known about photos by their ids, and how much of those that aren't known yet has been read, from 0 to 100. */
@Immutable
data class MediaMetadataState(val metadata: Map<Long, MediaMetadata> = emptyMap(), val isLoading: Boolean = false, val isLoadingProgress: Int = 0)
