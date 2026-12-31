/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.contentValuesOf
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cosmic.gallery.core.Originals
import com.cosmic.gallery.core.openOriginal
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.isTrashed
import com.cosmic.gallery.feature_node.presentation.util.edit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class EditViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: MediaRepository,
    private val originals: Originals,
) : ViewModel() {

    private val resolver = context.contentResolver
    private var uri: Uri? = null

    /** What the phone's storage knows of the photo, if it does. */
    var media by mutableStateOf<UriMedia?>(null)
        private set

    /** The photo in the size of a screen. */
    var photo by mutableStateOf<Bitmap?>(null)
        private set

    var hasFailed by mutableStateOf(false)
        private set

    var isSaving by mutableStateOf(false)
        private set

    private val steps = mutableStateListOf(Edits())
    private var at by mutableIntStateOf(0)

    /** What is seen just now, also while a finger is still moving. */
    var now by mutableStateOf(Edits())
        private set

    val canUndo get() = at > 0
    val canRedo get() = at < steps.lastIndex
    val hasChanged get() = now != steps[0]

    /** Whether the photo can be saved in its place, or only as another one. */
    val canReplace get() = media?.let { it.mimeType in KINDS && !it.isTrashed } == true

    fun open(from: Uri) {
        if (uri != null) return
        uri = from
        viewModelScope.launch {
            media = repository.find(listOf(from)).firstOrNull()
            photo = read(from, 2_400L * 2_400).also { hasFailed = it == null }
        }
    }

    fun show(edits: Edits) {
        now = edits
    }

    /** Makes what is seen a step that can be undone. */
    fun keep(edits: Edits = now) {
        now = edits
        if (edits == steps[at]) return
        while (steps.size > at + 1) steps.removeAt(steps.lastIndex)
        steps += edits
        at = steps.lastIndex
    }

    fun undo() {
        if (canUndo) now = steps[--at]
    }

    fun redo() {
        if (canRedo) now = steps[++at]
    }

    private suspend fun read(from: Uri, most: Long): Bitmap? = withContext(Dispatchers.IO) {
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, from)) { decoder, info, _ ->
                val points = info.size.width.toLong() * info.size.height
                if (points > most) {
                    val part = sqrt(most.toDouble() / points)
                    decoder.setTargetSize(max(1, (info.size.width * part).toInt()), max(1, (info.size.height * part).toInt()))
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (e: Exception) {
            Log.w(TAG, "Can't read the photo", e)
            null
        }
    }

    /** Saves the photo, in its place or as a new one, and says where it is. */
    suspend fun save(asCopy: Boolean): Uri? {
        val from = uri ?: return null
        val known = media
        isSaving = true
        val file = File.createTempFile("edit", null, context.cacheDir)
        return try {
            withContext(Dispatchers.IO) {
                // Both the photo and the new one have to fit into what is free, with four bytes for each point.
                val free = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.availMem
                val whole = read(from, (free / 16).coerceIn(12_000_000, 64_000_000)) ?: throw IOException("Can't read the photo")
                val kind = (known?.mimeType ?: resolver.getType(from)).takeIf { it in KINDS } ?: "image/jpeg"
                val done = paintWhole(whole, now)
                whole.recycle()
                file.outputStream().use {
                    done.compress(if (kind == "image/png") Bitmap.CompressFormat.PNG else if (kind == "image/webp") Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG, 95, it)
                }
                done.recycle()
                tellTheSame(from, known, file)
                if (!asCopy && known != null) {
                    originals.keep(known.id, known.uri)
                    resolver.openOutputStream(known.uri, "wt")!!.use { to -> file.inputStream().use { it.copyTo(to) } }
                    known.uri
                } else add(file, known, kind)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Can't save the photo", e)
            null
        } finally {
            file.delete()
            isSaving = false
        }
    }

    private fun add(file: File, known: UriMedia?, kind: String): Uri {
        val path = known?.relativePath?.takeIf { it.substringBefore('/') in listOf("DCIM", "Pictures") } ?: "Pictures/"
        val name = (known?.label?.substringBeforeLast('.') ?: "Photo") + "_edited"
        val made = resolver.insert(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            contentValuesOf(MediaColumns.DISPLAY_NAME to name, MediaColumns.MIME_TYPE to kind, MediaColumns.RELATIVE_PATH to path, MediaColumns.IS_PENDING to 1),
        ) ?: throw IOException("No room")
        try {
            resolver.openOutputStream(made)!!.use { to -> file.inputStream().use { it.copyTo(to) } }
            resolver.update(made, contentValuesOf(MediaColumns.IS_PENDING to 0), null, null)
        } catch (e: Exception) {
            resolver.delete(made, null, null)
            throw e
        }
        return made
    }

    /** Writes into [file] when, where and with what the photo at [from] was taken. */
    private fun tellTheSame(from: Uri, known: UriMedia?, file: File) = try {
        val old = context.openOriginal(from).use { ExifInterface(it) }
        with(ExifInterface(file)) {
            TOLD.forEach { tag -> old.getAttribute(tag)?.let { setAttribute(tag, it) } }
            // Without a time of its own it would count as taken now, and leave its place among the others.
            if (getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) == null && known != null && known.definedTimestamp > 0) {
                val taken = Instant.ofEpochSecond(known.definedTimestamp).atZone(ZoneId.systemDefault())
                setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, taken.format(DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.ROOT)))
                setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, taken.offset.id.let { if (it == "Z") "+00:00" else it })
            }
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            saveAttributes()
        }
        Unit
    } catch (e: Exception) {
        Log.w(TAG, "The photo is saved without what it told", e)
        Unit
    }

    private companion object {
        const val TAG = "EditViewModel"
        val KINDS = setOf("image/jpeg", "image/png", "image/webp")
        val TOLD = listOf(
            ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_SUBSEC_TIME, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MAKE, ExifInterface.TAG_LENS_MODEL,
            ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_APERTURE_VALUE, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
            ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE, ExifInterface.TAG_METERING_MODE,
            ExifInterface.TAG_ARTIST, ExifInterface.TAG_COPYRIGHT, ExifInterface.TAG_IMAGE_DESCRIPTION, ExifInterface.TAG_USER_COMMENT,
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF, ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
        )
    }
}
