/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.workers

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.Size
import androidx.compose.ui.semantics.setProgress
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.cosmic.gallery.core.Originals
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.maySeePhotos
import com.cosmic.gallery.feature_node.data.data_source.InternalDatabase
import com.cosmic.gallery.feature_node.data.data_source.MetadataReader
import com.cosmic.gallery.feature_node.data.data_source.PhoneStorage
import com.cosmic.gallery.feature_node.domain.model.ImageEmbedding
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.search.Sight
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

const val METADATA_WORK = "metadata"
const val SEARCH_WORK = "search"
const val PROGRESS = "progress"

/** Gets to know photos that are new or changed: first what they say about themselves, then what is on them. */
fun WorkManager.readNewPhotos() {
    val rested = Constraints.Builder().setRequiresStorageNotLow(true).setRequiresBatteryNotLow(true).build()
    enqueueUniqueWork(METADATA_WORK, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<MetadataWorker>().setConstraints(rested).build())
    enqueueUniqueWork(SEARCH_WORK, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SearchWorker>().setConstraints(rested).build())
}

/** Looks at all photos that weren't yet, now rather than while the phone is charging. */
fun WorkManager.lookAtAllPhotos() =
    enqueueUniqueWork(SEARCH_WORK, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<SearchWorker>().setInputData(workDataOf(SearchWorker.ALL to true)).build())

@HiltWorker
class MetadataWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val storage: PhoneStorage,
    private val database: InternalDatabase,
    private val reader: MetadataReader,
    private val originals: Originals,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!applicationContext.maySeePhotos()) return Result.success()
        val dao = database.getMetadataDao()
        val media = storage.all()
        val known = dao.known().associate { it.id to it.changed }
        val there = media.mapTo(HashSet()) { it.id }
        (known.keys - there).chunked(500).forEach { dao.forget(it) }
        originals.sweep(there + storage.binned())
        val new = media.filter { known[it.id] != it.timestamp }
        var done = 0
        new.chunked(20).forEach { some ->
            dao.add(some.mapNotNull { reader.read(it) })
            done += some.size
            setProgress(workDataOf(PROGRESS to done * 100 / new.size))
        }
        return Result.success()
    }
}

/**
 * Looks at photos so that they can be found by what is on them. A few new ones are looked at right away; if there are many, as
 * when the phone is new, the rest waits until it is being charged.
 */
@HiltWorker
class SearchWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val storage: PhoneStorage,
    private val database: InternalDatabase,
    private val sight: Sight,
    private val workManager: WorkManager,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!sight.isThere || !applicationContext.maySeePhotos() || !Settings.Search.isByMeaning(applicationContext).first()) return Result.success()
        val dao = database.getImageEmbeddingDao()
        val media = storage.all()
        val known = dao.known().associate { it.id to it.changed }
        val there = media.mapTo(HashSet()) { it.id }
        (known.keys - there).chunked(500).forEach { dao.forget(it) }
        val new = media.filter { known[it.id] != it.timestamp }
        val now = if (inputData.getBoolean(ALL, false)) new else new.take(AT_ONCE)
        if (now.isEmpty()) return Result.success()
        sight.photos().use { eye ->
            var done = 0
            now.chunked(10).forEach { some ->
                dao.add(some.map { one -> ImageEmbedding.of(one.id, one.timestamp, picture(one)?.let(eye::look) ?: FloatArray(Sight.SIZE)) })
                done += some.size
                setProgress(workDataOf(PROGRESS to done * 100 / now.size))
            }
        }
        if (now.size < new.size) {
            val charging = Constraints.Builder().setRequiresCharging(true).build()
            workManager.enqueueUniqueWork(
                "$SEARCH_WORK-all",
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<SearchWorker>().setConstraints(charging).setInputData(workDataOf(ALL to true)).build(),
            )
        }
        return Result.success()
    }

    /** A small picture of a photo, or of a moment of a video. What can't be shown is kept as something that is like nothing, so that it isn't tried again and again. */
    private fun picture(media: UriMedia): Bitmap? = try {
        applicationContext.contentResolver.loadThumbnail(media.uri, Size(384, 384), null).copy(Bitmap.Config.ARGB_8888, false)
    } catch (e: Exception) {
        Log.w("SearchWorker", "Can't look at ${media.id}", e)
        null
    }

    companion object {
        const val ALL = "all"
        private const val AT_ONCE = 150
    }
}
