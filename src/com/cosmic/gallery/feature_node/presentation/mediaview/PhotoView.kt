/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import android.content.Context
import android.graphics.SurfaceTexture
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.Clip
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.feature_node.presentation.util.tell
import com.cosmic.gallery.vault.Vault
import com.cosmic.gallery.vault.VaultImageSource
import com.github.panpf.zoomimage.GlideZoomAsyncImage
import com.github.panpf.zoomimage.glide.GlideSubsamplingImageGenerator
import com.github.panpf.zoomimage.rememberGlideZoomState
import com.github.panpf.zoomimage.subsampling.SubsamplingImage
import com.github.panpf.zoomimage.subsampling.SubsamplingImageGenerateResult
import kotlinx.collections.immutable.persistentListOf

/** Lets photos of the vault be looked at as closely as others. */
private data class VaultImages(private val vault: Vault) : GlideSubsamplingImageGenerator {
    override suspend fun generateImage(context: Context, glide: Glide, model: Any, drawable: Drawable) =
        if (model is Uri && Vault.holds(model)) SubsamplingImageGenerateResult.Success(SubsamplingImage(VaultImageSource(vault, model))) else null
}

@OptIn(com.github.panpf.zoomimage.compose.glide.ExperimentalGlideComposeApi::class)
@Composable
fun PhotoView(media: Media, isHere: Boolean, modifier: Modifier = Modifier, onMoving: (() -> Any?) -> Unit, onZoom: (Boolean) -> Unit, onTap: () -> Unit) {
    val context = LocalContext.current
    val zoom = rememberGlideZoomState(remember { persistentListOf(VaultImages(Vault.of(context))) })
    val isZoomed by remember(zoom) { derivedStateOf { zoom.zoomable.transform.scaleX > zoom.zoomable.minScale * 1.02f } }
    val tell by rememberUpdatedState(onZoom)
    LaunchedEffect(isZoomed) { tell(isZoomed) }
    // Glass before the photo has to know when it is there, moves, or becomes sharper.
    val move by rememberUpdatedState(onMoving)
    LaunchedEffect(isHere, zoom) { if (isHere) move { Triple(zoom.zoomable.transform, zoom.zoomable.contentSize, zoom.subsampling.foregroundTiles) } }
    GlideZoomAsyncImage(
        model = media.getUri(),
        contentDescription = media.label,
        modifier = modifier.fillMaxSize(),
        zoomState = zoom,
        scrollBar = null,
        onTap = { onTap() },
    ) { it.signature(GlideInvalidation.signature(media)).thumbnail(it.clone().sizeMultiplier(0.15f).signature(GlideInvalidation.signature(media))) }
}

/** What is around a photo that doesn't fill the screen: its own colours, far out of focus. Glass has something to show there too. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun Surroundings(media: Media, modifier: Modifier = Modifier) = GlideImage(
    media.getUri(),
    null,
    modifier.fillMaxSize().clipToBounds().blur(44.dp, BlurredEdgeTreatment.Rectangle).drawWithContent {
        drawContent()
        // The photo stays the brightest thing on the page, and text over it can be read.
        drawRect(Color.Black, alpha = 0.5f)
    },
    contentScale = ContentScale.Crop,
) { it.override(96).centerCrop().signature(GlideInvalidation.signature(media)) }

/** Plays the moment around a photo over it, again and again, without its sound. */
@Composable
fun ClipView(media: Media, clip: Clip) {
    val context = LocalContext.current
    var shape by remember { mutableFloatStateOf(0f) }
    var isGoing by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (isGoing) 1f else 0f, label = "clip")
    val player = remember(clip) { MediaPlayer() }
    DisposableEffect(player) { onDispose { player.release() } }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        AndroidView(
            factory = {
                TextureView(it).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                            try {
                                context.contentResolver.openFileDescriptor(media.getUri(), "r")?.use { file -> player.setDataSource(file.fileDescriptor, clip.start, clip.length) }
                                player.setSurface(Surface(texture))
                                player.setVolume(0f, 0f)
                                player.isLooping = true
                                player.setOnVideoSizeChangedListener { _, wide, high -> if (high > 0) shape = wide.toFloat() / high }
                                player.setOnInfoListener { _, what, _ -> (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START).also { began -> if (began) isGoing = true } }
                                player.setOnPreparedListener { player.start() }
                                player.prepareAsync()
                            } catch (e: Exception) {
                                Log.w("ClipView", "Can't play it", e)
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

                        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture) = true

                        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.then(if (shape > 0) Modifier.aspectRatio(shape) else Modifier.fillMaxSize()).graphicsLayer { this.alpha = alpha },
        )
    }
}
