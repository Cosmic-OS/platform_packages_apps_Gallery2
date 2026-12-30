/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.vault

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import android.util.Size
import androidx.core.content.contentValuesOf
import com.cosmic.gallery.core.openOriginal
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.util.isVideo
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The locked folder, for what only whoever can unlock the phone should see. Its files are in the app's own folder, sealed, with
 * a key that is itself sealed by the phone's key store: copied to somewhere else they are of no use.
 *
 * Of each photo there are three files: the photo, a small picture of it, and what was known about it. Without the last one it
 * was never finished and is swept up. Nothing about them is in the database.
 */
@Singleton
class Vault @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val folder = File(context.filesDir, "vault")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = Mutex()
    private val state = MutableStateFlow<List<UriMedia>?>(null)
    private val going = MutableStateFlow<Float?>(null)
    private val sealed = MutableStateFlow<List<Uri>>(emptyList())

    /** What is in it, the newest first; null until that is known. */
    val photos: StateFlow<List<UriMedia>?> = state

    /** How much of what is being put in or taken out is done, from 0 to 1; null if nothing is. */
    val progress: StateFlow<Float?> = going

    /** What was put in and still is where it was too, until the user is asked whether it can go from there. */
    val added: StateFlow<List<Uri>> = sealed

    fun wasAsked() {
        sealed.value = emptyList()
    }

    private val key: SecretKey by lazy { readKey() }

    init {
        scope.launch { busy.withLock { load() } }
    }

    private fun file(id: Long, kind: String) = File(folder, "$id.$kind")

    private fun load() {
        val files = folder.listFiles().orEmpty()
        val whole = files.filter { it.extension == INFO }.mapNotNullTo(HashSet()) { it.nameWithoutExtension.toLongOrNull() }
        files.filter { it.name != KEY && it.nameWithoutExtension.toLongOrNull() !in whole }.forEach(File::delete)
        state.value = whole.mapNotNull { id ->
            runCatching { SealedFile(file(id, INFO), key).use { Json.decodeFromString<UriMedia>(it.stream().readBytes().decodeToString()) } }
                .onFailure { Log.w(TAG, "Can't open $id of the vault", it) }
                .getOrNull()
        }.sortedByDescending { it.definedTimestamp }
    }

    /** Puts [media] in. What stood in the phone's storage stays there until the user agrees to delete it, see [added]. */
    fun add(media: List<UriMedia>) = work(media) { one, onProgress ->
        // Also counts what is there and can't be opened, so that nothing is ever written over.
        val id = (folder.listFiles().orEmpty().mapNotNull { it.nameWithoutExtension.toLongOrNull() }.maxOrNull() ?: 0L) + 1
        context.openOriginal(one.uri).use { from ->
            SealedFile.write(file(id, PHOTO), key, from) { onProgress(it.toFloat() / one.size.coerceAtLeast(1)) }
        }
        runCatching { context.contentResolver.loadThumbnail(one.uri, Size(SMALL_SIDE, SMALL_SIDE), null) }.getOrNull()?.let { small ->
            val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
            SealedFile.write(file(id, SMALL), key, bytes.inputStream())
        }
        val kept = one.copy(id = -FIRST_ID - id, uri = Uri.Builder().scheme(SCHEME).authority("photo").appendPath(id.toString()).build(), albumID = ALBUM, favorite = 0, trashed = 0)
        SealedFile.write(file(id, INFO), key, Json.encodeToString(kept).encodeToByteArray().inputStream())
        state.update { (it.orEmpty() + kept).sortedByDescending { photo -> photo.definedTimestamp } }
        one.uri
    }.also { job -> scope.launch { val done = job.await(); sealed.update { it + done.filter { uri -> uri.authority == MediaStore.AUTHORITY } } } }

    /** Puts [media] back where it was, if that is a folder where photos may be. */
    fun giveBack(media: List<UriMedia>) = work(media) { one, onProgress ->
        val resolver = context.contentResolver
        val home = one.relativePath.substringBefore('/')
        val at = if (one.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val allowed = if (one.isVideo) listOf(Environment.DIRECTORY_DCIM, Environment.DIRECTORY_MOVIES, Environment.DIRECTORY_PICTURES) else listOf(Environment.DIRECTORY_DCIM, Environment.DIRECTORY_PICTURES)
        val made = resolver.insert(
            at,
            contentValuesOf(
                MediaColumns.DISPLAY_NAME to one.label,
                MediaColumns.MIME_TYPE to one.mimeType,
                MediaColumns.RELATIVE_PATH to if (home in allowed) one.relativePath else Environment.DIRECTORY_PICTURES,
                MediaColumns.IS_PENDING to 1,
            ),
        ) ?: throw IOException("No room for ${one.id}")
        try {
            SealedFile(file(idOf(one.uri), PHOTO), key).use { from ->
                ParcelFileDescriptor.AutoCloseOutputStream(resolver.openFileDescriptor(made, "w")!!).use { out ->
                    val some = ByteArray(1 shl 16)
                    var done = 0L
                    while (true) {
                        val count = from.read(done, some, 0, some.size)
                        if (count < 0) break
                        out.write(some, 0, count)
                        done += count
                        onProgress(done.toFloat() / from.size)
                    }
                    // What was sealed is deleted next.
                    out.fd.sync()
                }
            }
            // The day it was taken is often only known from the file itself.
            resolver.query(made, arrayOf(MediaColumns.DATA), null, null, null)?.use { if (it.moveToFirst()) File(it.getString(0)).setLastModified(one.timestamp * 1000) }
            resolver.update(made, contentValuesOf(MediaColumns.IS_PENDING to 0), null, null)
        } catch (e: Exception) {
            resolver.delete(made, null, null)
            throw e
        }
        forget(one)
        made
    }

    fun delete(media: List<UriMedia>) = work(media) { one, _ -> forget(one).let { one.uri } }

    private fun forget(media: UriMedia) {
        val id = idOf(media.uri)
        listOf(INFO, SMALL, PHOTO).forEach { file(id, it).delete() }
        state.update { all -> all?.filter { it.id != media.id } }
    }

    /** Does [what] with one after the other, also when the page is left meanwhile, and tells which of them it worked for. */
    private fun work(media: List<UriMedia>, what: suspend (UriMedia, (Float) -> Unit) -> Uri): Deferred<List<Uri>> = scope.async {
        busy.withLock {
            if (state.value == null) load()
            going.value = 0f
            try {
                media.mapIndexedNotNull { i, one ->
                    runCatching { what(one) { part -> going.value = (i + part.coerceIn(0f, 1f)) / media.size } }
                        .onFailure { Log.w(TAG, "Something in the vault went wrong", it) }
                        .getOrNull()
                }
            } finally {
                going.value = null
            }
        }
    }

    /** The photo or video at [uri], or, if [small] will do and there is one, the small picture of it. */
    fun open(uri: Uri, small: Boolean = false): SealedFile {
        val id = idOf(uri)
        return SealedFile(file(id, SMALL).takeIf { small && it.exists() } ?: file(id, PHOTO), key)
    }

    private fun readKey(): SecretKey {
        folder.mkdirs()
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val file = File(folder, KEY)
        if (file.exists()) {
            val bytes = file.readBytes()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, store.getKey(KEY_NAME, null) ?: throw IOException("The key store has forgotten the vault"), GCMParameterSpec(128, bytes, 0, 12))
            return SecretKeySpec(cipher.doFinal(bytes, 12, bytes.size - 12), "HmacSHA256")
        }
        val outer = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(KEY_NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
        val inner = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, outer) }
        val unfinished = File(folder, "$KEY.new")
        FileOutputStream(unfinished).use {
            it.write(cipher.iv + cipher.doFinal(inner))
            it.fd.sync()
        }
        if (!unfinished.renameTo(file)) throw IOException("The key can't be kept")
        return SecretKeySpec(inner, "HmacSHA256")
    }

    companion object {
        const val SCHEME = "vault"
        private const val TAG = "Vault"
        private const val ALBUM = -98L
        private const val FIRST_ID = 1_000_000_000_000L
        private const val KEY = "key"
        private const val KEY_NAME = "vault"
        private const val PHOTO = "photo"
        private const val SMALL = "small"
        private const val INFO = "info"
        private const val SMALL_SIDE = 512

        fun holds(uri: Uri) = uri.scheme == SCHEME

        private fun idOf(uri: Uri) = uri.lastPathSegment!!.toLong()

        fun of(context: Context): Vault = EntryPointAccessors.fromApplication(context.applicationContext, Door::class.java).vault()
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Door {
        fun vault(): Vault
    }
}
