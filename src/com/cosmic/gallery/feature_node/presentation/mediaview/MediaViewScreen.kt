/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.ExoPlayer
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.domain.util.Clip
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isTrashed
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.presentation.util.BarsOnPhoto
import com.cosmic.gallery.feature_node.presentation.util.FullBrightness
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.feature_node.presentation.util.dayAndTime
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberFeedbackManager
import com.cosmic.gallery.feature_node.presentation.util.rememberWindow
import com.cosmic.gallery.feature_node.presentation.util.setHdr
import com.cosmic.gallery.feature_node.presentation.util.shared
import com.cosmic.gallery.ui.glass.BackButton
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnPhoto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What can be done with a photo of the locked folder. */
class VaultDeeds(val giveBack: (Media.UriMedia) -> Unit, val delete: (Media.UriMedia) -> Unit)

/**
 * Photos and videos one by one, as large as the screen is. A tap leaves only the photo. Pulled down it goes back to where it came
 * from, pulled up it tells about itself, but not to whoever only sees it over the lock screen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MediaViewScreen(
    state: MediaState<Media.UriMedia>,
    first: Long,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?,
    deeds: VaultDeeds? = null,
    isOverLock: Boolean = false,
    onBack: () -> Unit,
) {
    val viewModel = hiltViewModel<MediaViewViewModel>()
    val window = rememberWindow()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = rememberFeedbackManager()
    val pages = state.pagerMedia.ifEmpty { state.media }

    // When the last one is gone there is nothing to stay for.
    LaunchedEffect(state.isLoading, pages.isEmpty()) { if (!state.isLoading && pages.isEmpty()) onBack() }
    if (pages.isEmpty()) return Box(Modifier.fillMaxSize().background(Color.Black))

    val start = remember { pages.indexOfFirst { page -> page.id == first || state.mediaGroups[page.id].orEmpty().any { it.id == first } }.coerceAtLeast(0) }
    val pager = rememberPagerState(start) { pages.size }
    val page = pages[pager.currentPage.coerceIn(pages.indices)]
    val pile = state.mediaGroups[page.id].orEmpty()
    // Which of the photos that were taken at once is seen, by the page they share.
    val picked = rememberSaveable(saver = pickedSaver) { mutableStateMapOf<Long, Long>() }
    fun seen(page: Media.UriMedia) = picked[page.id]?.let { id -> state.mediaGroups[page.id]?.firstOrNull { it.id == id } } ?: page
    val media = seen(page)

    var isBare by rememberSaveable { mutableStateOf(false) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var isPlayingClip by remember(media.id) { mutableStateOf(false) }
    val clip by produceState<Clip?>(null, media.id, media.timestamp) {
        value = null
        delay(120)
        value = viewModel.clip(media)
    }
    LaunchedEffect(media.id, media.timestamp) {
        delay(200)
        window?.setHdr(viewModel.isHdr(media))
        viewModel.read(media)
    }
    DisposableEffect(Unit) { onDispose { window?.setHdr(false) } }
    BarsOnPhoto(!isBare)
    FullBrightness()

    val details = rememberAppBottomSheetState()
    val pull = remember { Animatable(0f) }
    var isZoomed by remember(media.id) { mutableStateOf(false) }
    val density = LocalDensity.current
    val far = with(density) { 110.dp.toPx() }
    // Reads whatever moves the photo that is seen.
    var moving by remember { mutableStateOf<() -> Any?>({ null }) }
    // Alone on the screen, a photo stands on black. Its colours come up round it while it opens.
    var isOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { isOpen = true }
    val glow = animateFloatAsState(if (isBare || !isOpen) 0f else 1f, tween(360), label = "glow")

    OnPhoto {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .behindGlass {
                        pager.currentPageOffsetFraction + pull.value + glow.value
                        moving()
                    }
                    .drawBehind { drawRect(Color.Black, alpha = 1 - (pull.value / (far * 5)).coerceIn(0f, 0.7f)) }
                    .pointerInput(isZoomed, media.id) {
                        if (isZoomed) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = {
                                when {
                                    pull.value > far -> onBack()
                                    pull.value < -far / 2 && !media.isTrashed && !isOverLock -> scope.launch { details.show() }
                                }
                                scope.launch { pull.animateTo(0f, spring(0.8f, 500f)) }
                            },
                            onDragCancel = { scope.launch { pull.animateTo(0f) } },
                        ) { change, by ->
                            change.consume()
                            scope.launch { pull.snapTo(pull.value + if (pull.value + by < 0) by * 0.4f else by) }
                        }
                    },
            ) {
                HorizontalPager(pager, pageSpacing = 16.dp, userScrollEnabled = !isZoomed, key = { pages.getOrNull(it)?.id ?: -it.toLong() }) { index ->
                    val shown = pages.getOrNull(index)?.let(::seen) ?: return@HorizontalPager
                    val isHere = index == pager.settledPage
                    val place = if (sharedTransitionScope != null && animatedContentScope != null) Modifier.shared(shown.idLessKey, sharedTransitionScope, animatedContentScope, index == pager.currentPage) else Modifier
                    Box(Modifier.fillMaxSize()) {
                        Surroundings(shown, Modifier.graphicsLayer { alpha = glow.value * if (index == pager.currentPage) 1 - (pull.value / far).coerceIn(0f, 1f) else 1f })
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                if (index != pager.currentPage) return@graphicsLayer
                                translationY = pull.value
                                val small = 1 - (pull.value / (far * 8)).coerceIn(0f, 0.3f)
                                scaleX = small
                                scaleY = small
                            },
                        ) {
                            if (shown.isVideo) VideoView(shown, isHere, !isBare, place, onPlayer = { player = it }) { isBare = it }
                            else {
                                PhotoView(shown, isHere, place, onMoving = { moving = it }, onZoom = { if (index == pager.currentPage) isZoomed = it }) { isBare = !isBare }
                                if (isHere) clip?.let { if (isPlayingClip) ClipView(shown, it) }
                            }
                        }
                    }
                }
            }

            player?.let { Steering(it, !isBare) { bare -> isBare = bare } }

            AnimatedVisibility(!isBare, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
                TopLine(media, onBack) {
                    if (clip != null) GlassButton(Icons.Outlined.MotionPhotosOn, stringResource(R.string.motion_photo), chosen = isPlayingClip) {
                        feedback.vibrate()
                        isPlayingClip = !isPlayingClip
                    }
                    if (!media.isTrashed && !isOverLock) GlassButton(Icons.Outlined.Info, stringResource(R.string.details)) { scope.launch { details.show() } }
                }
            }
            AnimatedVisibility(!isBare, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (pile.size > 1) Pile(pile, media.id) {
                        feedback.vibrate()
                        picked[page.id] = it
                    }
                    DeedBar(media, deeds)
                }
            }
        }
    }
    DetailsSheet(details, media, viewModel, deeds != null)
}

private val pickedSaver = listSaver<SnapshotStateMap<Long, Long>, Long>(
    save = { it.entries.flatMap { (page, photo) -> listOf(page, photo) } },
    restore = { all -> mutableStateMapOf<Long, Long>().apply { all.chunked(2).forEach { put(it[0], it[1]) } } },
)

/** When the photo was taken, between the way back and what else there is to see. */
@Composable
private fun TopLine(media: Media, onBack: () -> Unit, more: @Composable RowScope.() -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
        .statusBarsPadding()
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    val context = LocalContext.current
    Floating {
        BackButton(onClick = onBack)
        Column(Modifier.weight(1f)) {
            if (media.definedTimestamp > 0) {
                val (day, time) = remember(media.definedTimestamp) { media.definedTimestamp.dayAndTime(context) }
                Text(day, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(time, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
        more()
    }
}

/** Photos that were taken at once, or are one and the same in several files. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun Pile(pile: List<Media.UriMedia>, seen: Long, onPick: (Long) -> Unit) {
    val list = rememberLazyListState(pile.indexOfFirst { it.id == seen }.coerceAtLeast(0))
    LazyRow(state = list, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        items(pile, key = { it.id }) { one ->
            val size by animateDpAsState(if (one.id == seen) 58.dp else 46.dp, label = "size")
            GlideImage(
                one.getUri(),
                one.label,
                Modifier.size(size).clip(RoundedCornerShape(12.dp)).then(if (one.id == seen) Modifier.border(2.dp, LocalLook.current.accent, RoundedCornerShape(12.dp)) else Modifier).clickable { onPick(one.id) },
                contentScale = ContentScale.Crop,
            ) { it.centerCrop().signature(GlideInvalidation.signature(one)) }
        }
    }
}
