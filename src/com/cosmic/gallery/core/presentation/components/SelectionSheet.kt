/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.presentation.albums.components.ToAlbumSheet
import com.cosmic.gallery.feature_node.presentation.mediaview.Deed
import com.cosmic.gallery.feature_node.presentation.util.rememberActivityResult
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberRemover
import com.cosmic.gallery.feature_node.presentation.util.shareMedia
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass
import kotlinx.coroutines.launch

/** What can be done with the photos that are [chosen] out of [all]. */
@Composable
fun SelectionSheet(all: List<Media>, chosen: List<Media>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val selector = LocalMediaSelector.current
    val repository = LocalMediaRepository.current
    val scope = rememberCoroutineScope()
    val moveSheet = rememberAppBottomSheetState()
    val copySheet = rememberAppBottomSheetState()
    val usesTrash by Settings.Misc.rememberTrashEnabled()
    val remover = rememberRemover(selector::clearSelection)
    val result = rememberActivityResult(selector::clearSelection)
    SelectionBar(modifier) {
        val hasAll = all.isNotEmpty() && chosen.size == all.size
        Deed(Icons.Outlined.SelectAll, stringResource(if (hasAll) R.string.select_none else R.string.select_all), isChosen = hasAll) { if (hasAll) selector.clearSelection() else selector.addToSelection(all.map { it.id }) }
        Deed(Icons.Outlined.Share, stringResource(R.string.share)) { context.shareMedia(chosen) }
        Deed(Icons.Outlined.FavoriteBorder, stringResource(R.string.favorite)) { repository.toggleFavorite(result, chosen) }
        Deed(Icons.Outlined.CopyAll, stringResource(R.string.copy)) { scope.launch { copySheet.show() } }
        Deed(Icons.AutoMirrored.Outlined.DriveFileMove, stringResource(R.string.move)) { scope.launch { moveSheet.show() } }
        Deed(Icons.Outlined.DeleteOutline, stringResource(if (usesTrash) R.string.trash else R.string.trash_delete)) { remover.remove(chosen) }
    }
    ToAlbumSheet(copySheet, chosen, isCopy = true, selector::clearSelection)
    ToAlbumSheet(moveSheet, chosen, isCopy = false, selector::clearSelection)
}

/** Comes up from below while photos are being chosen. */
@Composable
fun SelectionBar(modifier: Modifier = Modifier, deeds: @Composable RowScope.() -> Unit) {
    val isSelecting by LocalMediaSelector.current.isSelectionActive.collectAsStateWithLifecycle()
    AnimatedVisibility(isSelecting, modifier, enter = slideInVertically { it * 2 }, exit = slideOutVertically { it * 2 }) {
        Floating {
            OnGlass {
                Row(
                    Modifier.navigationBarsPadding().padding(14.dp).widthIn(max = 520.dp).fillMaxWidth().pane(32.dp, GlassKind.SHEET).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = deeds,
                )
            }
        }
    }
}
