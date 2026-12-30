/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.repository

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.ui.graphics.vector.path
import androidx.core.content.contentValuesOf
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import androidx.work.WorkManager
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.workers.copyMedia
import com.cosmic.gallery.feature_node.data.data_source.InternalDatabase
import com.cosmic.gallery.feature_node.data.data_source.MetadataReader
import com.cosmic.gallery.feature_node.data.data_source.PhoneStorage
import com.cosmic.gallery.feature_node.domain.model.AlbumThumbnail
import com.cosmic.gallery.feature_node.domain.model.HiddenAlbum
import com.cosmic.gallery.feature_node.domain.model.LockedAlbum
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import com.cosmic.gallery.feature_node.domain.model.PinnedAlbum
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isFavorite
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.domain.util.volume
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What can be done to photos, videos and albums. Whatever takes something from the user asks the user first. */
@Singleton
class MediaRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val storage: PhoneStorage,
    private val database: InternalDatabase,
    private val reader: MetadataReader,
    private val workManager: WorkManager,
) {
    private val resolver = context.contentResolver

    // Albums

    fun getPinnedAlbums(): Flow<List<PinnedAlbum>> = database.getPinnedDao().getPinnedAlbums()

    suspend fun insertPinnedAlbum(album: PinnedAlbum) = database.getPinnedDao().insertPinnedAlbum(album)

    suspend fun removePinnedAlbum(album: PinnedAlbum) = database.getPinnedDao().removePinnedAlbum(album)

    fun getLockedAlbums(): Flow<List<LockedAlbum>> = database.getLockedAlbumDao().getLockedAlbums()

    suspend fun insertLockedAlbum(album: LockedAlbum) = database.getLockedAlbumDao().insertLockedAlbum(album)

    suspend fun removeLockedAlbum(album: LockedAlbum) = database.getLockedAlbumDao().removeLockedAlbum(album)

    fun getHiddenAlbums(): Flow<List<Long>> = database.getHiddenAlbumDao().getHidden()

    suspend fun setHidden(id: Long, hidden: Boolean) = with(database.getHiddenAlbumDao()) { if (hidden) hide(HiddenAlbum(id)) else show(HiddenAlbum(id)) }

    fun getAlbumThumbnails(): Flow<List<AlbumThumbnail>> = database.getAlbumThumbnailDao().getAlbumThumbnailsFlow()

    fun hasAlbumThumbnail(id: Long): Flow<Boolean> = database.getAlbumThumbnailDao().hasAlbumThumbnail(id)

    suspend fun updateAlbumThumbnail(id: Long, cover: Uri) = database.getAlbumThumbnailDao().updateAlbumThumbnail(AlbumThumbnail(id, cover))

    suspend fun deleteAlbumThumbnail(id: Long) = database.getAlbumThumbnailDao().deleteAlbumThumbnail(id)

    // Photos and videos

    suspend fun find(uris: List<Uri>): List<UriMedia> = storage.find(uris)

    private fun ActivityResultLauncher<IntentSenderRequest>.ask(request: PendingIntent) = launch(IntentSenderRequest.Builder(request.intentSender).build())

    private val <T : Media> List<T>.uris get() = map { it.getUri() }

    fun <T : Media> toggleFavorite(result: ActivityResultLauncher<IntentSenderRequest>, media: List<T>) {
        if (media.isEmpty()) return
        val all = media.all { it.isFavorite }
        result.ask(MediaStore.createFavoriteRequest(resolver, media.filter { it.isFavorite == all }.uris, !all))
    }

    /** Puts [media] into the bin or takes it out of there. Without a bin, it is deleted. */
    suspend fun <T : Media> trashMedia(result: ActivityResultLauncher<IntentSenderRequest>, media: List<T>, trash: Boolean = true) {
        if (media.isEmpty()) return
        if (trash && !Settings.Misc.getTrashEnabled(context).first()) return deleteMedia(result, media)
        result.ask(MediaStore.createTrashRequest(resolver, media.uris, trash))
    }

    fun <T : Media> deleteMedia(result: ActivityResultLauncher<IntentSenderRequest>, media: List<T>) = deleteUris(result, media.uris)

    fun deleteUris(result: ActivityResultLauncher<IntentSenderRequest>, uris: List<Uri>) {
        if (uris.isNotEmpty()) result.ask(MediaStore.createDeleteRequest(resolver, uris))
    }

    /** Goes on in the background. [volume] is the storage that [path] is on, null for that of the phone. */
    fun copyMedia(media: List<Media>, path: String, volume: String?) = workManager.copyMedia(media.map { it.getUri() }, path, volume ?: MediaStore.VOLUME_EXTERNAL_PRIMARY)

    /** Most photos only have to say which way up they are. Those that can't are drawn anew. */
    suspend fun rotateImage(media: Media, degrees: Int): Boolean {
        if (media.mimeType == "image/jpeg" || media.mimeType == "image/webp") return changeExif(media) { rotate(degrees) }
        if (media.mimeType != "image/png") return false
        return withContext(Dispatchers.IO) {
            try {
                val now = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, media.getUri())) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
                val turned = Bitmap.createBitmap(now, 0, 0, now.width, now.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
                val bytes = ByteArrayOutputStream().also { turned.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
                resolver.openOutputStream(media.getUri(), "wt")!!.use { it.write(bytes) }
                true
            } catch (e: Exception) {
                Log.w(TAG, "Can't turn ${media.id}", e)
                false
            }
        }
    }

    private suspend fun change(media: Media, vararg values: Pair<String, Any?>): Boolean = withContext(Dispatchers.IO) {
        try {
            resolver.update(media.getUri(), contentValuesOf(*values), null) > 0
        } catch (e: Exception) {
            Log.w(TAG, "Can't change ${media.id}", e)
            false
        }
    }

    suspend fun <T : Media> renameMedia(media: T, name: String) = change(media, MediaColumns.DISPLAY_NAME to name)

    suspend fun <T : Media> moveMedia(media: T, path: String) = change(media, MediaColumns.RELATIVE_PATH to path)

    // What they say about themselves

    fun getMetadata(): Flow<List<MediaMetadata>> = database.getMetadataDao().getAll()

    fun getMetadata(media: Media): Flow<MediaMetadata?> = database.getMetadataDao().get(media.id)

    suspend fun collectMetadataFor(media: Media) {
        // It may have just been changed, and then it is no longer what [media] says.
        val now = find(listOf(media.getUri())).firstOrNull() ?: media
        reader.read(now)?.let { database.getMetadataDao().add(listOf(it)) }
    }

    private suspend fun changeExif(media: Media, what: ExifInterface.() -> Unit): Boolean = withContext(Dispatchers.IO) {
        try {
            resolver.openFileDescriptor(media.getUri(), "rw")!!.use { ExifInterface(it.fileDescriptor).apply(what).saveAttributes() }
            collectMetadataFor(media)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Can't change what ${media.id} says", e)
            false
        }
    }

    suspend fun <T : Media> deleteMediaGPSMetadata(media: T) = changeExif(media) { PLACE.forEach { setAttribute(it, null) } }

    /** Videos have no place for a description, theirs is only known to the gallery. */
    suspend fun <T : Media> updateMediaDescription(media: T, text: String): Boolean {
        if (!media.isVideo) return changeExif(media) { setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, text) }
        database.getMetadataDao().describe(media.id, text)
        return true
    }

    // Edited photos

    private companion object {
        const val TAG = "MediaRepository"
        val PLACE = listOf(
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_AREA_INFORMATION,
            ExifInterface.TAG_GPS_DEST_LATITUDE,
            ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
            ExifInterface.TAG_GPS_DEST_LONGITUDE,
            ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
        )
    }
}
