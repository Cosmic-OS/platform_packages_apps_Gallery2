/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.common

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalMediaDistributor
import com.cosmic.gallery.core.PERMISSIONS
import com.cosmic.gallery.core.maySeePhotos
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.OnGlass
import kotlinx.coroutines.launch

/** Shows [content] once the gallery may see the photos of the phone, and asks for it until then. */
@Composable
fun WithPhotos(content: @Composable () -> Unit) {
    val distributor = LocalMediaDistributor.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    val maySee by distributor.hasPermission.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { distributor.hasPermission.value = context.maySeePhotos() }
    if (maySee) return content()

    var wasRefused by rememberSaveable { mutableStateOf(false) }
    val asker = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        distributor.hasPermission.value = context.maySeePhotos()
        wasRefused = !context.maySeePhotos() && activity?.shouldShowRequestPermissionRationale(PERMISSIONS[0]) == false
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        OnGlass { Box(Modifier.size(96.dp).pane(48.dp), Alignment.Center) { Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurface) } }
        Text(stringResource(R.string.app_name), Modifier.padding(top = 22.dp), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.permission_line),
            Modifier.padding(top = 8.dp, bottom = 26.dp).widthIn(max = 420.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        PillButton(stringResource(if (wasRefused) R.string.open_app_settings else R.string.permission_allow), Modifier.widthIn(min = 220.dp), chosen = true) {
            if (wasRefused) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) else asker.launch(PERMISSIONS)
        }
    }
}
