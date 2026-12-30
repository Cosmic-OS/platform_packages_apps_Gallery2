/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.util

import android.content.Context
import android.net.Uri
import android.system.Os
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The moment around a photo that some cameras put behind it: a video from [start] of the file, [length] long. */
class Clip(val start: Long, val length: Long) {

    companion object {
        private val IS_MOVING = Regex("""(MotionPhoto|MicroVideo)(=["']|>)1""")
        private val OLD = Regex("""MicroVideoOffset(?:=["']|>)(\d+)""")
        private val ITEM = Regex("""<\w+:Item\b[^>]*>""")
        private val LENGTH = Regex("""Item:Length=["'](\d+)""")

        fun isTold(xmp: String) = IS_MOVING.containsMatchIn(xmp)

        suspend fun find(context: Context, uri: Uri): Clip? = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { file ->
                    val told = ExifInterface(file.fileDescriptor).getAttributeBytes(ExifInterface.TAG_XMP)?.decodeToString() ?: return@use null
                    if (!isTold(told)) return@use null
                    val length = ITEM.findAll(told).map { it.value }.firstOrNull { "MotionPhoto" in it }?.let { LENGTH.find(it) } ?: OLD.find(told)
                    val size = length?.groupValues?.get(1)?.toLongOrNull() ?: return@use null
                    val start = file.statSize - size
                    // A video says so in its fifth to eighth byte. If it was cut off by another app there is none.
                    val head = ByteArray(4)
                    if (start <= 0 || Os.pread(file.fileDescriptor, head, 0, 4, start + 4) != 4 || head.decodeToString() != "ftyp") return@use null
                    Clip(start, size)
                }
            } catch (e: Exception) {
                Log.w("Clip", "Can't look for a clip", e)
                null
            }
        }
    }
}
