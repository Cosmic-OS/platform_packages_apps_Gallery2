/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** An album that is shown nowhere, and neither is what is in it. */
@Entity(tableName = "hidden_albums")
data class HiddenAlbum(@PrimaryKey val id: Long)
