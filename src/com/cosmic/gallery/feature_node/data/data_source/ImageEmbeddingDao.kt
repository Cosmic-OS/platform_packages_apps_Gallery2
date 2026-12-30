/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.cosmic.gallery.feature_node.domain.model.ImageEmbedding
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageEmbeddingDao {
    @Upsert
    suspend fun add(all: List<ImageEmbedding>)

    @Query("SELECT id, date AS changed FROM image_embeddings")
    suspend fun known(): List<Known>

    @Query("SELECT COUNT(*) FROM image_embeddings")
    fun count(): Flow<Int>

    @Query("SELECT * FROM image_embeddings")
    suspend fun all(): List<ImageEmbedding>

    @Query("DELETE FROM image_embeddings WHERE id IN (:ids)")
    suspend fun forget(ids: List<Long>)
}

/** A photo that was read already, as it was at [changed]. */
data class Known(val id: Long, val changed: Long)
