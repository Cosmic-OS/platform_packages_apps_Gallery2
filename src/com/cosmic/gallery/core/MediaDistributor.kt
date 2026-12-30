/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.cosmic.gallery.core.workers.METADATA_WORK
import com.cosmic.gallery.core.workers.PROGRESS
import com.cosmic.gallery.feature_node.data.data_source.PhoneStorage
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.AlbumState
import com.cosmic.gallery.feature_node.domain.model.LocationMedia
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.model.MediaMetadataState
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.MediaOrder
import com.cosmic.gallery.feature_node.domain.util.isFavorite
import com.cosmic.gallery.feature_node.presentation.main.open
import com.cosmic.gallery.feature_node.presentation.util.mapMediaToItem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.HashSet
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

val LocalMediaDistributor = staticCompositionLocalOf<MediaDistributor> { error("Not in the gallery") }

/** Keeps what all pages show. There is one list of photos; the pages are different looks at it. */
@Singleton
class MediaDistributor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    storage: PhoneStorage,
    private val repository: MediaRepository,
    workManager: WorkManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val hasPermission = MutableStateFlow(false)

    private fun <T> Flow<T>.kept(first: T, started: SharingStarted = SharingStarted.WhileSubscribed(5_000)) = stateIn(scope, started, first)

    private fun allowed(flow: Flow<List<UriMedia>>) = hasPermission.flatMapLatest { if (it) flow else flowOf(emptyList()) }

    /** Every photo and video outside the bin and the vault, also those of hidden albums; null until they are known. */
    val everything: SharedFlow<List<UriMedia>> = allowed(storage.photos).shareIn(scope, SharingStarted.WhileSubscribed(5_000), 1)

    private val hidden = repository.getHiddenAlbums().map { it.toHashSet() }.distinctUntilChanged()
    private val locked = repository.getLockedAlbums().map { all -> all.mapTo(HashSet()) { it.id } }.distinctUntilChanged()

    /** All but what is in hidden albums. */
    val visible: Flow<List<UriMedia>> = combine(everything, hidden) { media, hidden -> if (hidden.isEmpty()) media else media.filter { it.albumID !in hidden } }

    /** All that may be come across, also by whoever can't open the locked albums. */
    val open: Flow<List<UriMedia>> = combine(visible, locked) { media, locked -> if (locked.isEmpty()) media else media.filter { it.albumID !in locked } }

    private val byMonth = Settings.Misc.getGroupByMonth(context)
    private val similar = Settings.Misc.getGroupSimilar(context)

    val timelineMediaFlow: StateFlow<MediaState<UriMedia>> = combine(open, byMonth, similar) { media, byMonth, similar ->
        mapMediaToItem(MediaOrder.Default.sortMedia(media), groupByMonth = byMonth, groupSimilarMedia = similar)
    }.kept(MediaState(), SharingStarted.Eagerly)

    val favoritesMediaFlow: StateFlow<MediaState<UriMedia>> = open.map { all -> mapMediaToItem(MediaOrder.Default.sortMedia(all.filter { it.isFavorite })) }.kept(MediaState())

    val trashMediaFlow: StateFlow<MediaState<UriMedia>> = allowed(storage.bin).map { mapMediaToItem(it) }.kept(MediaState())

    /** Also has the hidden ones, in [AlbumState.albumsWithBlacklisted]. */
    val albumsFlow: StateFlow<AlbumState> = combine(
        combine(everything, repository.getAlbumThumbnails(), Settings.Album.getLastSort(context)) { media, covers, sort ->
            val cover = covers.associate { it.albumId to it.thumbnailUri }
            sort.order.sortAlbums(media.albums()).map { album -> cover[album.id]?.let { album.copy(uri = it) } ?: album }
        },
        repository.getPinnedAlbums(),
        locked,
        hidden,
    ) { albums, pinned, locked, hidden ->
        val ofPinned = pinned.mapTo(HashSet()) { it.id }
        val all = albums.map { it.copy(isPinned = it.id in ofPinned, isLocked = it.id in locked) }
        val shown = all.filter { it.id !in hidden }
        val (first, others) = shown.partition { it.isPinned }
        AlbumState(shown, all, others, first, isLoading = false)
    }.kept(AlbumState(), SharingStarted.Eagerly)

    fun albumTimelineMediaFlow(id: Long): StateFlow<MediaState<UriMedia>> =
        combine(everything, Settings.Album.getAlbumMediaSortFlow(context), byMonth, similar) { media, sort, byMonth, similar ->
            mapMediaToItem(sort.order.sortMedia(media.filter { it.albumID == id }), groupByMonth = byMonth, groupSimilarMedia = similar)
        }.kept(MediaState())

    val metadataFlow: StateFlow<MediaMetadataState> = combine(repository.getMetadata(), workManager.getWorkInfosForUniqueWorkFlow(METADATA_WORK)) { all, work ->
        val going = work.firstOrNull { it.state == WorkInfo.State.RUNNING }
        MediaMetadataState(all.associateBy { it.mediaId }, going != null, going?.progress?.getInt(PROGRESS, 0) ?: 0)
    }.kept(MediaMetadataState())

    /** The newest photo of each place, the place with the newest first. */
    val locationsMediaFlow: Flow<List<LocationMedia>> = combine(repository.getMetadata(), timelineMediaFlow) { all, timeline ->
        val at = all.filter { it.gpsLocationNameCity != null && it.gpsLocationNameCountry != null }.associate { it.mediaId to (it.gpsLocationNameCity!! to it.gpsLocationNameCountry!!) }
        timeline.media.filter { it.id in at }.distinctBy { at[it.id] }.map { LocationMedia(it, at.getValue(it.id).first, at.getValue(it.id).second) }
    }.flowOn(Dispatchers.Default)

    fun locationBasedMedia(city: String, country: String): Flow<MediaState<UriMedia>> = combine(repository.getMetadata(), timelineMediaFlow) { all, timeline ->
        val there = all.filter { it.gpsLocationNameCity == city && it.gpsLocationNameCountry == country }.mapTo(HashSet()) { it.mediaId }
        mapMediaToItem(timeline.media.filter { it.id in there })
    }
}
