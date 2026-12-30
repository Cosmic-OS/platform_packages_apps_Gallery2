/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.cosmic.glass.glass

/** A grid with as many columns as two fingers ask for, out of [cellsList], which goes from few to many or the other way round. */
@Stable
class PinchGridState(val cellsList: List<GridCells.Fixed>, initialCellsIndex: Int, val gridState: LazyGridState) {
    private var index by mutableIntStateOf(initialCellsIndex.coerceIn(cellsList.indices))
    internal var zoom by mutableFloatStateOf(1f)
    var isZooming by mutableStateOf(false)
        internal set
    val currentCells get() = cellsList[index]

    internal fun zoomBy(change: Float) {
        zoom *= change
        // Fewer columns make larger pictures.
        val step = if (cellsList.first().count() > cellsList.last().count()) 1 else -1
        when {
            zoom > STEP && index + step in cellsList.indices -> index += step
            zoom < 1 / STEP && index - step in cellsList.indices -> index -= step
            else -> return
        }
        zoom = 1f
    }

    private fun GridCells.Fixed.count() = (1..40).first { this == GridCells.Fixed(it) }

    private companion object {
        const val STEP = 1.32f
    }
}

@Stable
class PinchGridScope internal constructor(private val state: PinchGridState) {
    val gridState get() = state.gridState
    val gridCells: GridCells get() = state.currentCells
}

@Composable
fun rememberPinchGridState(cellsList: List<GridCells.Fixed>, initialCellsIndex: Int, gridState: LazyGridState = rememberLazyGridState()): PinchGridState =
    remember(gridState) { PinchGridState(cellsList, initialCellsIndex, gridState) }

@Composable
fun PinchGrid(state: PinchGridState, modifier: Modifier = Modifier, content: @Composable PinchGridScope.() -> Unit) {
    val scope = remember(state) { PinchGridScope(state) }
    // It gives a little under the fingers before it goes to the next step.
    val give by animateFloatAsState(1 + (state.zoom.coerceIn(0.7f, 1.4f) - 1) * 0.16f, label = "give")
    Box(
        modifier
            .pointerInput(state) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) {
                            state.isZooming = true
                            state.zoomBy(event.calculateZoom())
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    state.isZooming = false
                    state.zoom = 1f
                }
            }
            .graphicsLayer {
                scaleX = give
                scaleY = give
            },
    ) {
        scope.content()
    }
}
