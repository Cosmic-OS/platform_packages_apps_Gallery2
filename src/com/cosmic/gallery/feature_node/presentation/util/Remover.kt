/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.ui.glass.AskSheet
import kotlinx.coroutines.launch

/** Puts photos into the bin at once. What would be gone for good is asked about first. */
class Remover(val remove: (List<Media>) -> Unit, val delete: (List<Media>) -> Unit)

@Composable
fun rememberRemover(onDone: () -> Unit = {}): Remover {
    val repository = LocalMediaRepository.current
    val scope = rememberCoroutineScope()
    val sheet = rememberAppBottomSheetState()
    val usesTrash by Settings.Misc.rememberTrashEnabled()
    val result = rememberActivityResult(onDone)
    var about by remember { mutableStateOf<List<Media>>(emptyList()) }
    fun delete(media: List<Media>) {
        if (media.isEmpty()) return
        about = media
        scope.launch { sheet.show() }
    }
    AskSheet(sheet, pluralStringResource(R.plurals.delete_question, about.size, about.size), stringResource(R.string.delete_line), stringResource(R.string.trash_delete)) { repository.deleteMedia(result, about) }
    return Remover({ media -> if (usesTrash) scope.launch { repository.trashMedia(result, media) } else delete(media) }, ::delete)
}
