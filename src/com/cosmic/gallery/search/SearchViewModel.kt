/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.search

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.workers.PROGRESS
import com.cosmic.gallery.core.workers.SEARCH_WORK
import com.cosmic.gallery.core.workers.lookAtAllPhotos
import com.cosmic.gallery.feature_node.data.data_source.InternalDatabase
import com.cosmic.gallery.feature_node.data.data_source.Known
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.model.MediaItem
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.main.open
import com.cosmic.gallery.feature_node.presentation.util.DayNames
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How many of [all] photos were looked at. [part] of those that are being looked at now is done, from 0 to 100; null if none are. */
data class Seen(val count: Int = 0, val all: Int = 0, val part: Int? = null) {
    val isAll get() = count >= all
}

/** Finds photos by their names, places and days, and by what is on them. */
@HiltViewModel
class SearchViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: InternalDatabase,
    private val workManager: WorkManager,
    private val sight: Sight,
    distributor: MediaDistributor,
) : ViewModel() {

    private fun <T> Flow<T>.kept(first: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    /** Whether the phone can tell what is on a photo. */
    val isAble get() = sight.isThere

    val query = MutableStateFlow("")
    val history = Settings.Search.getHistory(context).kept(emptyList())
    val places = distributor.locationsMediaFlow.kept(emptyList())

    private val byMeaning = Settings.Search.isByMeaning(context).map { it && sight.isThere }

    val seen: StateFlow<Seen?> = combine(
        byMeaning,
        database.getImageEmbeddingDao().count(),
        distributor.open.map { it.size },
        workManager.getWorkInfosForUniqueWorkFlow(SEARCH_WORK),
    ) { on, count, all, work -> if (on) Seen(minOf(count, all), all, work.firstOrNull { it.state == WorkInfo.State.RUNNING }?.progress?.getInt(PROGRESS, 0)) else null }.kept(null)

    private class Direction(val id: Long, val numbers: ByteArray) {
        val length = sqrt(numbers.sumOf { it * it }.toFloat()).coerceAtLeast(1f)

        fun closeTo(other: FloatArray): Float {
            var sum = 0f
            for (i in numbers.indices) sum += numbers[i] * other[i]
            return sum / length
        }
    }

    private val directions = combine(byMeaning, database.getImageEmbeddingDao().count().conflate()) { on, _ -> on }
        .map { on -> if (on) database.getImageEmbeddingDao().all().map { Direction(it.id, it.direction) } else emptyList() }
        .flowOn(Dispatchers.IO)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    private class Known(val media: UriMedia, val text: String)

    /** Everything in words that is known about each photo. */
    private val known = combine(distributor.open, distributor.metadataFlow.map { it.metadata }.distinctUntilChanged()) { all, about ->
        val month = DateTimeFormatter.ofPattern("d LLLL yyyy")
        val names = DayNames()
        all.map { one ->
            val more = about[one.id]
            Known(one, listOfNotNull(one.label, one.albumLabel, more?.gpsLocationName, more?.gpsLocationNameCity, more?.gpsLocationNameCountry, more?.imageDescription, more?.camera, names.day(one.definedTimestamp).format(month)).joinToString(" ", " ").lowercase())
        }
    }.flowOn(Dispatchers.Default).shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    /** What was found, the likeliest first. It is loading from the first letter on until there is an answer. */
    val found: StateFlow<MediaState<UriMedia>> = query.map { it.trim() }.distinctUntilChanged().transformLatest { asked ->
        if (asked.isEmpty()) return@transformLatest emit(MediaState(isLoading = false))
        emit(MediaState())
        delay(260)
        val words = asked.lowercase().split(Regex("[\\s,.]+")).filter(String::isNotEmpty)
        val meant = runCatching { if (byMeaning.first()) withContext(Dispatchers.Default) { sight.hear(asked) } else null }
            .onFailure { if (it is CancellationException) throw it else Log.w("Search", "Can't tell what is meant", it) }
            .getOrNull()
        emitAll(
            combine(known, directions) { all, directions ->
                val named = all.filter { one -> words.all { " $it" in one.text || "-$it" in one.text || "_$it" in one.text } }.map { it.media }.sortedByDescending { it.definedTimestamp }
                val like = if (meant == null) emptyList() else like(meant, directions)
                val byId = all.associate { it.media.id to it.media }
                val both = (named + like.mapNotNull(byId::get)).distinctBy { it.id }
                MediaState(both, both, mappedMedia = both.map { MediaItem.MediaViewItem("media_${it.id}", it) }, isLoading = false)
            },
        )
    }.flowOn(Dispatchers.Default).kept(MediaState(isLoading = false))

    /** Even photos of something else are a little like it. How much depends on the words, so the best one says how close the others have to be. */
    private fun like(meant: FloatArray, directions: List<Direction>): List<Long> {
        val close = directions.map { it.id to it.closeTo(meant) }
        val least = maxOf(LEAST, (close.maxOfOrNull { it.second } ?: 0f) * 0.62f)
        return close.filter { it.second >= least }.sortedByDescending { it.second }.take(MOST).map { it.first }
    }

    fun remember(asked: String) {
        if (asked.isNotBlank()) viewModelScope.launch { Settings.Search.addHistory(context, asked.trim()) }
    }

    fun forget(asked: String) {
        viewModelScope.launch { Settings.Search.removeHistory(context, asked) }
    }

    fun lookAtAll() {
        workManager.lookAtAllPhotos()
    }

    override fun onCleared() = sight.rest()

    private companion object {
        const val LEAST = 0.065f
        const val MOST = 400
    }
}
