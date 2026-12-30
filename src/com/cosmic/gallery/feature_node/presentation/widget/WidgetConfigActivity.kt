/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.widget

import android.app.Activity.RESULT_CANCELED
import android.app.Activity.RESULT_OK
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.cosmic.gallery.core.GalleryPage
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.presentation.common.WithPhotos
import com.cosmic.gallery.feature_node.presentation.picker.PickerScreen
import com.cosmic.gallery.ui.glass.Pages
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Asks which photos a widget shows, when it is put on the home screen and whenever it is changed. */
@AndroidEntryPoint(ComponentActivity::class)
class WidgetConfigActivity : Hilt_WidgetConfigActivity() {

    @Inject lateinit var repository: MediaRepository

    @Inject lateinit var distributor: MediaDistributor

    private val selector = MediaSelector()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val manager = AppWidgetManager.getInstance(this)
        val provider = manager.getAppWidgetInfo(id)?.provider ?: return finish()
        val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, answer)
        enableEdgeToEdge()
        setContent {
            GalleryPage(repository, distributor, selector) {
                Pages {
                    WithPhotos {
                        PickerScreen(listOf("image/*"), provider.className == OnePhotoWidget::class.java.name, ::finish) { chosen ->
                            lifecycleScope.launch {
                                PhotoWidget.make(applicationContext, id, chosen.take(9).map { it.getUri() })
                                PhotoWidget.show(applicationContext, manager, id)
                                setResult(RESULT_OK, answer)
                                finish()
                            }
                        }
                    }
                }
            }
        }
    }
}
