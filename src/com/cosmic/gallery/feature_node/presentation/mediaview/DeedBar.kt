/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.canMakeActions
import com.cosmic.gallery.feature_node.domain.util.isFavorite
import com.cosmic.gallery.feature_node.domain.util.isTrashed
import com.cosmic.gallery.feature_node.presentation.util.edit
import com.cosmic.gallery.feature_node.presentation.util.openWith
import com.cosmic.gallery.feature_node.presentation.util.rememberActivityResult
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberRemover
import com.cosmic.gallery.feature_node.presentation.util.shareMedia
import com.cosmic.gallery.ui.glass.AskSheet
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass
import kotlinx.coroutines.launch

/** What is done with a photo most often. */
@Composable
fun DeedBar(media: Media.UriMedia, deeds: VaultDeeds?) {
    val context = LocalContext.current
    val repository = LocalMediaRepository.current
    val scope = rememberCoroutineScope()
    val usesTrash by Settings.Misc.rememberTrashEnabled()
    val result = rememberActivityResult()
    val remover = rememberRemover()
    val deleteSheet = rememberAppBottomSheetState()
    Floating {
        OnGlass {
            Row(Modifier.navigationBarsPadding().padding(16.dp).widthIn(max = 460.dp).fillMaxWidth().pane(32.dp, GlassKind.SHEET).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    deeds != null -> {
                        Deed(Icons.Outlined.LockOpen, stringResource(R.string.take_out)) { deeds.giveBack(media) }
                        Deed(Icons.Outlined.DeleteOutline, stringResource(R.string.trash_delete)) { scope.launch { deleteSheet.show() } }
                    }
                    media.isTrashed -> {
                        Deed(Icons.Outlined.RestoreFromTrash, stringResource(R.string.trash_restore)) { scope.launch { repository.trashMedia(result, listOf(media), false) } }
                        Deed(Icons.Outlined.DeleteForever, stringResource(R.string.trash_delete)) { remover.delete(listOf(media)) }
                    }
                    else -> {
                        Deed(Icons.Outlined.Share, stringResource(R.string.share)) { context.shareMedia(listOf(media)) }
                        if (media.canMakeActions) Deed(if (media.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, stringResource(R.string.favorite), if (media.isFavorite) LocalLook.current.accent else null) {
                            repository.toggleFavorite(result, listOf(media))
                        }
                        Deed(Icons.Outlined.Edit, stringResource(R.string.edit)) { context.edit(media) }
                        if (media.canMakeActions) Deed(Icons.Outlined.DeleteOutline, stringResource(if (usesTrash) R.string.trash else R.string.trash_delete)) { remover.remove(listOf(media)) }
                        else Deed(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.open_with)) { context.openWith(media) }
                    }
                }
            }
        }
    }
    if (deeds != null) AskSheet(deleteSheet, stringResource(R.string.dialog_delete), stringResource(R.string.vault_delete_line), stringResource(R.string.trash_delete)) { deeds.delete(media) }
}

/** One of the things that can be done, by its sign and its name. */
@Composable
fun RowScope.Deed(icon: ImageVector, name: String, colour: Color? = null, isChosen: Boolean = false, onClick: () -> Unit) {
    val look = LocalLook.current
    Column(
        Modifier.weight(1f).height(56.dp).then(if (isChosen) Modifier.pane(26.dp, GlassKind.CHOSEN, look.accent) else Modifier).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onClick),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        val ink = if (isChosen) look.onAccent else look.cardInk
        Icon(icon, null, Modifier.size(22.dp), tint = colour ?: ink)
        Text(name, color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
