/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.common.components

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BurstMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.cosmic.gallery.R
import com.cosmic.gallery.core.presentation.components.CheckBox
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isFavorite
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.feature_node.presentation.util.formatMinSec

/** A photo or a video among others. While some are being chosen it makes room for its mark. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun <T : Media> MediaImage(
    media: T,
    modifier: Modifier = Modifier,
    stackCount: Int = 1,
    isSelecting: Boolean = false,
    isChosen: Boolean = false,
    enabled: Boolean = true,
    onSelect: (() -> Unit)? = null,
    onOpen: () -> Unit,
) {
    val chosen by animateFloatAsState(if (isChosen) 1f else 0f, label = "chosen")
    Box(
        modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = 1 - 0.12f * chosen
                scaleY = 1 - 0.12f * chosen
            }
            .clip(RoundedCornerShape((8 + 12 * chosen).dp))
            .combinedClickable(enabled, onLongClick = onSelect.takeIf { !isSelecting }) { if (isSelecting && onSelect != null) onSelect() else onOpen() }
            .semantics { if (isSelecting) selected = isChosen },
    ) {
        GlideImage(
            model = media.getUri(),
            contentDescription = media.label,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
            contentScale = ContentScale.Crop,
        ) { it.centerCrop().diskCacheStrategy(DiskCacheStrategy.ALL).signature(GlideInvalidation.signature(media)) }
        when {
            media.isVideo -> Badge(Alignment.TopEnd, Icons.Rounded.PlayArrow, media.duration.formatMinSec(), stringResource(R.string.video))
            stackCount > 1 -> Badge(Alignment.TopEnd, Icons.Rounded.BurstMode, stackCount.toString(), null)
        }
        if (media.isFavorite) Badge(Alignment.BottomEnd, Icons.Rounded.Favorite, null, stringResource(R.string.favorites))
        if (isSelecting && onSelect != null) CheckBox(isChosen, Modifier.align(Alignment.TopStart).padding(7.dp).size(22.dp))
    }
}

/** Something to know about a photo, small and dark enough to be read on any. */
@Composable
private fun BoxScope.Badge(where: Alignment, icon: ImageVector, text: String?, says: String?) = Row(
    Modifier.align(where).padding(5.dp).background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(9.dp)).padding(horizontal = 4.dp, vertical = 2.dp),
    Arrangement.spacedBy(2.dp),
    Alignment.CenterVertically,
) {
    Icon(icon, says, Modifier.size(13.dp), tint = Color.White)
    if (text != null) Text(text, Modifier.padding(end = 2.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
}
