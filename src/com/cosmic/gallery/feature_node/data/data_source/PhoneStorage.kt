/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.SQLException
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.Log
import androidx.compose.ui.graphics.vector.path
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.presentation.util.FILES
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The photos and videos that the phone's storage knows of. */
@Singleton
class PhoneStorage @Inject constructor(@ApplicationContext context: Context) {

    private val resolver = context.contentResolver

    /** All that isn't in the bin, last changed first. A first handful comes at once, so that a page doesn't stay empty for long. */
    val photos: Flow<List<UriMedia>> = watch { signal -> read(MediaStore.MATCH_EXCLUDE, signal) }.onStart { runCatching { emit(read(MediaStore.MATCH_EXCLUDE, null, first = 240)) } }.flowOn(Dispatchers.IO)

    val bin: Flow<List<UriMedia>> = watch { signal -> read(MediaStore.MATCH_ONLY, signal) }.flowOn(Dispatchers.IO)

    /** Reads now and whenever something changed. If much changes at once it reads once more at the end, not each time. */
    private fun <T> watch(read: (CancellationSignal) -> T): Flow<T> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(FILES, true, observer)
        send(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate().transform {
        try {
            emit(readOrCancel(read))
        } catch (e: SQLException) {
            Log.w(TAG, "Can't read", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "May not read", e)
        }
        delay(300)
    }

    private suspend fun <T> readOrCancel(read: (CancellationSignal) -> T): T = suspendCancellableCoroutine { going ->
        val signal = CancellationSignal()
        going.invokeOnCancellation { signal.cancel() }
        going.resumeWith(runCatching { read(signal) })
    }

    private fun read(trashed: Int, signal: CancellationSignal?, first: Int? = null, ids: Collection<Long>? = null): List<UriMedia> {
        var which = "${FileColumns.MEDIA_TYPE} IN (${FileColumns.MEDIA_TYPE_IMAGE}, ${FileColumns.MEDIA_TYPE_VIDEO})"
        if (ids != null) which += " AND ${FileColumns._ID} IN (${ids.joinToString()})"
        val query = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, which)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${if (trashed == MediaStore.MATCH_ONLY) FileColumns.DATE_EXPIRES else FileColumns.DATE_MODIFIED} DESC")
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, trashed)
            if (first != null) putString(ContentResolver.QUERY_ARG_SQL_LIMIT, first.toString())
        }
        return resolver.query(FILES, COLUMNS, query, signal)?.use { row ->
            buildList(row.count) {
                while (row.moveToNext()) {
                    val id = row.getLong(0)
                    val type = row.getStringOrNull(10) ?: continue
                    val isVideo = type.startsWith("video/")
                    add(
                        UriMedia(
                            id = id,
                            label = row.getStringOrNull(3).orEmpty(),
                            uri = ContentUris.withAppendedId(if (isVideo) VIDEOS else IMAGES, id),
                            path = row.getStringOrNull(1).orEmpty(),
                            relativePath = row.getStringOrNull(2).orEmpty(),
                            albumID = row.getLong(4),
                            albumLabel = row.getStringOrNull(5) ?: Build.MODEL,
                            timestamp = row.getLong(7),
                            expiryTimestamp = row.getLongOrNull(13),
                            takenTimestamp = row.getLongOrNull(6),
                            mimeType = type,
                            favorite = row.getInt(11),
                            trashed = row.getInt(12),
                            size = row.getLong(9),
                            duration = if (isVideo) row.getStringOrNull(8) ?: "0" else null,
                        ),
                    )
                }
            }
        }.orEmpty()
    }

    /** All that isn't in the bin, as it is just now. */
    suspend fun all(): List<UriMedia> = withContext(Dispatchers.IO) { read(MediaStore.MATCH_EXCLUDE, null) }

    suspend fun binned(): List<Long> = withContext(Dispatchers.IO) { read(MediaStore.MATCH_ONLY, null).map { it.id } }

    /** Those of [uris] that the storage knows, in the same order. */
    suspend fun find(uris: List<Uri>): List<UriMedia> = withContext(Dispatchers.IO) {
        val ids = uris.mapNotNull { uri -> if (uri.authority == MediaStore.AUTHORITY) runCatching { ContentUris.parseId(uri) }.getOrNull() else null }
        val found = ids.distinct().chunked(500).flatMap { read(MediaStore.MATCH_INCLUDE, null, ids = it) }.associateBy { it.id }
        ids.mapNotNull(found::get)
    }

    private companion object {
        const val TAG = "PhoneStorage"
        val FILES: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val IMAGES: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val VIDEOS: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val COLUMNS = arrayOf(
            FileColumns._ID,
            FileColumns.DATA,
            FileColumns.RELATIVE_PATH,
            FileColumns.DISPLAY_NAME,
            FileColumns.BUCKET_ID,
            FileColumns.BUCKET_DISPLAY_NAME,
            FileColumns.DATE_TAKEN,
            FileColumns.DATE_MODIFIED,
            FileColumns.DURATION,
            FileColumns.SIZE,
            FileColumns.MIME_TYPE,
            FileColumns.IS_FAVORITE,
            FileColumns.IS_TRASHED,
            FileColumns.DATE_EXPIRES,
        )
    }
}

/** The folders [this] is in, as albums. Each shows the newest it has. */
fun List<UriMedia>.albums(): List<Album> = groupBy { it.albumID }.map { (id, media) ->
    val newest = media.maxBy { it.definedTimestamp }
    Album(
        id = id,
        label = newest.albumLabel,
        uri = newest.uri,
        pathToThumbnail = newest.path,
        relativePath = newest.relativePath,
        timestamp = newest.definedTimestamp,
        count = media.size.toLong(),
        size = media.sumOf { it.size },
    )
}
