/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.workers

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.util.Log
import androidx.core.content.contentValuesOf
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.cosmic.gallery.R
import com.cosmic.gallery.core.openOriginal
import com.cosmic.gallery.feature_node.data.data_source.PhoneStorage
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.presentation.util.tell
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val URIS = "uris"
private const val PATH = "path"
private const val VOLUME = "volume"

/** Copies one after the other, also when the gallery is left. What a work may be told is short, so many make several works. */
fun WorkManager.copyMedia(uris: List<Uri>, path: String, volume: String) = uris.chunked(100).forEach { some ->
    enqueue(OneTimeWorkRequestBuilder<MediaCopyWorker>().setInputData(workDataOf(URIS to some.map { it.toString() }.toTypedArray(), PATH to path, VOLUME to volume)).build())
}

@HiltWorker
class MediaCopyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val storage: PhoneStorage,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val path = inputData.getString(PATH) ?: return@withContext Result.failure()
        val volume = inputData.getString(VOLUME) ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
        val media = storage.find(inputData.getStringArray(URIS).orEmpty().map { it.toUri() })
        val failed = media.count { one ->
            ensureActive()
            runCatching { copy(one, path, volume) }.onFailure { Log.w("MediaCopyWorker", "Can't copy ${one.id}", it) }.isFailure
        }
        if (failed > 0) withContext(Dispatchers.Main) { applicationContext.tell(R.string.error_toast) }
        Result.success()
    }

    private fun copy(media: UriMedia, path: String, volume: String) {
        val resolver = applicationContext.contentResolver
        val at = if (media.isVideo) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)
        val made = resolver.insert(
            at,
            contentValuesOf(MediaColumns.DISPLAY_NAME to media.label, MediaColumns.MIME_TYPE to media.mimeType, MediaColumns.RELATIVE_PATH to path, MediaColumns.IS_PENDING to 1),
        ) ?: throw IOException("No room")
        try {
            applicationContext.openOriginal(media.uri).use { from -> resolver.openOutputStream(made)!!.use { from.copyTo(it, 1 shl 16) } }
            // The day it was taken is often only known from the file itself.
            resolver.query(made, arrayOf(MediaColumns.DATA), null, null, null)?.use { if (it.moveToFirst()) File(it.getString(0)).setLastModified(media.timestamp * 1000) }
            resolver.update(made, contentValuesOf(MediaColumns.IS_PENDING to 0), null, null)
        } catch (e: Exception) {
            resolver.delete(made, null, null)
            throw e
        }
    }
}
