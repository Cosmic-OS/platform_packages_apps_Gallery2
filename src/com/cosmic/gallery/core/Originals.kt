/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What is really in the photo at [uri], with the place it was taken at if that may be read. */
fun Context.openOriginal(uri: Uri): InputStream = try {
    contentResolver.openInputStream(if (uri.authority == MediaStore.AUTHORITY) MediaStore.setRequireOriginal(uri) else uri)
} catch (e: UnsupportedOperationException) {
    contentResolver.openInputStream(uri)
} catch (e: SecurityException) {
    contentResolver.openInputStream(uri)
} ?: throw IOException("Nothing there")

/** Keeps photos as they were before they were edited, so that every edit can be taken back. */
@Singleton
class Originals @Inject constructor(@param:ApplicationContext private val context: Context) {

    // The numbers of photos only mean something until the phone's list of them is made anew.
    private val folder: File
        get() {
            val all = File(context.filesDir, "originals")
            val now = File(all, Integer.toHexString(MediaStore.getVersion(context).hashCode()))
            if (!now.isDirectory) {
                all.deleteRecursively()
                now.mkdirs()
            }
            return now
        }

    fun has(id: Long) = File(folder, "$id").exists()

    /** Keeps the photo at [uri], unless an earlier edit already did. */
    suspend fun keep(id: Long, uri: Uri) = withContext(Dispatchers.IO) {
        val file = File(folder, "$id")
        if (file.exists()) return@withContext
        val unfinished = File(folder, "$id.new")
        context.openOriginal(uri).use { from -> unfinished.outputStream().use { from.copyTo(it) } }
        if (!unfinished.renameTo(file)) throw IOException("The original can't be kept")
    }

    suspend fun bringBack(id: Long, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val file = File(folder, "$id")
        try {
            file.inputStream().use { from -> (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Can't write")).use { from.copyTo(it) } }
            file.delete()
        } catch (e: IOException) {
            Log.w("Originals", "Can't bring $id back", e)
            false
        }
    }

    /** Forgets those of photos that weren't [there] for a month. They may be on a card that is out just now. */
    fun sweep(there: Set<Long>) {
        val now = System.currentTimeMillis()
        val all = folder.listFiles().orEmpty()
        all.filter { it.extension == "new" && now - it.lastModified() > 3_600_000 }.forEach(File::delete)
        all.filter { it.name.toLongOrNull() != null }.forEach {
            val missed = File(folder, "${it.name}.missed")
            if (it.name.toLong() in there) missed.delete()
            else if (!missed.exists()) missed.createNewFile()
            else if (now - missed.lastModified() > 30L * 24 * 3_600_000) it.delete().also { missed.delete() }
        }
    }
}
