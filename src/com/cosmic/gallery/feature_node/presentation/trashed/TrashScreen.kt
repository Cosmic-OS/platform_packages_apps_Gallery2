/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.trashed

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.components.SelectionBar
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.common.PhotoPage
import com.cosmic.gallery.feature_node.presentation.mediaview.Deed
import com.cosmic.gallery.feature_node.presentation.util.rememberActivityResult
import com.cosmic.gallery.feature_node.presentation.util.rememberRemover
import com.cosmic.gallery.ui.glass.GlassButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TrashScreen(state: MediaState<Media.UriMedia>, paddingValues: PaddingValues, sharedTransitionScope: SharedTransitionScope, animatedContentScope: AnimatedContentScope, onOpen: (Media.UriMedia) -> Unit) {
    val repository = LocalMediaRepository.current
    val selector = LocalMediaSelector.current
    val scope = rememberCoroutineScope()
    val result = rememberActivityResult(selector::clearSelection)
    val remover = rememberRemover(selector::clearSelection)
    PhotoPage(
        title = stringResource(R.string.trash),
        state = state,
        paddingValues = paddingValues,
        sharedTransitionScope = sharedTransitionScope,
        animatedContentScope = animatedContentScope,
        onOpen = onOpen,
        withDays = false,
        empty = { EmptyMedia(title = stringResource(R.string.no_trash), icon = Icons.Outlined.DeleteOutline) },
        above = { Text(stringResource(R.string.trash_deletion_warning), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        choosing = { chosen ->
            SelectionBar(Modifier.align(Alignment.BottomCenter)) {
                Deed(Icons.Outlined.SelectAll, stringResource(R.string.select_all), isChosen = chosen.size == state.media.size) { selector.addToSelection(state.media.map { it.id }) }
                Deed(Icons.Outlined.RestoreFromTrash, stringResource(R.string.trash_restore)) { scope.launch { repository.trashMedia(result, chosen, false) } }
                Deed(Icons.Outlined.DeleteForever, stringResource(R.string.trash_delete)) { remover.delete(chosen) }
            }
        },
    ) {
        if (state.media.isNotEmpty()) GlassButton(Icons.Outlined.DeleteForever, stringResource(R.string.trash_empty)) { remover.delete(state.media) }
    }
}
