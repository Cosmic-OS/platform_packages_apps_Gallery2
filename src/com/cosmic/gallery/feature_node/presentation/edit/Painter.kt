/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.Gainmap
import android.graphics.HardwareBufferRenderer
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.HardwareBuffer
import androidx.core.graphics.createBitmap
import com.cosmic.gallery.feature_node.presentation.util.edit
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val SHADER = """
uniform shader photo;
uniform float near;
uniform float brightness;
uniform float contrast;
uniform float highlights;
uniform float shadows;
uniform float saturation;
uniform float warmth;
uniform float tint;
uniform float sharpness;
uniform float strength;
uniform float4 red;
uniform float4 green;
uniform float4 blue;

float3 at(float2 xy) {
    float4 c = photo.eval(xy);
    return c.rgb / max(c.a, 0.001);
}

half4 main(float2 xy) {
    float alpha = photo.eval(xy).a;
    float3 c = at(xy);
    if (sharpness > 0) {
        float3 around = (at(xy + float2(near, 0)) + at(xy - float2(near, 0)) + at(xy + float2(0, near)) + at(xy - float2(0, near))) * 0.25;
        c += (c - around) * sharpness * 1.6;
    }
    c = max(c, 0) * exp2(brightness * 0.9);
    float l = dot(c, float3(0.2126, 0.7152, 0.0722));
    c *= 1 + shadows * 0.8 * (1 - smoothstep(0.0, 0.6, l));
    c *= 1 + highlights * 0.4 * smoothstep(0.4, 1.0, l);
    c = (c - 0.5) * (1 + contrast * (contrast > 0 ? 0.8 : 0.6)) + 0.5;
    c *= float3(1 + 0.18 * warmth, 1, 1 - 0.18 * warmth);
    c *= float3(1 + 0.06 * tint, 1 - 0.1 * tint, 1 + 0.06 * tint);
    l = dot(c, float3(0.2126, 0.7152, 0.0722));
    c = mix(float3(l), c, 1 + saturation);
    float4 all = float4(c, 1);
    c = mix(c, float3(dot(red, all), dot(green, all), dot(blue, all)), strength);
    return half4(half3(clamp(c, 0, 1) * alpha), half(alpha));
}
"""

/** Draws a photo with all that is done to it. What is seen while editing and what is saved both come from here, so they are the same. */
class Painter {

