/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.vault

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition.Inside
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.cosmic.glass.GlassKind
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaRepository
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.Lock
import com.cosmic.gallery.core.presentation.components.EmptyMedia
import com.cosmic.gallery.core.presentation.components.SelectionBar
import com.cosmic.gallery.core.rememberLock
import com.cosmic.gallery.feature_node.domain.model.Media.UriMedia
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.presentation.common.PhotoPage
import com.cosmic.gallery.feature_node.presentation.mediaview.Deed
import com.cosmic.gallery.feature_node.presentation.mediaview.MediaViewScreen
import com.cosmic.gallery.feature_node.presentation.mediaview.VaultDeeds
import com.cosmic.gallery.feature_node.presentation.picker.PickPhotos
import com.cosmic.gallery.feature_node.presentation.util.Secret
import com.cosmic.gallery.feature_node.presentation.util.mapMediaToItem
import com.cosmic.gallery.feature_node.presentation.util.rememberActivityResult
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.ui.core.Icons as GalleryIcons
import com.cosmic.gallery.ui.core.icons.Encrypted
import com.cosmic.gallery.ui.glass.AskSheet
import com.cosmic.gallery.ui.glass.BackButton
import com.cosmic.gallery.ui.glass.Floating
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.behindGlass
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class VaultViewModel @Inject constructor(val vault: Vault) : ViewModel() {
    val state: StateFlow<MediaState<UriMedia>> = vault.photos.map { all -> if (all == null) MediaState() else mapMediaToItem(all) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaState())

    fun add(uris: List<Uri>, find: suspend (List<Uri>) -> List<UriMedia>) {
        viewModelScope.launch { find(uris).takeIf { it.isNotEmpty() }?.let(vault::add) }
    }
}

/** The locked folder. It closes again when it is left, even for a moment. */
@Composable
fun VaultScreen(paddingValues: PaddingValues, onBack: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    // Another page of the gallery is over this one while photos are chosen for the folder.
    var pickingSince by remember { mutableStateOf<Long?>(null) }
    val lock = rememberLock(stringResource(R.string.vault), stringResource(R.string.vault_unlock_line)) { isOpen = true }
    LaunchedEffect(Unit) { lock.authenticate() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (pickingSince == null) isOpen = false }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        pickingSince?.let { if (SystemClock.elapsedRealtime() - it > 120_000) isOpen = false }
        pickingSince = null
    }
    Secret()
    if (isOpen) Inside(paddingValues) { pickingSince = SystemClock.elapsedRealtime() } else Door(lock, paddingValues, onBack)
}

@Composable
private fun Door(lock: Lock, paddingValues: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().behindGlass().padding(paddingValues)) {
        Box(Modifier.padding(12.dp)) { BackButton(onClick = onBack) }
        Column(Modifier.align(Alignment.Center).padding(32.dp).widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            OnGlass { Box(Modifier.size(96.dp).pane(48.dp), Alignment.Center) { Icon(GalleryIcons.Encrypted, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary) } }
            Text(stringResource(R.string.vault), Modifier.padding(top = 22.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                stringResource(if (lock.isSupported) R.string.vault_line else R.string.vault_needs_lock),
                Modifier.padding(top = 8.dp, bottom = 26.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (lock.isSupported) PillButton(stringResource(R.string.unlock), Modifier.fillMaxWidth(), chosen = true, icon = Icons.Outlined.LockOpen) { lock.authenticate() }
            else PillButton(stringResource(R.string.set_screen_lock), Modifier.fillMaxWidth(), chosen = true) { context.startActivity(Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD)) }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Inside(paddingValues: PaddingValues, onPick: () -> Unit) {
    val viewModel = hiltViewModel<VaultViewModel>()
    val repository = LocalMediaRepository.current
    val selector = LocalMediaSelector.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var seen by remember { mutableStateOf<Long?>(null) }
    var about by remember { mutableStateOf<List<UriMedia>>(emptyList()) }
    val deleteSheet = rememberAppBottomSheetState()
    val picker = rememberLauncherForActivityResult(PickPhotos()) { viewModel.add(it, repository::find) }
    BackHandler(seen != null) { seen = null }
    SharedTransitionLayout {
        val shared = this
        AnimatedContent(seen, transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) }, label = "vault") { id ->
            if (id != null) MediaViewScreen(
                state,
                id,
                shared,
                this,
                deeds = VaultDeeds({ viewModel.vault.giveBack(listOf(it)) }, { viewModel.vault.delete(listOf(it)) }),
            ) { seen = null }
            else PhotoPage(
                title = stringResource(R.string.vault),
                state = state,
                paddingValues = paddingValues,
                sharedTransitionScope = shared,
                animatedContentScope = this,
                onOpen = { seen = it.id },
                empty = { EmptyMedia(title = stringResource(R.string.vault_empty), icon = GalleryIcons.Encrypted) },
                choosing = { chosen ->
                    SelectionBar(Modifier.align(Alignment.BottomCenter)) {
                        Deed(Icons.Outlined.SelectAll, stringResource(R.string.select_all), isChosen = chosen.size == state.media.size) { selector.addToSelection(state.media.map { it.id }) }
                        Deed(Icons.Outlined.LockOpen, stringResource(R.string.take_out)) {
                            viewModel.vault.giveBack(chosen)
                            selector.clearSelection()
                        }
                        Deed(Icons.Outlined.DeleteForever, stringResource(R.string.trash_delete)) {
                            about = chosen
                            scope.launch { deleteSheet.show() }
                        }
                    }
                },
            ) {
                GlassButton(Icons.Outlined.Add, stringResource(R.string.vault_add)) {
                    onPick()
                    picker.launch(Unit)
                }
            }
        }
    }
    AskSheet(deleteSheet, pluralStringResource(R.plurals.delete_question, about.size, about.size), stringResource(R.string.vault_delete_line), stringResource(R.string.trash_delete)) {
        viewModel.vault.delete(about)
        selector.clearSelection()
    }
}

/** Shows how far the vault is with what it was given, wherever in the gallery one is, and asks whether the open copies can go. */
@Composable
fun VaultWork(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val vault = remember { Vault.of(context) }
    val repository = LocalMediaRepository.current
    val progress by vault.progress.collectAsStateWithLifecycle()
    val left by vault.added.collectAsStateWithLifecycle()
    val result = rememberActivityResult()
    LaunchedEffect(left, progress == null) {
        if (left.isEmpty() || progress != null) return@LaunchedEffect
        repository.deleteUris(result, left)
        vault.wasAsked()
    }
    var last by remember { mutableFloatStateOf(0f) }
    progress?.let { last = it }
    AnimatedVisibility(progress != null, modifier, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) {
        Floating {
            OnGlass {
                Row(Modifier.statusBarsPadding().padding(12.dp).height(44.dp).pane(22.dp, GlassKind.SHEET).padding(horizontal = 18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Icon(GalleryIcons.Encrypted, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.vault_working, (last * 100).roundToInt()), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
