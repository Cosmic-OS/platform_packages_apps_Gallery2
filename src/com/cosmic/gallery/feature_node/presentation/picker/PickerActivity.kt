/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.picker

import android.app.Activity.RESULT_OK
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cosmic.gallery.core.GalleryPage
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.presentation.common.WithPhotos
import com.cosmic.gallery.ui.glass.Pages
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.map

/** Chooses photos for whoever asks, be it another app or the gallery. */
@AndroidEntryPoint(ComponentActivity::class)
class PickerActivity : Hilt_PickerActivity() {

    @Inject lateinit var repository: MediaRepository

    @Inject lateinit var distributor: MediaDistributor

    // Its own, so that what is chosen here isn't chosen in the gallery behind it.
    private val selector = MediaSelector()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val types = (intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList() ?: listOf(intent.type ?: intent.data?.let(contentResolver::getType) ?: "*/*"))
            .map { it.replace("vnd.android.cursor.dir/", "").let { type -> if ('/' in type) type else "$type/*" } }
        val isOne = !intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        setContent { GalleryPage(repository, distributor, selector) { Pages { WithPhotos { PickerScreen(types, isOne, ::finish, ::send) } } } }
    }

    private fun send(media: List<Media>) {
        val uris = media.map { it.getUri() }
        val answer = Intent().addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (uris.size == 1) answer.setDataAndType(uris[0], media[0].mimeType)
        if (!intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)) return finishWith(answer)
        answer.clipData = ClipData(null, media.map { it.mimeType }.distinct().toTypedArray(), ClipData.Item(uris[0])).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        finishWith(answer)
    }

    private fun finishWith(answer: Intent) {
        setResult(RESULT_OK, answer)
        finish()
    }
}
