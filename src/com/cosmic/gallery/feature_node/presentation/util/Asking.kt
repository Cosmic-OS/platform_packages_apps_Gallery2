/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import android.app.Activity
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.getUri
import kotlinx.coroutines.launch

/** For what the system asks the user about: [onDone] follows if they agree. */
@Composable
fun rememberActivityResult(onDone: () -> Unit = {}): ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult> {
    val done by rememberUpdatedState(onDone)
    return rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { if (it.resultCode == Activity.RESULT_OK) done() }
}

/** Changes photos, once that is allowed. What is to be done tells whether it worked. */
class Writer(private val ask: (List<Uri>, suspend () -> Boolean) -> Unit) {
    fun change(media: List<Media>, how: suspend () -> Boolean) {
        if (media.isNotEmpty()) ask(media.map { it.getUri() }, how)
    }
}

@Composable
fun rememberWriter(onDone: () -> Unit = {}): Writer {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    val waiting = remember { mutableStateOf<(suspend () -> Boolean)?>(null) }
    val result = rememberActivityResult {
        val how = waiting.value ?: return@rememberActivityResult
        waiting.value = null
        scope.launch { if (how()) done() else context.tell(R.string.error_toast) }
    }
    return remember(result) {
        Writer { uris, how ->
            waiting.value = how
            result.launch(IntentSenderRequest.Builder(MediaStore.createWriteRequest(context.contentResolver, uris).intentSender).build())
        }
    }
}
