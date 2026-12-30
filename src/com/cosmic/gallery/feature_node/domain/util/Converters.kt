/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.util

import android.net.Uri
import androidx.core.net.toUri
import androidx.room.TypeConverter

object Converters {
    @TypeConverter
    fun toUri(value: String): Uri = value.toUri()

    @TypeConverter
    fun fromUri(uri: Uri): String = uri.toString()
}
