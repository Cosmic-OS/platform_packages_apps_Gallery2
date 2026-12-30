/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import app.cosmic.glass.glass

/** Lets a row reach [by] beyond its place on both sides, so that what scrolls in it goes to the edge of the page. */
fun Modifier.bleed(by: Dp) = layout { measurable, space ->
    val more = by.roundToPx()
    val row = measurable.measure(space.copy(minWidth = 0, maxWidth = space.maxWidth + 2 * more))
    layout(space.maxWidth, row.height) { row.place(-more, 0) }
}
