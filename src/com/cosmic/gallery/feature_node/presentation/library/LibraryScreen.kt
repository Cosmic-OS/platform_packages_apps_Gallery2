/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.library

import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.location.PlaceTile
import com.cosmic.gallery.feature_node.presentation.util.Screen
import com.cosmic.gallery.ui.core.Icons as GalleryIcons
import com.cosmic.gallery.ui.core.icons.Encrypted
import com.cosmic.gallery.ui.glass.GlassCard
import com.cosmic.gallery.ui.glass.Heading
import com.cosmic.gallery.ui.glass.PageBar
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.bleed

/** What isn't in the timeline or an album: favourites, places, and what is put away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(paddingValues: PaddingValues, isScrolling: MutableState<Boolean>, onOpen: (String) -> Unit, actions: @Composable RowScope.() -> Unit) {
    val viewModel = hiltViewModel<LibraryViewModel>()
    val places by viewModel.places.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val trashed by viewModel.trashed.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.isScrollInProgress) { isScrolling.value = scroll.isScrollInProgress }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(Modifier.nestedScroll(bar.nestedScrollConnection), topBar = { PageBar(stringResource(R.string.library), bar, leaving = null, actions = actions) }) { inside ->
        Column(
            Modifier.fillMaxSize().behindGlass { scroll.value }.verticalScroll(scroll).padding(inside).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = paddingValues.calculateBottomPadding() + 110.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Shelf(Icons.Outlined.FavoriteBorder, stringResource(R.string.favorites), favorites) { onOpen(Screen.FAVORITES) }
                Shelf(Icons.Outlined.DeleteOutline, stringResource(R.string.trash), trashed) { onOpen(Screen.TRASH) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Shelf(GalleryIcons.Encrypted, stringResource(R.string.vault), null) { onOpen(Screen.VAULT) }
                Shelf(Icons.Outlined.VisibilityOff, stringResource(R.string.hidden_albums), hidden) { onOpen(Screen.HIDDEN) }
            }
            if (places.isNotEmpty()) {
                Row(Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onOpen(Screen.PLACES) }, verticalAlignment = Alignment.CenterVertically) {
                    Heading(stringResource(R.string.locations), Modifier.weight(1f))
                    Text(stringResource(R.string.see_all), Modifier.padding(end = 8.dp, top = 10.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
                LazyRow(Modifier.bleed(16.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(places.take(12), key = { "${it.city}/${it.country}" }) { PlaceTile(it, Modifier.size(150.dp, 206.dp)) { city, country -> onOpen(Screen.place(city, country)) } }
                }
            }
        }
    }
}

/** One of the cards at the top, with how much there is behind it. */
@Composable
private fun RowScope.Shelf(icon: ImageVector, name: String, count: Int?, onClick: () -> Unit) = GlassCard(Modifier.weight(1f), onClick = onClick, padding = PaddingValues(18.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        if (count != null && count > 0) Text(count.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(name, Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
