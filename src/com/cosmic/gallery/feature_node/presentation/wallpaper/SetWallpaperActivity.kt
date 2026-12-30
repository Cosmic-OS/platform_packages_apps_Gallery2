/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.wallpaper

import android.app.WallpaperManager
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.util.tell

/** Passes a photo that should become the wallpaper on to the page of the system that crops it. */
class SetWallpaperActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val photo = intent.data
        if (photo != null) try {
            startActivity(getSystemService(WallpaperManager::class.java).getCropAndSetWallpaperIntent(photo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: RuntimeException) {
            Log.w("SetWallpaper", "Nothing crops it", e)
            tell(R.string.error_toast)
        }
        finish()
    }
}
