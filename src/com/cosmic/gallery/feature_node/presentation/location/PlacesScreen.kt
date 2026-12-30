/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.location

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.domain.model.LocationMedia
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.presentation.library.LibraryViewModel
import com.cosmic.gallery.feature_node.presentation.util.GlideInvalidation
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.behindGlass

/** A place by the last photo that was taken there. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun PlaceTile(place: LocationMedia, modifier: Modifier = Modifier, onOpen: (city: String, country: String) -> Unit) {
    Box(modifier.clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button) { onOpen(place.city, place.country) }) {
        GlideImage(place.media.getUri(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) { it.centerCrop().signature(GlideInvalidation.signature(place.media)) }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)))).padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 14.dp)) {
            Text(place.city, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(place.country, color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Every place that a photo knows it was taken at. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(paddingValues: PaddingValues, onOpen: (city: String, country: String) -> Unit) {
    val places by hiltViewModel<LibraryViewModel>().places.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(Modifier.nestedScroll(bar.nestedScrollConnection), topBar = { PageBar(stringResource(R.string.locations), bar, line = places.size.takeIf { it > 0 }?.toString()) }) { inside ->
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize().behindGlass { grid.firstVisibleItemScrollOffset + grid.firstVisibleItemIndex },
            grid,
            PaddingValues(start = 16.dp, end = 16.dp, top = inside.calculateTopPadding() + 6.dp, bottom = paddingValues.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { items(places, key = { "${it.city}/${it.country}" }) { PlaceTile(it, Modifier.aspectRatio(0.86f), onOpen) } }
    }
}
