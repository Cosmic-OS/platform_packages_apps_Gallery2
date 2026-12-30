/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as Outline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.cosmic.gallery.feature_node.presentation.util.edit
import com.cosmic.gallery.ui.theme.LocalLook
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class DrawWith(val pen: Pen, val colour: Int, val width: Float)

/** The photo as it will be. With [draw] a finger draws on it. */
@Composable
fun Picture(photo: Bitmap, edits: Edits, draw: DrawWith?, onEdit: (Edits) -> Unit) {
    val painter = remember { Painter() }
    var line by remember { mutableStateOf<List<PointF>>(emptyList()) }
    val now by rememberUpdatedState(edits)
    val with by rememberUpdatedState(draw)
    val size = edits.turnedSize(photo.width, photo.height)
    val wide = edits.crop.width() * size.width
    val high = edits.crop.height() * size.height
    Canvas(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .wrapContentSize()
            .aspectRatio(wide / high)
            .clipToBounds()
            .pointerInput(photo, draw != null) {
                if (draw == null) return@pointerInput
                fun place(at: Offset): PointF {
                    val whole = now.turnedSize(photo.width, photo.height)
                    val point = floatArrayOf((now.crop.left + at.x / this.size.width * now.crop.width()) * whole.width, (now.crop.top + at.y / this.size.height * now.crop.height()) * whole.height)
                    Matrix().also { now.way(photo.width, photo.height).invert(it) }.mapPoints(point)
                    return PointF(point[0] / photo.width, point[1] / photo.height)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    line = listOf(place(down.position))
                    val isWhole = drag(down.id) { change ->
                        change.consume()
                        line = line + change.historical.map { place(it.position) } + place(change.position)
                    }
                    val by = with
                    if (isWhole && by != null) onEdit(now.copy(strokes = now.strokes + Stroke(by.pen, by.colour, by.width, line)))
                    line = emptyList()
                }
            },
    ) {
        val fit = this.size.width / wide
        val shown = if (line.isEmpty() || draw == null) edits else edits.copy(strokes = edits.strokes + Stroke(draw.pen, draw.colour, draw.width, line))
        withTransform({
            scale(fit, fit, Offset.Zero)
            translate(-edits.crop.left * size.width, -edits.crop.top * size.height)
        }) { drawIntoCanvas { painter.draw(it.nativeCanvas, photo, shown) } }
    }
}

private const val LEAST = 0.08f

/** The whole photo with a frame around what stays. The frame can be moved, and pulled at its sides and corners. */
@Composable
fun CropPicture(photo: Bitmap, edits: Edits, shape: Float?, onShow: (Edits) -> Unit, onDone: () -> Unit) {
    val painter = remember { Painter() }
    val now by rememberUpdatedState(edits)
    val size = edits.turnedSize(photo.width, photo.height)
    val accent = LocalLook.current.accent
    var isHeld by remember { mutableStateOf(false) }
    Canvas(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .wrapContentSize()
            .aspectRatio(size.width / size.height)
            .pointerInput(photo, shape) {
                val near = 34.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = now.crop
                    val (width, height) = this@pointerInput.size.let { it.width.toFloat() to it.height.toFloat() }
                    val x = down.position.x
                    val y = down.position.y
                    fun side(at: Float, first: Float, last: Float) = if (abs(at - first) < near && abs(at - first) <= abs(at - last)) -1 else if (abs(at - last) < near) 1 else 0
                    var acrossSide = side(x, start.left * width, start.right * width)
                    var downSide = side(y, start.top * height, start.bottom * height)
                    // A frame that keeps its shape can only be pulled at a corner.
                    if (shape != null && (acrossSide != 0) != (downSide != 0)) {
                        if (acrossSide == 0) acrossSide = if (x < start.centerX() * width) -1 else 1 else downSide = if (y < start.centerY() * height) -1 else 1
                    }
                    down.consume()
                    isHeld = true
                    var gone = Offset.Zero
                    drag(down.id) { change ->
                        gone += change.positionChange()
                        change.consume()
                        val dx = gone.x / width
                        val dy = gone.y / height
                        val next = RectF(start)
                        if (acrossSide == 0 && downSide == 0) next.offset(dx.coerceIn(-start.left, 1 - start.right), dy.coerceIn(-start.top, 1 - start.bottom))
                        else {
                            if (acrossSide < 0) next.left = (start.left + dx).coerceIn(0f, start.right - LEAST)
                            if (acrossSide > 0) next.right = (start.right + dx).coerceIn(start.left + LEAST, 1f)
                            if (downSide < 0) next.top = (start.top + dy).coerceIn(0f, start.bottom - LEAST)
                            if (downSide > 0) next.bottom = (start.bottom + dy).coerceIn(start.top + LEAST, 1f)
                            if (shape != null) {
                                // As much of both ways as the shape allows, from the corner across.
                                val slope = start.height() / start.width()
                                val wide = min(max(next.width(), next.height() / slope), min(if (acrossSide < 0) start.right else 1 - start.left, (if (downSide < 0) start.bottom else 1 - start.top) / slope))
                                if (acrossSide < 0) next.left = start.right - wide else next.right = start.left + wide
                                if (downSide < 0) next.top = start.bottom - wide * slope else next.bottom = start.top + wide * slope
                            }
                        }
                        onShow(now.copy(crop = next))
                    }
                    isHeld = false
                    onDone()
                }
            },
    ) {
        val fit = this.size.width / size.width
        clipRect { scale(fit, fit, Offset.Zero) { drawIntoCanvas { painter.draw(it.nativeCanvas, photo, edits) } } }
        val frame = Rect(edits.crop.left * this.size.width, edits.crop.top * this.size.height, edits.crop.right * this.size.width, edits.crop.bottom * this.size.height)
        clipRect(frame.left, frame.top, frame.right, frame.bottom, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = if (isHeld) 0.45f else 0.68f)) }
        if (isHeld) for (i in 1..2) {
            val x = frame.left + frame.width * i / 3
            val y = frame.top + frame.height * i / 3
            drawLine(Color.White.copy(alpha = 0.5f), Offset(x, frame.top), Offset(x, frame.bottom), 1.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.5f), Offset(frame.left, y), Offset(frame.right, y), 1.dp.toPx())
        }
        drawRect(Color.White, frame.topLeft, frame.size, style = Outline(1.5.dp.toPx()))
        val arm = min(22.dp.toPx(), min(frame.width, frame.height) / 3)
        val thick = 4.5.dp.toPx()
        listOf(frame.topLeft to Offset(1f, 1f), frame.topRight to Offset(-1f, 1f), frame.bottomLeft to Offset(1f, -1f), frame.bottomRight to Offset(-1f, -1f)).forEach { (corner, inside) ->
            drawLine(accent, corner, corner + Offset(inside.x * arm, 0f), thick, StrokeCap.Round)
            drawLine(accent, corner, corner + Offset(0f, inside.y * arm), thick, StrokeCap.Round)
        }
    }
}
