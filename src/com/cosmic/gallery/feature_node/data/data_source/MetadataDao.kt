/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import kotlinx.coroutines.flow.Flow

@Dao
interface MetadataDao {
    @Upsert
    suspend fun add(all: List<MediaMetadata>)

    @Query("SELECT mediaId AS id, changed FROM media_metadata")
    suspend fun known(): List<Known>

    @Query("SELECT * FROM media_metadata")
    fun getAll(): Flow<List<MediaMetadata>>

    @Query("SELECT * FROM media_metadata WHERE mediaId = :id")
    fun get(id: Long): Flow<MediaMetadata?>

    @Query("UPDATE media_metadata SET imageDescription = :text WHERE mediaId = :id")
    suspend fun describe(id: Long, text: String)

    @Query("DELETE FROM media_metadata WHERE mediaId IN (:ids)")
    suspend fun forget(ids: List<Long>)
}
