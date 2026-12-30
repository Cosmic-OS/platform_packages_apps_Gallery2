/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaItem
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Goes through years of photos with one move of a thumb, and tells the day that it passes. */
@Composable
fun <T : Media> BoxScope.TimelineScroller(state: LazyGridState, items: List<MediaItem<T>>, modifier: Modifier = Modifier) {
    if (items.count { it is MediaItem.Header } < 4) return
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(1) }
    var isHeld by remember { mutableStateOf(false) }
    var held by remember { mutableFloatStateOf(0f) }
    val knob = with(LocalDensity.current) { 52.dp.toPx() }
    val share by remember(items) {
        derivedStateOf {
            val seen = state.layoutInfo.visibleItemsInfo.size
            (state.firstVisibleItemIndex / (state.layoutInfo.totalItemsCount - seen).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        }
    }
    val day by remember(items) {
        derivedStateOf { (state.firstVisibleItemIndex.coerceAtMost(items.lastIndex) downTo 0).firstNotNullOfOrNull { (items[it] as? MediaItem.Header)?.text }.orEmpty() }
    }
    // It stays a while after the last move, so that a thumb can get hold of it.
    val shown by animateFloatAsState(if (state.isScrollInProgress || isHeld) 1f else 0f, tween(if (state.isScrollInProgress || isHeld) 160 else 500, if (state.isScrollInProgress || isHeld) 0 else 900), label = "shown")
    val drag = rememberDraggableState { by ->
        held = (held + by / (height - knob).coerceAtLeast(1f)).coerceIn(0f, 1f)
        scope.launch { state.scrollToItem((held * state.layoutInfo.totalItemsCount).toInt().coerceIn(0, items.lastIndex)) }
    }
    Box(modifier.align(Alignment.CenterEnd).fillMaxHeight().onSizeChanged { height = it.height }.clearAndSetSemantics {}) {
        if (shown > 0.01f) Floating {
            OnGlass {
                Row(
                    Modifier.offset { IntOffset(0, ((if (isHeld) held else share) * (height - knob)).roundToInt()) }.graphicsLayer {
                        alpha = shown
                        translationX = (1 - shown) * 40.dp.toPx()
                    },
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(isHeld, enter = fadeIn(), exit = fadeOut()) {
                        Text(day, Modifier.pane(20.dp, GlassKind.SHEET).padding(horizontal = 16.dp, vertical = 9.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    Box(
                        Modifier.padding(end = 6.dp).size(34.dp, 52.dp).pane(17.dp, GlassKind.CHIP)
                            .draggable(drag, Orientation.Vertical, startDragImmediately = true, onDragStarted = { held = share; isHeld = true }, onDragStopped = { isHeld = false }),
                        Alignment.Center,
                    ) { Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(20.dp)) }
                }
            }
        }
    }
}
