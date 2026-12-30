/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import android.content.Context
import android.graphics.ImageDecoder
import androidx.lifecycle.ViewModel
import com.cosmic.gallery.core.Originals
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.Clip
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isEncrypted
import com.cosmic.gallery.feature_node.domain.util.isImage
import com.cosmic.gallery.feature_node.domain.util.isLocalContent
import com.cosmic.gallery.vault.Vault
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

@HiltViewModel
class MediaViewViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: MediaRepository,
    private val vault: Vault,
    private val originals: Originals,
) : ViewModel() {

    fun metadata(media: Media): Flow<MediaMetadata?> = if (media.isLocalContent) repository.getMetadata(media) else flowOf(null)

    /** Reads what the photo says, in case the worker hasn't been there yet. */
    suspend fun read(media: Media) {
        if (media.isLocalContent && repository.getMetadata(media).first()?.changed != media.timestamp) repository.collectMetadataFor(media)
    }

    suspend fun clip(media: Media): Clip? = if (media.isImage && !media.isEncrypted) Clip.find(context, media.getUri()) else null

    /** Whether there is more light in the photo than a screen usually shows. */
    suspend fun isHdr(media: Media): Boolean = withContext(Dispatchers.IO) {
        if (!media.isImage || media.isEncrypted) return@withContext false
        runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, media.getUri())) { decoder, info, _ ->
                decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 128))
            }.hasGainmap()
        }.getOrDefault(false)
    }

    fun wasEdited(media: Media) = media.isLocalContent && originals.has(media.id)

    suspend fun takeBackEdits(media: Media) = originals.bringBack(media.id, media.getUri())

    fun lockAway(media: List<Media>) = vault.add(media.filterIsInstance<Media.UriMedia>())
}
