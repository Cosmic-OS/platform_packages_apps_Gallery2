/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.picker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

/** Lets the user choose photos of the gallery for the gallery itself. */
class PickPhotos(private val isOne: Boolean = false, private val type: String = "*/*") : ActivityResultContract<Unit, List<Uri>>() {

    override fun createIntent(context: Context, input: Unit) = Intent(context, PickerActivity::class.java).setType(type).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, !isOne)

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip = intent.clipData ?: return listOfNotNull(intent.data)
        return List(clip.itemCount) { clip.getItemAt(it).uri }
    }
}
