/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.feature_node.presentation.util.rememberFeedbackManager
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass

/** An album by its cover and its name. A locked one keeps its cover to itself. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumTile(album: Album, modifier: Modifier = Modifier, enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val feedback = rememberFeedbackManager()
    Column(modifier.alpha(if (enabled) 1f else 0.42f).padding(bottom = 10.dp)) {
        val touch = Modifier.combinedClickable(enabled, role = Role.Button, onLongClick = onLongClick?.let { { feedback.vibrate(); it() } }, onClick = onClick)
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Cover(album, Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).then(touch))
            if (album.isOnSdcard) Icon(Icons.Outlined.SdCard, null, Modifier.align(Alignment.BottomEnd).padding(12.dp).size(20.dp), tint = Color.White)
        }
        Text(album.label, Modifier.padding(start = 6.dp, end = 6.dp, top = 9.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (album.count > 0) Text(album.count.toString(), Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** What an album shows of itself. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun Cover(album: Album, modifier: Modifier = Modifier) = when {
    album.isLocked || album.uri == Uri.EMPTY -> OnGlass {
        Box(modifier.pane(26.dp), Alignment.Center) {
            Icon(if (album.isLocked) Icons.Outlined.Lock else Icons.Outlined.Add, if (album.isLocked) stringResource(R.string.locked) else null, Modifier.fillMaxSize(0.28f), tint = MaterialTheme.colorScheme.primary)
        }
    }
    else -> GlideImage(album.uri, album.label, modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentScale = ContentScale.Crop) {
        it.centerCrop().diskCacheStrategy(DiskCacheStrategy.ALL).signature(GlideInvalidation.signature(album))
    }
}
