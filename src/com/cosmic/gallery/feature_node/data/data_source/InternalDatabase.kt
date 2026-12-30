/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.cosmic.gallery.feature_node.domain.model.AlbumThumbnail
import com.cosmic.gallery.feature_node.domain.model.HiddenAlbum
import com.cosmic.gallery.feature_node.domain.model.ImageEmbedding
import com.cosmic.gallery.feature_node.domain.model.LockedAlbum
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import com.cosmic.gallery.feature_node.domain.model.PinnedAlbum
import com.cosmic.gallery.feature_node.domain.util.Converters

/** What the gallery knows beyond what the phone's storage does. All of it can be made again, but for what albums were chosen for. */
@Database(
    entities = [
        PinnedAlbum::class,
        LockedAlbum::class,
        HiddenAlbum::class,
        AlbumThumbnail::class,
        MediaMetadata::class,
        ImageEmbedding::class,
    ],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class InternalDatabase : RoomDatabase() {

    abstract fun getPinnedDao(): PinnedDao

    abstract fun getLockedAlbumDao(): LockedAlbumDao

    abstract fun getHiddenAlbumDao(): HiddenAlbumDao

    abstract fun getAlbumThumbnailDao(): AlbumThumbnailDao

    abstract fun getMetadataDao(): MetadataDao

    abstract fun getImageEmbeddingDao(): ImageEmbeddingDao

    companion object {
        const val NAME = "gallery.db"
    }
}
