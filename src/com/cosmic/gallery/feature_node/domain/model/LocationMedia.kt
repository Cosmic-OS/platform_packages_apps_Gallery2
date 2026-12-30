/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.compose.runtime.Immutable

/** A place, and the photo to show for it. */
@Immutable
data class LocationMedia(val media: Media.UriMedia, val city: String, val country: String)
