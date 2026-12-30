/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.data.data_source

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.cosmic.gallery.feature_node.domain.model.HiddenAlbum
import kotlinx.coroutines.flow.Flow

@Dao
interface HiddenAlbumDao {
    @Query("SELECT id FROM hidden_albums")
    fun getHidden(): Flow<List<Long>>

    @Upsert
    suspend fun hide(album: HiddenAlbum)

    @Delete
    suspend fun show(album: HiddenAlbum)
}
