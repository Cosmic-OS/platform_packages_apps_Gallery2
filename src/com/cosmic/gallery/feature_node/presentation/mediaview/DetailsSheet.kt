/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.mediaview

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaMetadata
import com.cosmic.gallery.feature_node.domain.util.canMakeActions
import com.cosmic.gallery.feature_node.domain.util.isImage
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.presentation.albums.components.ToAlbumSheet
import com.cosmic.gallery.feature_node.presentation.util.AppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.Writer
import com.cosmic.gallery.feature_node.presentation.util.copyToClipboard
import com.cosmic.gallery.feature_node.presentation.util.dayAndTime
import com.cosmic.gallery.feature_node.presentation.util.edit
import com.cosmic.gallery.feature_node.presentation.util.formatMinSec
import com.cosmic.gallery.feature_node.presentation.util.formatSize
import com.cosmic.gallery.feature_node.presentation.util.openWith
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.rememberFeedbackManager
import com.cosmic.gallery.feature_node.presentation.util.rememberWriter
import com.cosmic.gallery.feature_node.presentation.util.showOnMap
import com.cosmic.gallery.feature_node.presentation.util.useAs
import com.cosmic.gallery.ui.glass.Answers
import com.cosmic.gallery.ui.glass.AskSheet
import com.cosmic.gallery.ui.glass.GlassField
import com.cosmic.gallery.ui.glass.Line
import com.cosmic.gallery.ui.glass.Rows
import com.cosmic.gallery.ui.glass.SheetTitle
import com.cosmic.gallery.ui.glass.StateSheet
import com.cosmic.gallery.ui.glass.pane
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is known about a photo, and what else can be done with it. */
@Composable
fun DetailsSheet(state: AppBottomSheetState, media: Media.UriMedia, viewModel: MediaViewViewModel, isInVault: Boolean) {
    val context = LocalContext.current
    val repository = LocalMediaRepository.current
    val scope = rememberCoroutineScope()
    val feedback = rememberFeedbackManager()
    val writer = rememberWriter()
    val told by remember(media.id) { viewModel.metadata(media) }.collectAsStateWithLifecycle(null)
    val editSheet = rememberAppBottomSheetState()
    val copySheet = rememberAppBottomSheetState()
    val moveSheet = rememberAppBottomSheetState()
    val placeSheet = rememberAppBottomSheetState()
    val revertSheet = rememberAppBottomSheetState()
    val vaultSheet = rememberAppBottomSheetState()
    var wasEdited by remember(media.id) { mutableStateOf(false) }
    LaunchedEffect(media.id, media.timestamp, state.isVisible) { wasEdited = withContext(Dispatchers.IO) { viewModel.wasEdited(media) } }

    StateSheet(state) { close ->
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (media.definedTimestamp > 0) {
                val (day, time) = remember(media.definedTimestamp) { media.definedTimestamp.dayAndTime(context) }
                SheetTitle(day, time)
            }
            told?.imageDescription?.let { Text(it, Modifier.padding(horizontal = 26.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyLarge) }
            if (!isInVault) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
                if (media.canMakeActions) {
                    Tile(Icons.AutoMirrored.Outlined.DriveFileMove, R.string.move) { close { scope.launch { moveSheet.show() } } }
                    Tile(Icons.Outlined.CopyAll, R.string.copy) { close { scope.launch { copySheet.show() } } }
                    Tile(Icons.Outlined.Lock, R.string.vault) { close { scope.launch { vaultSheet.show() } } }
                }
                if (media.isImage) {
                    if (media.canMakeActions && media.mimeType in listOf("image/jpeg", "image/webp", "image/png")) Tile(Icons.AutoMirrored.Outlined.RotateRight, R.string.rotate) {
                        feedback.vibrate()
                        close { writer.change(listOf(media)) { repository.rotateImage(media, 90) } }
                    }
                    Tile(Icons.Outlined.Wallpaper, R.string.set_as) { close { context.useAs(media) } }
                }
                Tile(Icons.Outlined.ContentCopy, R.string.copy_to_clipboard) { close { context.copyToClipboard(media) } }
                Tile(Icons.AutoMirrored.Outlined.OpenInNew, R.string.open_with) { close { context.openWith(media) } }
            }
            Rows(
                {
                    Line(
                        media.label,
                        summary = media.relativePath.ifEmpty { null },
                        icon = if (media.isVideo) Icons.Outlined.Movie else Icons.Outlined.Photo,
                        onClick = if (media.canMakeActions) ({ close { scope.launch { editSheet.show() } } }) else null,
                    ) { if (media.canMakeActions) Icon(Icons.Outlined.Edit, stringResource(R.string.edit), Modifier.size(20.dp)) }
                },
                { Line(measures(media, told), summary = listOfNotNull(media.mimeType.substringAfter('/').uppercase(), formatSize(media.size).takeIf { media.size > 0 }).joinToString(" · "), icon = Icons.Outlined.AspectRatio) },
                told?.camera?.let { camera -> { Line(camera, summary = told?.exposure.orEmpty().joinToString(" · "), icon = Icons.Outlined.CameraAlt) } },
                told?.formattedCords?.let { numbers ->
                    {
                        Line(told?.gpsLocationName ?: numbers, summary = numbers.takeIf { told?.gpsLocationName != null }, icon = Icons.Outlined.Place, onClick = { told?.let { context.showOnMap(it.gpsLatitude!!, it.gpsLongitude!!) } }) {
                            if (media.isImage && media.canMakeActions) IconButton({ close { scope.launch { placeSheet.show() } } }) { Icon(Icons.Outlined.LocationOff, stringResource(R.string.delete_location), Modifier.size(20.dp)) }
                        }
                    }
                },
                if (wasEdited) ({ Line(stringResource(R.string.take_back_edits), summary = stringResource(R.string.take_back_edits_line), icon = Icons.Outlined.Restore, onClick = { close { scope.launch { revertSheet.show() } } }) }) else null,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
    AskSheet(placeSheet, stringResource(R.string.delete_location), stringResource(R.string.delete_location_line), stringResource(R.string.remove)) { writer.change(listOf(media)) { repository.deleteMediaGPSMetadata(media) } }
    AskSheet(revertSheet, stringResource(R.string.take_back_edits), stringResource(R.string.take_back_edits_question), stringResource(R.string.take_back)) { writer.change(listOf(media)) { viewModel.takeBackEdits(media) } }
    AskSheet(vaultSheet, stringResource(R.string.lock_away), stringResource(R.string.lock_away_line), stringResource(R.string.lock_away)) { viewModel.lockAway(listOf(media)) }
    ToAlbumSheet(copySheet, listOf(media), isCopy = true)
    ToAlbumSheet(moveSheet, listOf(media), isCopy = false)
    WordsSheet(editSheet, media, told?.imageDescription.orEmpty(), writer)
}

@Composable
private fun measures(media: Media, told: MediaMetadata?): String {
    val size = told?.takeIf { it.width > 0 && it.height > 0 }?.let { "${it.width} × ${it.height}" }
    val points = told?.takeIf { media.isImage && size != null }?.let { "%.1f MP".format(it.width.toLong() * it.height / 1_000_000f) }
    val rate = told?.frameRate?.takeIf { media.isVideo }?.let { stringResource(R.string.pictures_a_second, it.roundToInt()) }
    return listOfNotNull(size, points, rate, media.duration?.takeIf { media.isVideo }.formatMinSec().takeIf { media.isVideo }).joinToString(" · ").ifEmpty { stringResource(R.string.type_size) }
}

@Composable
private fun Tile(icon: ImageVector, name: Int, touch: MutableInteractionSource = remember { MutableInteractionSource() }, onClick: () -> Unit) = Column(
    Modifier.width(84.dp).pane(22.dp, GlassKind.CHIP, touch = touch).clip(RoundedCornerShape(22.dp)).clickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 13.dp),
    Arrangement.spacedBy(7.dp),
    Alignment.CenterHorizontally,
) {
    Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
    Text(stringResource(name), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The name of a photo and what is written about it. */
@Composable
private fun WordsSheet(state: AppBottomSheetState, media: Media.UriMedia, words: String, writer: Writer) {
    val repository = LocalMediaRepository.current
    val end = media.label.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    var name by rememberSaveable(media.id, state.isVisible) { mutableStateOf(media.label.removeSuffix(end)) }
    var about by rememberSaveable(media.id, state.isVisible, words) { mutableStateOf(words) }
    StateSheet(state) { close ->
        SheetTitle(stringResource(R.string.name_and_words))
        Column(Modifier.padding(horizontal = 22.dp), Arrangement.spacedBy(10.dp)) {
            GlassField(name, stringResource(R.string.label), isSingle = true) { name = it.filter { letter -> letter !in "/\\:*?\"<>|" && !letter.isISOControl() } }
            GlassField(about, stringResource(R.string.description)) { about = it }
        }
        Answers(
            stringResource(R.string.save),
            {
                close {
                    writer.change(listOf(media)) {
                        val described = about.trim() == words || repository.updateMediaDescription(media, about.trim())
                        val named = name.trim() + end == media.label || repository.renameMedia(media, name.trim() + end)
                        described && named
                    }
                }
            },
            stringResource(R.string.action_cancel),
            { close {} },
            enabled = name.isNotBlank() && !name.trim().startsWith('.'),
        )
    }
}
