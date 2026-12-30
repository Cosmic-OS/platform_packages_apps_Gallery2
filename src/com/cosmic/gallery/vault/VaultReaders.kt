/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.vault

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.bumptech.glide.Priority
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import com.github.panpf.zoomimage.subsampling.ImageSource
import java.io.InputStream
import kotlinx.coroutines.channels.Channel.Factory
import okio.Source
import okio.source

/** Lets images of the vault be shown like any other. Nothing of them is ever kept on the storage in the clear. */
class VaultLoader(private val vault: Vault) : ModelLoader<Uri, InputStream> {

    override fun handles(model: Uri) = Vault.holds(model)

    override fun buildLoadData(model: Uri, width: Int, height: Int, options: Options): ModelLoader.LoadData<InputStream> =
        ModelLoader.LoadData(ObjectKey("$model/${isSmall(width, height)}"), Fetcher(model, isSmall(width, height)))

    private fun isSmall(width: Int, height: Int) = width in 1..512 && height in 1..512

    private inner class Fetcher(private val uri: Uri, private val small: Boolean) : DataFetcher<InputStream> {

        private var file: SealedFile? = null

        override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in InputStream>) {
            try {
                file = vault.open(uri, small)
                callback.onDataReady(file!!.stream())
            } catch (e: Exception) {
                callback.onLoadFailed(e)
            }
        }

        override fun cleanup() {
            file?.close()
        }

        override fun cancel() = Unit

        override fun getDataClass() = InputStream::class.java

        // What comes from the memory is what Glide never writes to its folder.
        override fun getDataSource() = com.bumptech.glide.load.DataSource.MEMORY_CACHE
    }

    class Factory(private val context: Context) : ModelLoaderFactory<Uri, InputStream> {
        override fun build(factory: MultiModelLoaderFactory) = VaultLoader(Vault.of(context))

        override fun teardown() = Unit
    }
}

/** Lets videos of the vault be played without writing them down first. */
@OptIn(UnstableApi::class)
class VaultDataSource(private val vault: Vault) : BaseDataSource(false) {

    private var file: SealedFile? = null
    private var uri: Uri? = null
    private var position = 0L
    private var left = 0L

    override fun open(spec: DataSpec): Long {
        transferInitializing(spec)
        uri = spec.uri
        val file = vault.open(spec.uri).also { file = it }
        if (spec.position > file.size) throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        position = spec.position
        left = if (spec.length == C.LENGTH_UNSET.toLong()) file.size - position else minOf(spec.length, file.size - position)
        transferStarted(spec)
        return left
    }

    override fun read(into: ByteArray, at: Int, count: Int): Int {
        if (count == 0) return 0
        if (left == 0L) return C.RESULT_END_OF_INPUT
        val some = file!!.read(position, into, at, minOf(count.toLong(), left).toInt())
        if (some < 0) return C.RESULT_END_OF_INPUT
        position += some
        left -= some
        bytesTransferred(some)
        return some
    }

    override fun getUri() = uri

    override fun close() {
        uri = null
        file?.let {
            it.close()
            file = null
            transferEnded()
        }
    }
}

/** Lets a large photo of the vault be looked at closely, part by part. */
class VaultImageSource(private val vault: Vault, private val uri: Uri) : ImageSource {

    override val key = uri.toString()

    override fun openSource(): Source = vault.open(uri).stream().source()

    override fun equals(other: Any?) = other is VaultImageSource && other.uri == uri

    override fun hashCode() = uri.hashCode()

    override fun toString() = "VaultImageSource('$uri')"
}
