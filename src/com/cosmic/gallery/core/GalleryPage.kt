/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.ui.theme.GalleryTheme

val LocalMediaRepository = staticCompositionLocalOf<MediaRepository> { error("Not in the gallery") }

/** What any page of the gallery needs around it. The [selector] is the page's own if it chooses photos for another app. */
@Composable
fun GalleryPage(repository: MediaRepository, distributor: MediaDistributor, selector: MediaSelector, content: @Composable () -> Unit) =
    GalleryTheme {
        CompositionLocalProvider(
            LocalMediaRepository provides repository,
            LocalMediaDistributor provides distributor,
            LocalMediaSelector provides selector,
            content = content,
        )
    }

/** What the gallery has to be allowed to show photos. Without knowing places it still works. */
val PERMISSIONS = arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.ACCESS_MEDIA_LOCATION)

fun Context.maySeePhotos() = PERMISSIONS.take(2).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
