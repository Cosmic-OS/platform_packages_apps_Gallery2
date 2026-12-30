/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.vault

import androidx.compose.ui.graphics.vector.path
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * A file that is sealed piece by piece, so that any part of it can be read without the rest: a long video can be played and
 * skipped through without ever being written down in the clear.
 *
 * It begins with [MARK] and a salt. The salt and the key of the vault give the key of this one file, and so the number of a
 * piece is enough to never use one key twice for the same place. The last piece is sealed as such; a file that was cut short
 * doesn't open.
 */
class SealedFile(file: File, vaultKey: SecretKey) : Closeable {

    private val file = RandomAccessFile(file, "r")
    private val key: SecretKey
    private val pieces: Int
    private val cipher = Cipher.getInstance(AES)
    private val sealed = ByteArray(PIECE + TAG)
    private val plain = ByteArray(PIECE)
    private var open = -1
    private var length = 0

    val size: Long

    init {
        try {
            val head = ByteArray(HEAD)
            this.file.readFully(head)
            if (!head.copyOf(MARK.size).contentEquals(MARK)) throw IOException("Not a sealed file")
            key = keyOf(vaultKey, head.copyOfRange(MARK.size, HEAD))
            val all = this.file.length() - HEAD
            pieces = ((all + PIECE + TAG - 1) / (PIECE + TAG)).toInt()
            size = all - pieces.toLong() * TAG
            if (pieces == 0 || size < 0) throw IOException("Cut short")
        } catch (e: Exception) {
            this.file.close()
            throw e
        }
    }

    /** Reads up to [count] bytes from [position] on; -1 at the end. */
    @Synchronized
    fun read(position: Long, into: ByteArray, at: Int, count: Int): Int {
        if (count == 0) return 0
        if (position >= size) return -1
        openPiece((position / PIECE).toInt())
        val from = (position % PIECE).toInt()
        val some = minOf(count, length - from)
        plain.copyInto(into, at, from, from + some)
        return some
    }

    private fun openPiece(piece: Int) {
        if (piece == open) return
        open = -1
        file.seek(HEAD + piece.toLong() * (PIECE + TAG))
        val here = minOf((PIECE + TAG).toLong(), file.length() - file.filePointer).toInt()
        file.readFully(sealed, 0, here)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG * 8, nonce(piece, piece == pieces - 1)))
        try {
            length = cipher.doFinal(sealed, 0, here, plain)
        } catch (e: GeneralSecurityException) {
            throw IOException("Can't be opened", e)
        }
        open = piece
    }

    fun stream(): InputStream = object : InputStream() {
        private var position = 0L
        private var marked = 0L

        override fun read(): Int = ByteArray(1).let { if (read(it, 0, 1) < 0) -1 else it[0].toInt() and 0xFF }

        override fun read(into: ByteArray, at: Int, count: Int): Int = this@SealedFile.read(position, into, at, count).also { if (it > 0) position += it }

        override fun skip(count: Long): Long = count.coerceIn(0, size - position).also { position += it }

        override fun available() = (size - position).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        override fun markSupported() = true

        override fun mark(limit: Int) {
            marked = position
        }

        override fun reset() {
            position = marked
        }

        override fun close() = this@SealedFile.close()
    }

    override fun close() {
        file.close()
        plain.fill(0)
        open = -1
    }

    companion object {
        private const val AES = "AES/GCM/NoPadding"
        private const val PIECE = 64 * 1024
        private const val TAG = 16
        private val MARK = byteArrayOf('C'.code.toByte(), 'S'.code.toByte(), 'F'.code.toByte(), 1)
        private val HEAD = MARK.size + 16

        private fun keyOf(vaultKey: SecretKey, salt: ByteArray): SecretKey =
            SecretKeySpec(Mac.getInstance("HmacSHA256").run { init(vaultKey); doFinal(salt) }, "AES")

        private fun nonce(piece: Int, isLast: Boolean): ByteArray = ByteBuffer.allocate(12).put(7, if (isLast) 1 else 0).putInt(8, piece).array()

        /** Seals all of [from] as [file], which is there only once all of it is. */
        fun write(file: File, vaultKey: SecretKey, from: InputStream, onProgress: (Long) -> Unit = {}) {
            val unfinished = File(file.path + ".new")
            try {
                FileOutputStream(unfinished).use { out ->
                    val salt = ByteArray(16).also(SecureRandom()::nextBytes)
                    val key = keyOf(vaultKey, salt)
                    val cipher = Cipher.getInstance(AES)
                    out.write(MARK)
                    out.write(salt)
                    var now = ByteArray(PIECE)
                    var next = ByteArray(PIECE)
                    var length = from.readNBytes(now, 0, PIECE)
                    var piece = 0
                    var done = 0L
                    while (true) {
                        val after = if (length < PIECE) 0 else from.readNBytes(next, 0, PIECE)
                        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG * 8, nonce(piece++, after == 0)))
                        out.write(cipher.doFinal(now, 0, length))
                        done += length
                        onProgress(done)
                        if (after == 0) break
                        now = next.also { next = now }
                        length = after
                    }
                    out.fd.sync()
                }
                if (!unfinished.renameTo(file)) throw IOException("Can't be put in place")
            } finally {
                unfinished.delete()
            }
        }
    }
}
