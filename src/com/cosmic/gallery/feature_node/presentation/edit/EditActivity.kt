/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cosmic.gallery.core.GalleryPage
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.presentation.util.edit
import com.cosmic.gallery.ui.glass.Pages
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint(ComponentActivity::class)
class EditActivity : Hilt_EditActivity() {

    @Inject lateinit var repository: MediaRepository

    @Inject lateinit var distributor: MediaDistributor

    private val selector = MediaSelector()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        val uri = intent.data ?: return finish()
        setContent {
            GalleryPage(repository, distributor, selector) {
                Pages {
                    EditScreen(uri, ::finish) { saved ->
                        setResult(RESULT_OK, Intent().setData(saved).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        finish()
                    }
                }
            }
        }
    }

    companion object {
        fun launchEditor(context: Context, uri: Uri) = context.startActivity(Intent(context, EditActivity::class.java).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