    private val shader = RuntimeShader(SHADER)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    /**
     * Draws the photo as it is turned but not cropped, in its own size. [part] is the whole photo or a piece of it that begins at
     * [left] and [top], while the whole is [width] by [height].
     */
    fun draw(canvas: Canvas, part: Bitmap, edits: Edits, width: Int = part.width, height: Int = part.height, left: Int = 0, top: Int = 0) {
        shader.setInputShader("photo", BitmapShader(part, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        // As far apart in parts of the photo, however big it is, or a small one would look sharper than what is saved.
        shader.setFloatUniform("near", max(1f, max(width, height) / 1600f))
        fun tell(name: String, light: Light) = shader.setFloatUniform(name, edits.light[light] ?: 0f)
        tell("brightness", Light.BRIGHTNESS)
        tell("contrast", Light.CONTRAST)
        tell("highlights", Light.HIGHLIGHTS)
        tell("shadows", Light.SHADOWS)
        tell("saturation", Light.SATURATION)
        tell("warmth", Light.WARMTH)
        tell("tint", Light.TINT)
        tell("sharpness", Light.SHARPNESS)
        val mood = edits.mood?.rows
        shader.setFloatUniform("strength", if (mood == null) 0f else edits.strength)
        listOf("red", "green", "blue").forEachIndexed { i, name -> shader.setFloatUniform(name, mood?.copyOfRange(i * 4, i * 4 + 4) ?: FloatArray(4)) }
        paint.shader = shader

        canvas.save()
        canvas.concat(edits.way(width, height))
        canvas.save()
        canvas.translate(left.toFloat(), top.toFloat())
        canvas.drawRect(0f, 0f, part.width.toFloat(), part.height.toFloat(), paint)
        canvas.restore()
        canvas.restore()

        val dark = edits.light[Light.VIGNETTE] ?: 0f
        if (dark > 0) {
            val size = edits.turnedSize(width, height)
            val crop = edits.crop
            canvas.save()
            canvas.translate(crop.centerX() * size.width, crop.centerY() * size.height)
            canvas.scale(crop.width() * size.width / 2, crop.height() * size.height / 2)
            val shade = Paint().apply { shader = RadialGradient(0f, 0f, 1.42f, intArrayOf(0, 0, Color.argb(dark * 0.85f, 0f, 0f, 0f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP) }
            canvas.drawRect(-10f, -10f, 10f, 10f, shade)
            canvas.restore()
        }

        if (edits.strokes.isEmpty()) return
        canvas.save()
        canvas.concat(edits.way(width, height))
        canvas.saveLayer(null, null)
        edits.strokes.forEach { drawStroke(canvas, it, width, height) }
        canvas.restore()
        canvas.restore()
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke, width: Int, height: Int) {
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke.width * max(width, height)
            strokeJoin = Paint.Join.ROUND
            strokeCap = if (stroke.pen == Pen.MARKER) Paint.Cap.SQUARE else Paint.Cap.ROUND
            color = stroke.colour
            if (stroke.pen == Pen.MARKER) alpha = 110
            if (stroke.pen == Pen.ERASER) blendMode = BlendMode.CLEAR
        }
        val points = stroke.points
        val path = Path()
        fun x(i: Int) = points[i].x * width
        fun y(i: Int) = points[i].y * height
        path.moveTo(x(0), y(0))
        if (points.size == 1) path.lineTo(x(0) + 0.1f, y(0))
        for (i in 1 until points.size) path.quadTo(x(i - 1), y(i - 1), (x(i - 1) + x(i)) / 2, (y(i - 1) + y(i)) / 2)
        if (points.size > 1) path.lineTo(x(points.lastIndex), y(points.lastIndex))
        canvas.drawPath(path, pen)
    }
}

/** [photo] with [edits] in it, in full size. It is drawn piece by piece, as the graphics chip can't hold a big one at once. */
suspend fun paintWhole(photo: Bitmap, edits: Edits): Bitmap = withContext(Dispatchers.Default) {
    val painter = Painter()
    val size = edits.turnedSize(photo.width, photo.height)
    val x = (edits.crop.left * size.width).roundToInt()
    val y = (edits.crop.top * size.height).roundToInt()
    val width = (edits.crop.width() * size.width).roundToInt().coerceIn(1, size.width.toInt() - x)
    val height = (edits.crop.height() * size.height).roundToInt().coerceIn(1, size.height.toInt() - y)
    val space = photo.colorSpace?.takeIf { it.isWideGamut } ?: ColorSpace.get(ColorSpace.Named.SRGB)
    val done = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888, photo.hasAlpha(), space)
    val canvas = Canvas(done)
    val back = Matrix().also { edits.way(photo.width, photo.height).invert(it) }
    for (top in 0 until height step PIECE) for (left in 0 until width step PIECE) {
        ensureActive()
        val wide = min(PIECE, width - left)
        val high = min(PIECE, height - top)
        val from = RectF((x + left).toFloat(), (y + top).toFloat(), (x + left + wide).toFloat(), (y + top + high).toFloat())
        back.mapRect(from)
        // Sharpening looks a little further than the piece itself.
        val more = max(photo.width, photo.height) / 1600 + 3
        val need = Rect(floor(from.left).toInt() - more, floor(from.top).toInt() - more, ceil(from.right).toInt() + more, ceil(from.bottom).toInt() + more)
        if (!need.intersect(0, 0, photo.width, photo.height)) continue
        val part = Bitmap.createBitmap(photo, need.left, need.top, need.width(), need.height())
        val piece = onChip(wide, high, space) {
            it.translate(-(x + left).toFloat(), -(y + top).toFloat())
            painter.draw(it, part, edits, photo.width, photo.height, need.left, need.top)
        }
        canvas.drawBitmap(piece, left.toFloat(), top.toFloat(), Paint().apply { blendMode = BlendMode.SRC })
        piece.recycle()
        if (part !== photo) part.recycle()
    }
    // How much brighter than white a part can shine is a picture of its own. Drawings and moods don't change it.
    photo.gainmap?.let { gain ->
        val glow = gain.gainmapContents
        val plain = Edits(edits.turns, edits.isFlipped, edits.lean, edits.crop)
        val all = plain.turnedSize(glow.width, glow.height)
        val cut = Bitmap.createBitmap(max(1, (plain.crop.width() * all.width).roundToInt()), max(1, (plain.crop.height() * all.height).roundToInt()), Bitmap.Config.ARGB_8888)
        Canvas(cut).apply {
            translate(-plain.crop.left * all.width, -plain.crop.top * all.height)
            concat(plain.way(glow.width, glow.height))
            drawBitmap(if (glow.config == Bitmap.Config.ALPHA_8 || glow.config == Bitmap.Config.HARDWARE) glow.copy(Bitmap.Config.ARGB_8888, false) else glow, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        done.gainmap = Gainmap(gain, cut)
    }
    done
}

private const val PIECE = 2048

private suspend fun onChip(width: Int, height: Int, space: ColorSpace, draw: (Canvas) -> Unit): Bitmap {
    val node = RenderNode("piece").apply { setPosition(0, 0, width, height) }
    try {
        draw(node.beginRecording(width, height))
    } finally {
        node.endRecording()
    }
    val buffer = HardwareBuffer.create(width, height, HardwareBuffer.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
    val renderer = HardwareBufferRenderer(buffer)
    try {
        renderer.setContentRoot(node)
        suspendCancellableCoroutine { going ->
            renderer.obtainRenderRequest().setColorSpace(space).draw(Runnable::run) { result ->
                if (result.status != HardwareBufferRenderer.RenderResult.SUCCESS) going.resumeWithException(IOException("The graphics chip gave up"))
                else {
                    result.fence.awaitForever()
                    going.resume(Unit)
                }
            }
        }
        return Bitmap.wrapHardwareBuffer(buffer, space)!!.copy(Bitmap.Config.ARGB_8888, false)
    } finally {
        renderer.close()
        buffer.close()
        node.discardDisplayList()
    }
}
