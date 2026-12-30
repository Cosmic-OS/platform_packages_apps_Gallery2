/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import android.content.Context
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.core.text.isDigitsOnly
import androidx.exifinterface.media.ExifInterface
import com.cosmic.gallery.core.openOriginal
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import com.cosmic.gallery.feature_node.domain.util.Clip
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isVideo
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads what photos and videos say about themselves. */
@Singleton
class MetadataReader @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val geocoder = if (Geocoder.isPresent()) Geocoder(context) else null

    /** Null if it can't be read just now, for instance because it is gone. */
    suspend fun read(media: Media): MediaMetadata? = withContext(Dispatchers.IO) {
        try {
            val told = if (media.isVideo) video(media) else photo(media)
            place(told)
        } catch (e: IOException) {
            Log.w(TAG, "Can't read ${media.id}", e)
            null
        } catch (e: RuntimeException) {
            // It is there, but not what it says it is. Asking again would give the same.
            Log.w(TAG, "Nothing to know about ${media.id}", e)
            MediaMetadata(media.id, media.timestamp)
        }
    }

    private fun photo(media: Media): MediaMetadata {
        val exif = context.openOriginal(media.getUri()).use { ExifInterface(it) }
        val at = exif.latLong
        val told = exif.getAttributeBytes(ExifInterface.TAG_XMP)?.decodeToString().orEmpty()
        var width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
        var height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
        if (width <= 0 || height <= 0) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(media.getUri())?.use { BitmapFactory.decodeStream(it, null, options) }
            width = options.outWidth.coerceAtLeast(0)
            height = options.outHeight.coerceAtLeast(0)
        }
        if (exif.rotationDegrees % 180 != 0) width = height.also { height = width }
        fun number(tag: String) = exif.getAttributeDouble(tag, 0.0).takeIf { it > 0 }
        return MediaMetadata(
            mediaId = media.id,
            changed = media.timestamp,
            imageDescription = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION)?.trim()?.ifEmpty { null },
            dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
            manufacturerName = exif.getAttribute(ExifInterface.TAG_MAKE),
            modelName = exif.getAttribute(ExifInterface.TAG_MODEL),
            aperture = number(ExifInterface.TAG_F_NUMBER),
            exposureTime = number(ExifInterface.TAG_EXPOSURE_TIME),
            iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0).takeIf { it > 0 },
            focalLength = number(ExifInterface.TAG_FOCAL_LENGTH),
            gpsLatitude = at?.get(0),
            gpsLongitude = at?.get(1),
            width = width,
            height = height,
            isNightMode = ".NIGHT." in media.label || "SpecialType-NIGHT" in told,
            isPanorama = "ProjectionType" in told,
            isLongExposure = ".LONG_EXPOSURE" in media.label,
            isMotionPhoto = Clip.isTold(told),
        )
    }

    private fun video(media: Media): MediaMetadata = MediaMetadataRetriever().use { video ->
        video.setDataSource(context, media.getUri())
        fun text(key: Int) = video.extractMetadata(key)
        val turned = text(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull().let { it == 90 || it == 270 }
        val width = text(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val height = text(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val duration = text(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        val at = text(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let { PLACE.find(it) }?.groupValues
        MediaMetadata(
            mediaId = media.id,
            changed = media.timestamp,
            gpsLatitude = at?.get(1)?.toDoubleOrNull(),
            gpsLongitude = at?.get(2)?.toDoubleOrNull(),
            width = if (turned) height else width,
            height = if (turned) width else height,
            durationMs = duration,
            frameRate = text(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                ?: text(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()?.let { if (duration == null || duration == 0L) null else it * 1000 / duration },
            bitRate = text(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull(),
        )
    }

    /** Asks the phone what stands where it was taken. Without an answer the place stays a pair of numbers. */
    @Suppress("DEPRECATION")
    private fun place(told: MediaMetadata): MediaMetadata {
        val geocoder = geocoder ?: return told
        if (told.gpsLatitude == null || told.gpsLongitude == null || (told.gpsLatitude == 0.0 && told.gpsLongitude == 0.0)) return told
        val address = runCatching { geocoder.getFromLocation(told.gpsLatitude, told.gpsLongitude, 1) }.getOrNull()?.firstOrNull() ?: return told
        return told.copy(
            gpsLocationName = address.formattedAddress,
            gpsLocationNameCountry = address.countryName,
            gpsLocationNameCity = address.locality ?: address.subAdminArea ?: address.adminArea,
        )
    }

    private val Address.formattedAddress: String
        get() = listOfNotNull(featureName?.takeIf { it.isNotBlank() && !it.isDigitsOnly() } ?: subLocality, locality, countryName).filter { it.isNotBlank() }.distinct().joinToString()

    private companion object {
        const val TAG = "MetadataReader"
        val PLACE = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")
    }
}
