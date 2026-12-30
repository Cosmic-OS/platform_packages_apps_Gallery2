/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.util.Screen
import com.cosmic.gallery.ui.core.Icons as GalleryIcons
import com.cosmic.gallery.ui.core.icons.Albums
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass

private class Tab(val route: String, val name: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab(Screen.TIMELINE, R.string.nav_timeline, Icons.Outlined.Photo),
    Tab(Screen.ALBUMS, R.string.nav_albums, GalleryIcons.Albums),
    Tab(Screen.LIBRARY, R.string.library, Icons.Outlined.PhotoLibrary),
)

val MAIN_PAGES = TABS.map { it.route }

/** The three main pages on one pane of glass, and search beside it. */
@Composable
fun TabBar(route: String?, modifier: Modifier = Modifier, onOpen: (String) -> Unit) = Floating {
    OnGlass {
        val look = LocalLook.current
        Row(modifier.padding(horizontal = 20.dp, vertical = 14.dp).widthIn(max = 460.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f).height(64.dp).pane(32.dp, GlassKind.SHEET).padding(6.dp).selectableGroup()) {
                val one = maxWidth / TABS.size
                val chosen = MAIN_PAGES.indexOf(route).coerceAtLeast(0)
                val place by animateDpAsState(one * chosen, spring(0.78f, 420f), label = "place")
                Box(Modifier.offset { IntOffset(place.roundToPx(), 0) }.width(one).fillMaxHeight().pane(26.dp, GlassKind.CHOSEN, look.accent))
                Row(Modifier.fillMaxSize()) {
                    TABS.forEachIndexed { i, tab ->
                        val ink by animateColorAsState(if (i == chosen) look.onAccent else look.cardInk, label = "ink")
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(26.dp)).selectable(i == chosen, role = Role.Tab) { if (tab.route != route) onOpen(tab.route) },
                            Arrangement.Center,
                            Alignment.CenterHorizontally,
                        ) {
                            Icon(tab.icon, null, Modifier.size(22.dp), tint = ink)
                            Text(stringResource(tab.name), color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
            GlassButton(Icons.Outlined.Search, stringResource(R.string.search), size = 64.dp) { onOpen(Screen.SEARCH) }
        }
    }
}
