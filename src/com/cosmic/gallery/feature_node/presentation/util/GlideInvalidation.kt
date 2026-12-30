/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import com.bumptech.glide.load.Key
import com.bumptech.glide.signature.ObjectKey
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.Media

/** Tells Glide when a picture that it kept is out of date. Whether it is a favorite makes no difference to how it looks. */
object GlideInvalidation {

    fun signature(media: Media): Key = ObjectKey("${media.id}/${media.timestamp}/${media.size}")

    fun signature(album: Album): Key = ObjectKey("${album.uri}/${album.timestamp}")
}
