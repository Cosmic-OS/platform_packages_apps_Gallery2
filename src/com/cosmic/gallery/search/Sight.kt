/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.search

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow
import org.tensorflow.lite.Interpreter

/**
 * Tells what photos and words are about. Both become a direction, and a photo is about what is said the closer the two point the
 * same way. All of it happens on the phone.
 *
 * The work is done by SigLIP 2, which knows many languages. Its files come with the system, see [FOLDER]. If a device leaves
 * them out, photos can still be found by their names, places and days.
 */
@Singleton
class Sight @Inject constructor() {

    val isThere = listOf(PHOTO, WORDS, TABLE, SCALES, NAMES).all { File(FOLDER, it).canRead() }

    private fun open(name: String): MappedByteBuffer = RandomAccessFile(File(FOLDER, name), "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) }

    private fun work(name: String) = Interpreter(open(name), Interpreter.Options().setNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)))

    /** Looks at photos. To be closed when all are seen, it takes a good deal of memory. */
    fun photos() = Eye()

    inner class Eye internal constructor() : Closeable {
        private val work = work(PHOTO)
        private val pixels = IntArray(SIDE * SIDE)
        private val input = ByteBuffer.allocateDirect(SIDE * SIDE * 3 * 4).order(ByteOrder.nativeOrder())
        private val output = Array(1) { FloatArray(SIZE) }
        private val square = createBitmap(SIDE, SIDE)
        private val canvas = Canvas(square)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        /** The whole of [photo] is squeezed into a square: that is how the model has learnt to see. */
        fun look(photo: Bitmap): FloatArray {
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(photo, null, Rect(0, 0, SIDE, SIDE), paint)
            square.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
            input.rewind()
            for (pixel in pixels) {
                input.putFloat((pixel shr 16 and 0xFF) / 127.5f - 1)
                input.putFloat((pixel shr 8 and 0xFF) / 127.5f - 1)
                input.putFloat((pixel and 0xFF) / 127.5f - 1)
            }
            input.rewind()
            work.run(input, output)
            return output[0]
        }

        override fun close() = work.close()
    }

    /** What is needed for words. It stays until [rest] is called, as whoever searches once often does so again. */
    private class Ear(val work: Interpreter, val words: Words, val table: ByteBuffer, val scales: ByteBuffer) {
        val least = scales.getFloat(0)
        val step = (scales.getFloat(4) - least) / 255
    }

    private var ear: Ear? = null

    /** The direction of what [text] says. */
    @Synchronized
    fun hear(text: String): FloatArray {
        val ear = ear ?: Ear(work(WORDS), Words(open(NAMES)), open(TABLE), open(SCALES).order(ByteOrder.LITTLE_ENDIAN)).also { ear = it }
        val input = ByteBuffer.allocateDirect(LENGTH * SIZE * 4).order(ByteOrder.nativeOrder())
        for (token in ear.words.split(text, LENGTH)) {
            // Of each row two numbers share a byte, and 32 a scale.
            for (i in 0 until SIZE) {
                val both = ear.table.get(token * (SIZE / 2) + i / 2).toInt()
                val number = (if (i % 2 == 0) both and 15 else both shr 4 and 15) - 8
                val scale = ear.scales.get(8 + token * (SIZE / 32) + i / 32).toInt() and 0xFF
                input.putFloat(number * 2f.pow(ear.least + scale * ear.step))
            }
        }
        input.rewind()
        val output = Array(1) { FloatArray(SIZE) }
        ear.work.run(input, output)
        return output[0]
    }

    @Synchronized
    fun rest() {
        ear?.work?.close()
        ear = null
    }

    companion object {
        private const val FOLDER = "/product/etc/gallery"
        private const val PHOTO = "photo.tflite"
        private const val WORDS = "words.tflite"
        private const val TABLE = "table.bin"
        private const val SCALES = "scales.bin"
        private const val NAMES = "words.bin"
        private const val SIDE = 256
        const val SIZE = 768
        private const val LENGTH = 64
    }
}

/**
 * Splits a text into the pieces the model knows. [names] has them one after the other, each after a byte with its length. The
 * lower the number of a piece, the earlier two halves are joined to it.
 */
class Words(private val names: ByteBuffer) {

    private val numbers = HashMap<String, Int>(400_000)

    init {
        val bytes = ByteArray(255)
        var number = 0
        while (names.hasRemaining()) {
            val length = names.get().toInt() and 0xFF
            names.get(bytes, 0, length)
            if (length > 0) numbers[String(bytes, 0, length, Charsets.UTF_8)] = number
            number++
        }
    }

    /** Always [length] numbers: those of the text, one that ends it, and zeros. What doesn't fit is left out. */
    fun split(text: String, length: Int): IntArray {
        val parts = text.trim().lowercase(Locale.ROOT).replace(' ', '\u2581').codePoints().toArray().mapTo(ArrayList()) { String(Character.toChars(it)) }
        while (true) {
            var best = Int.MAX_VALUE
            var at = -1
            for (i in 0 until parts.size - 1) {
                val number = numbers[parts[i] + parts[i + 1]] ?: continue
                if (number < best) {
                    best = number
                    at = i
                }
            }
            if (at < 0) break
            parts[at] += parts.removeAt(at + 1)
        }
        val found = parts.flatMap { part -> numbers[part]?.let(::listOf) ?: part.encodeToByteArray().map { FIRST_BYTE + (it.toInt() and 0xFF) } }
        return IntArray(length) { if (it < minOf(found.size, length - 1)) found[it] else if (it == minOf(found.size, length - 1)) END else 0 }
    }

    private companion object {
        const val END = 1
        const val FIRST_BYTE = 217
    }
}
