/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import android.graphics.RectF
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cosmic.glass.KnobGlass
import app.cosmic.glass.glass
import com.cosmic.gallery.ui.theme.LocalLook

/** A bar that is full up to [value], from 0 to 1. With a [middle] it is filled from there. */
@Composable
fun GlassSlider(value: Float, modifier: Modifier = Modifier, middle: Float = 0f, onDone: () -> Unit = {}, onChange: (Float) -> Unit) {
    val look = LocalLook.current
    val ink = LocalContentColor.current
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var isHeld by remember { mutableStateOf(false) }
    val thick by animateDpAsState(if (isHeld) 9.dp else 6.dp, label = "thick")
    val clear by animateFloatAsState(if (isHeld) 1f else 0f, spring(0.6f, 500f), label = "drop")
    val glass = remember { KnobGlass() }
    Canvas(
        modifier
            .height(40.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { to ->
                    change(to.coerceIn(0f, 1f))
                    done()
                    true
                }
            }
            .pointerInput(isRtl) {
                fun at(x: Float) = (x / size.width).coerceIn(0f, 1f).let { if (isRtl) 1 - it else it }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    isHeld = true
                    change(at(down.position.x))
                    drag(down.id) {
                        it.consume()
                        change(at(it.position.x))
                    }
                    isHeld = false
                    done()
                }
            },
    ) {
        val wide = thick.toPx()
        // The ends stay where they are while the line grows.
        val from = 8.dp.toPx()
        val long = size.width - 2 * from
        fun x(part: Float) = from + long * if (isRtl) 1 - part else part
        val y = size.height / 2
        drawLine(ink.copy(alpha = 0.2f), Offset(x(0f), y), Offset(x(1f), y), wide, StrokeCap.Round)
        drawLine(look.accent, Offset(x(middle), y), Offset(x(value.coerceIn(0f, 1f)), y), wide, StrokeCap.Round)
        val at = x(value.coerceIn(0f, 1f))
        val drop = clear.coerceIn(0f, 1f)
        val rest = ink.copy(alpha = 0.2f).toArgb()
        val isLeft = at > x(middle)
        glass.draw(
            drawContext.canvas.nativeCanvas, at, y, 16.dp.toPx(), look.accent.toArgb(), drop, 0f, RectF(from - wide / 2, y - wide / 2, size.width - from + wide / 2, y + wide / 2),
            (if (isLeft) look.accent.toArgb() else rest), (if (isLeft) rest else look.accent.toArgb()), at, RectF(-from, 0f, size.width + from, size.height), density,
        )
        drawCircle(look.onAccent, 3.dp.toPx(), Offset(at, y), alpha = 1f - drop)
    }
}
