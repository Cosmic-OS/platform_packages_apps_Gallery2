/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Parcelable
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.ui.graphics.vector.path
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import androidx.core.net.toFile
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.util.UriSerializer
import com.cosmic.gallery.feature_node.domain.util.getUri
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
sealed class Media : Parcelable {


    abstract val id: Long
    abstract val label: String
    abstract val path: String
    abstract val relativePath: String
    abstract val albumID: Long
    abstract val albumLabel: String
    abstract val timestamp: Long
    abstract val expiryTimestamp: Long?
    abstract val takenTimestamp: Long?
    abstract val mimeType: String
    abstract val favorite: Int
    abstract val trashed: Int
    abstract val size: Long
    abstract val duration: String?

    val definedTimestamp: Long
        get() = takenTimestamp?.div(1000) ?: timestamp

    val key: String
        get() = "{$id, ${try { getUri() } catch (_: Exception) { path} }, $definedTimestamp}"

    val idLessKey: String
        get() = "{${try { getUri() } catch (_: Exception) { path} }, $definedTimestamp}"

    @Serializable
    @Parcelize
    data class UriMedia(
        override val id: Long = 0,
        override val label: String,
        @Serializable(with = UriSerializer::class)
        val uri: Uri,
        override val path: String,
        override val relativePath: String,
        override val albumID: Long,
        override val albumLabel: String,
        override val timestamp: Long,
        override val expiryTimestamp: Long? = null,
        override val takenTimestamp: Long? = null,
        override val mimeType: String,
        override val favorite: Int,
        override val trashed: Int,
        override val size: Long,
        override val duration: String? = null
    ) : Media()

    companion object {
        /** What another app has at [uri] and the phone's storage doesn't know; null if it is neither photo nor video. [number] tells several of them apart. */
        fun createFromUri(context: Context, uri: Uri, number: Int): UriMedia? {
            val resolver = context.contentResolver
            var name: String? = null
            var size = 0L
            if (uri.scheme == ContentResolver.SCHEME_FILE) uri.toFile().let { name = it.name; size = it.length() }
            else runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                    if (it.moveToFirst()) {
                        name = it.getStringOrNull(0)
                        size = it.getLongOrNull(1) ?: 0
                    }
                }
            }
            val label = name ?: uri.lastPathSegment.orEmpty()
            val told = resolver.getType(uri)?.takeIf { it.startsWith("image/") || it.startsWith("video/") }
            val type = told ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(label.substringAfterLast('.').lowercase()) ?: typeWithin(context, uri) ?: return null
            val isVideo = type.startsWith("video/")
            if (!isVideo && !type.startsWith("image/")) return null
            val duration = if (isVideo) runCatching {
                MediaMetadataRetriever().use { it.setDataSource(context, uri); it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION) }
            }.getOrNull() ?: "0" else null
            return UriMedia(
                id = -1000L - number,
                label = label,
                uri = uri,
                path = uri.path.orEmpty(),
                relativePath = "",
                albumID = -99L,
                albumLabel = "",
                timestamp = if (uri.scheme == ContentResolver.SCHEME_FILE) uri.toFile().lastModified() / 1000 else 0,
                mimeType = type,
                duration = duration,
                favorite = 0,
                size = size,
                trashed = 0,
            )
        }

        /** Some apps don't say what they hand over. */
        private fun typeWithin(context: Context, uri: Uri): String? = runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            options.outMimeType ?: MediaMetadataRetriever().use { it.setDataSource(context, uri); it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) }
        }.getOrNull()
    }
}
