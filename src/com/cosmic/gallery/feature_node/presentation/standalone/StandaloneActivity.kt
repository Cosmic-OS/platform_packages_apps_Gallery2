/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.standalone

import android.app.KeyguardManager
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosmic.gallery.core.GalleryPage
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.presentation.mediaview.MediaViewScreen
import com.cosmic.gallery.feature_node.presentation.util.isForAll
import com.cosmic.gallery.ui.glass.Pages
import com.cosmic.gallery.vault.VaultWork
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** Shows what another app has at hand, or what the camera just took. */
@AndroidEntryPoint(ComponentActivity::class)
class StandaloneActivity : Hilt_StandaloneActivity() {

    @Inject lateinit var repository: MediaRepository

    @Inject lateinit var distributor: MediaDistributor

    private val selector = MediaSelector()

    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        val action = intent.action.orEmpty()
        val isSecure = action == MediaStore.ACTION_REVIEW_SECURE
        setShowWhenLocked(isSecure)
        val clip = intent.clipData
        val uris = (listOfNotNull(intent.data) + List(clip?.itemCount ?: 0) { clip?.getItemAt(it)?.uri }.filterNotNull()).filter { it.isForAll() }.distinct()
        if (uris.isEmpty()) return finish()
        // Over the lock screen only the photos that were named may be seen, not the others of their album.
        val withAlbum = !isSecure && action.contains("REVIEW")
        val isOverLock = isSecure && getSystemService(KeyguardManager::class.java).isDeviceLocked
        setContent {
            GalleryPage(repository, distributor, selector) {
                Pages {
                    val viewModel = hiltViewModel<StandaloneViewModel>()
                    val state by remember { viewModel.show(uris, withAlbum) }.collectAsStateWithLifecycle()
                    val first by viewModel.first.collectAsStateWithLifecycle()
                    MediaViewScreen(state, first, null, null, isOverLock = isOverLock) { finish() }
                    VaultWork()
                }
            }
        }
    }
}
