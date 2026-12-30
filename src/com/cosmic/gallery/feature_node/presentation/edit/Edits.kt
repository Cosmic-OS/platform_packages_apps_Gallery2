/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import android.util.SizeF
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Details
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Vignette
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.util.edit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** What can be turned up and down on a photo. Those that [goBelow] zero can take away too. */
enum class Light(val label: Int, val icon: ImageVector, val goBelow: Boolean = true) {
    BRIGHTNESS(R.string.light_brightness, Icons.Outlined.LightMode),
    CONTRAST(R.string.light_contrast, Icons.Outlined.Contrast),
    HIGHLIGHTS(R.string.light_highlights, Icons.Outlined.WbSunny),
    SHADOWS(R.string.light_shadows, Icons.Outlined.NightsStay),
    SATURATION(R.string.light_saturation, Icons.Outlined.InvertColors),
    WARMTH(R.string.light_warmth, Icons.Outlined.Thermostat),
    TINT(R.string.light_tint, Icons.Outlined.Colorize),
    SHARPNESS(R.string.light_sharpness, Icons.Outlined.Details, false),
    VIGNETTE(R.string.light_vignette, Icons.Outlined.Vignette, false),
}

/** Moods for a photo, as red, green and blue out of red, green, blue and one. */
enum class Mood(val label: String, vararg val rows: Float) {
    MARS("Mars", 1.12f, .05f, 0f, .02f, .02f, 1f, 0f, 0f, 0f, .03f, .84f, 0f),
    VENUS("Venus", 1.05f, .06f, .02f, .035f, .02f, 1.01f, .02f, .025f, .02f, .06f, .84f, .03f),
    SATURN("Saturn", .5f, .56f, .12f, .02f, .33f, .62f, .12f, .01f, .24f, .48f, .2f, 0f),
    NEPTUNE("Neptune", .86f, .04f, .02f, 0f, 0f, .98f, .05f, .01f, 0f, .07f, 1.12f, .03f),
    AURORA("Aurora", .88f, .07f, 0f, 0f, .03f, 1.06f, .03f, .015f, 0f, .12f, .98f, .03f),
    NEBULA("Nebula", 1.05f, 0f, .1f, .02f, 0f, .88f, .05f, 0f, .07f, 0f, 1.12f, .04f),
    PLUTO("Pluto", .8f, .07f, .03f, .085f, .05f, .79f, .04f, .08f, .05f, .09f, .72f, .1f),
    MOON("Moon", .2126f, .7152f, .0722f, 0f, .2126f, .7152f, .0722f, 0f, .2126f, .7152f, .0722f, 0f),
    ECLIPSE("Eclipse", .33f, .98f, .11f, -.2f, .33f, .98f, .11f, -.2f, .33f, .98f, .11f, -.2f),
}

enum class Pen(val label: Int, val icon: ImageVector) {
    PEN(R.string.pen, Icons.Outlined.Edit),
    MARKER(R.string.marker, Icons.Outlined.BorderColor),
    ERASER(R.string.eraser, Icons.Outlined.CleaningServices),
}

/** Something that was drawn, in parts of the photo as it is in its file. So it stays where it is however the photo is turned. */
class Stroke(val pen: Pen, val colour: Int, val width: Float, val points: List<PointF>)

/** All that is done to a photo. Nothing of it is in the photo before it is saved. */
data class Edits(
    val turns: Int = 0,
    val isFlipped: Boolean = false,
    /** By how many degrees it was held wrong. */
    val lean: Float = 0f,
    /** What stays, in parts of the photo as it is turned. */
    val crop: RectF = RectF(0f, 0f, 1f, 1f),
    val light: Map<Light, Float> = emptyMap(),
    val mood: Mood? = null,
    val strength: Float = 1f,
    val strokes: List<Stroke> = emptyList(),
) {
    /** A quarter to the right, as it is seen. */
    fun turned() = copy(turns = Math.floorMod(turns + if (isFlipped) -1 else 1, 4), crop = RectF(1 - crop.bottom, crop.left, 1 - crop.top, crop.right))

    fun flipped() = copy(isFlipped = !isFlipped, lean = -lean, crop = RectF(1 - crop.right, crop.top, 1 - crop.left, crop.bottom))

    private val isAcross get() = turns % 2 != 0

    /** The size of a photo of [width] by [height] after it was turned. */
    fun turnedSize(width: Int, height: Int) = if (isAcross) SizeF(height.toFloat(), width.toFloat()) else SizeF(width.toFloat(), height.toFloat())

    /** Where a point of the photo goes when it is turned. A leaning photo is made as much bigger as it takes to leave no empty corners. */
    fun way(width: Int, height: Int) = Matrix().apply {
        val size = turnedSize(width, height)
        val angle = Math.toRadians(abs(lean).toDouble())
        val bigger = (cos(angle) + sin(angle) * max(size.width / size.height, size.height / size.width)).toFloat()
        postTranslate(-width / 2f, -height / 2f)
        postRotate(turns * 90f)
        if (isFlipped) postScale(-1f, 1f)
        postRotate(lean)
        postScale(bigger, bigger)
        postTranslate(size.width / 2, size.height / 2)
    }
}
