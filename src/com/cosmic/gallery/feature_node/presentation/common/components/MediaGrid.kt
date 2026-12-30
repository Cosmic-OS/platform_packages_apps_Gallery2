/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.common.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.presentation.components.MediaItemHeader
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaItem
import com.cosmic.gallery.feature_node.domain.model.isBigHeaderKey
import com.cosmic.gallery.feature_node.presentation.util.photoGridDragHandler
import com.cosmic.gallery.feature_node.presentation.util.rememberFeedbackManager
import com.cosmic.gallery.feature_node.presentation.util.shared
import com.cosmic.gallery.ui.glass.PinchGridScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Photos and the days between them. A finger that stays on one and then moves chooses all it passes. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun <T : Media> PinchGridScope.MediaGrid(
    items: List<MediaItem<T>>,
    paddingValues: PaddingValues,
    canScroll: Boolean,
    canSelect: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    modifier: Modifier = Modifier,
    above: (@Composable () -> Unit)? = null,
    onOpen: (T) -> Unit,
) {
    val feedback = rememberFeedbackManager()
    val selector = LocalMediaSelector.current
    val isSelecting by selector.isSelectionActive.collectAsStateWithLifecycle()
    val selected = selector.selectedMedia.collectAsStateWithLifecycle()
    val pace = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pace.floatValue) {
        while (pace.floatValue != 0f && isActive) {
            gridState.scrollBy(pace.floatValue)
            delay(10)
        }
    }
    val dragging = remember { mutableStateOf(false) }
    val keys = remember(items) { items.filterIsInstance<MediaItem.MediaViewItem<T>>().map { it.key } }
    val order = remember(items) { items.filterIsInstance<MediaItem.MediaViewItem<T>>().map { it.media.id } }

    fun toggle(ids: Collection<Long>) {
        feedback.vibrate()
        if (selected.value.containsAll(ids)) selector.removeFromSelection(ids.toList()) else selector.addToSelection(ids.toList())
    }

    LazyVerticalGrid(
        columns = gridCells,
        state = gridState,
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!canSelect) Modifier else Modifier.photoGridDragHandler(
                    lazyGridState = gridState,
                    haptics = LocalHapticFeedback.current,
                    selectedIds = selected,
                    updateSelectedIds = selector::rawUpdateSelection,
                    autoScrollSpeed = pace,
                    autoScrollThreshold = with(LocalDensity.current) { 40.dp.toPx() },
                    scrollGestureActive = dragging,
                    layoutDirection = LocalLayoutDirection.current,
                    contentPadding = paddingValues,
                    allKeys = keys,
                )
            ),
        contentPadding = paddingValues,
        userScrollEnabled = canScroll,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (above != null) item(key = "aboveGrid", span = { GridItemSpan(maxLineSpan) }) { above() }
        items(
            items,
            key = { it.key },
            contentType = { it is MediaItem.Header },
            span = { GridItemSpan(if (it is MediaItem.Header) maxLineSpan else 1) },
        ) { item ->
            when (item) {
                is MediaItem.Header -> MediaItemHeader(
                    text = item.text,
                    isBig = item.key.isBigHeaderKey,
                    isSelecting = isSelecting && canSelect,
                    isChosen = isSelecting && item.data.isNotEmpty() && selected.value.containsAll(item.data),
                    modifier = Modifier.animateItem(),
                ) { toggle(order.filter { it in item.data }) }

                is MediaItem.MediaViewItem -> MediaImage(
                    media = item.media,
                    stackCount = item.stackCount,
                    isSelecting = isSelecting,
                    isChosen = item.media.id in selected.value,
                    enabled = canScroll,
                    modifier = Modifier.shared(item.media.idLessKey, sharedTransitionScope, animatedContentScope, !gridState.isScrollInProgress).animateItem(),
                    onSelect = if (canSelect) ({ toggle(listOf(item.media.id)) }) else null,
                ) { onOpen(item.media) }
            }
        }
    }
}
