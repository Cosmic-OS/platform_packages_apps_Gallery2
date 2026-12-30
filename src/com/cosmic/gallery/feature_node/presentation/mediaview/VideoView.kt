/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.cosmic.glass.GlassKind
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.cosmic.gallery.R
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isEncrypted
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.domain.util.volume
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.feature_node.presentation.util.formatMinSec
import com.cosmic.gallery.feature_node.presentation.util.rememberWindow
import com.cosmic.gallery.feature_node.presentation.util.toggleOrientation
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.GlassSlider
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass
import com.cosmic.gallery.vault.Vault
import com.cosmic.gallery.vault.VaultDataSource
import kotlinx.coroutines.delay

/** A video. Only the one that is looked at has a player, the others are pictures. [onPlayer] is told of it, for [Steering]. */
@OptIn(ExperimentalGlideComposeApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoView(media: Media, isHere: Boolean, isSteered: Boolean, modifier: Modifier = Modifier, onPlayer: (ExoPlayer?) -> Unit, onBare: (Boolean) -> Unit) {
    var position by rememberSaveable(media.id) { mutableLongStateOf(0L) }
    var shape by remember(media.id) { mutableFloatStateOf(0f) }
    var hasPicture by remember(media.id, isHere) { mutableStateOf(false) }
    val player = if (isHere) rememberPlayer(media, position) { position = it } else null
    player?.let { now ->
        val tell by rememberUpdatedState(onPlayer)
        DisposableEffect(now) {
            tell(now)
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(size: VideoSize) {
                    if (size.height > 0) shape = size.width * size.pixelWidthHeightRatio / size.height
                }

                override fun onRenderedFirstFrame() {
                    hasPicture = true
                }
            }
            now.addListener(listener)
            onDispose {
                tell(null)
                now.removeListener(listener)
            }
        }
    }
    Box(Modifier.fillMaxSize().pointerInput(player) {
        detectTapGestures(
            onDoubleTap = { at ->
                val now = player ?: return@detectTapGestures
                if (at.x < size.width / 2) now.seekBack() else now.seekForward()
            },
        ) { onBare(isSteered) }
    }, Alignment.Center) {
        if (player != null) AndroidView(
            factory = { SurfaceView(it) },
            update = { player.setVideoSurfaceView(it) },
            modifier = if (shape > 0) Modifier.aspectRatio(shape) else Modifier.fillMaxSize(),
        )
        if (!hasPicture) GlideImage(media.getUri(), media.label, modifier.fillMaxSize(), contentScale = ContentScale.Fit) { it.signature(GlideInvalidation.signature(media)) }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun rememberPlayer(media: Media, start: Long, onLeave: (Long) -> Unit): ExoPlayer {
    val context = LocalContext.current
    val window = rememberWindow()
    val playsAtOnce by Settings.Misc.rememberVideoAutoplay()
    val quietsOthers by Settings.Misc.rememberAudioFocus()
    val leave by rememberUpdatedState(onLeave)
    val player = remember(media.id) {
        val sources = if (media.isEncrypted) DefaultMediaSourceFactory(DataSource.Factory { VaultDataSource(Vault.of(context)) }) else DefaultMediaSourceFactory(context)
        ExoPlayer.Builder(context, sources).setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).setHandleAudioBecomingNoisy(true).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.Builder().setUri(media.getUri()).setMimeType(media.mimeType.takeIf { MimeTypes.isVideo(it) }).build(), start)
            prepare()
        }
    }
    LaunchedEffect(player, quietsOthers) {
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), quietsOthers)
    }
    LaunchedEffect(player, playsAtOnce) { if (playsAtOnce) player.play() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        player.addListener(listener)
        onDispose {
            leave(player.currentPosition)
            player.removeListener(listener)
            player.release()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    return player
}

private val SPEEDS = listOf(1f, 1.5f, 2f, 0.25f, 0.5f)

/** What a video is steered with. It stands before the page and not on it, as its glass shows the page. */
@Composable
fun Steering(player: ExoPlayer, isShown: Boolean, onBare: (Boolean) -> Unit) {
    val activity = LocalActivity.current
    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }
    var position by remember(player) { mutableLongStateOf(player.currentPosition) }
    var length by remember(player) { mutableLongStateOf(0L) }
    var isMuted by rememberSaveable { mutableStateOf(false) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var held by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(player, isMuted) { player.volume = if (isMuted) 0f else 1f }
    LaunchedEffect(player, speed) { player.setPlaybackSpeed(speed) }
    LaunchedEffect(player) {
        while (true) {
            withFrameMillis {}
            isPlaying = player.isPlaying
            length = player.duration.coerceAtLeast(0)
            if (held == null) position = player.currentPosition
            if (!isPlaying) delay(60)
        }
    }
    // While it plays nothing should be in the way for long.
    LaunchedEffect(isPlaying, isShown, held) {
        if (!isPlaying || !isShown || held != null) return@LaunchedEffect
        delay(2_600)
        onBare(true)
    }
    AnimatedVisibility(isShown, enter = fadeIn(), exit = fadeOut()) {
        Floating {
            Box(Modifier.fillMaxSize()) {
                GlassButton(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(if (isPlaying) R.string.pause_video else R.string.play_video),
                    Modifier.align(Alignment.Center),
                    size = 72.dp,
                ) { if (isPlaying) player.pause() else player.play() }
                Column(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 96.dp).widthIn(max = 620.dp),
                    Arrangement.spacedBy(8.dp),
                    Alignment.End,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("%s×".format(speed.toString().removeSuffix(".0"))) { speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size] }
                        GlassButton(if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.toggle_audio_cd), size = 50.dp) { isMuted = !isMuted }
                        GlassButton(Icons.Outlined.ScreenRotation, stringResource(R.string.rotate_screen_cd), size = 50.dp) { activity?.toggleOrientation() }
                    }
                    OnGlass {
                        Row(Modifier.fillMaxWidth().height(50.dp).pane(25.dp, GlassKind.CHIP).padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            val at = held?.let { (it * length).toLong() } ?: position
                            Text(at.formatMinSec(), style = MaterialTheme.typography.labelMedium)
                            GlassSlider(if (length > 0) at.toFloat() / length else 0f, Modifier.weight(1f), onDone = { held = null }) {
                                held = it
                                position = (it * length).toLong()
                                player.seekTo(position)
                            }
                            Text(length.formatMinSec(), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
