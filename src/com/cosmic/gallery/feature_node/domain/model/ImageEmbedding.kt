/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What a photo is about, as the direction it points to among everything photos can be about. Each number of [direction] is one
 * byte: that finds the same photos as four would. The photo was last changed at [date]; if that differs it is looked at again.
 */
@Entity(tableName = "image_embeddings")
class ImageEmbedding(@PrimaryKey val id: Long, val date: Long, val direction: ByteArray) {

    companion object {
        fun of(id: Long, date: Long, numbers: FloatArray): ImageEmbedding {
            val most = numbers.maxOf { abs(it) }.coerceAtLeast(1e-9f)
            return ImageEmbedding(id, date, ByteArray(numbers.size) { (numbers[it] / most * 127).roundToInt().toByte() })
        }
    }
}
