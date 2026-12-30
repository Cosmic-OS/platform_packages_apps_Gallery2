/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.main

import android.os.Bundle
import android.view.WindowManager
import android.widget.Gallery
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cosmic.gallery.core.GalleryPage
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.repository.MediaRepository
import com.cosmic.gallery.feature_node.presentation.common.WithPhotos
import com.cosmic.gallery.ui.glass.Pages
import com.cosmic.gallery.vault.VaultWork
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint(ComponentActivity::class)
class MainActivity : Hilt_MainActivity() {

    @Inject lateinit var repository: MediaRepository

    @Inject lateinit var distributor: MediaDistributor

    @Inject lateinit var selector: MediaSelector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        lifecycleScope.launch {
            Settings.Misc.getSecureMode(this@MainActivity).collect { window.setFlags(if (it) WindowManager.LayoutParams.FLAG_SECURE else 0, WindowManager.LayoutParams.FLAG_SECURE) }
        }
        setContent {
            GalleryPage(repository, distributor, selector) {
                Pages { WithPhotos { Gallery() } }
            }
        }
    }

    @Composable
    private fun Gallery() {
        val navController = rememberNavController()
        val entry by navController.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val isScrolling = remember { mutableStateOf(false) }
        val isSelecting by selector.isSelectionActive.collectAsStateWithLifecycle()
        Box(Modifier.fillMaxSize()) {
            Navigation(navController, WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical).asPaddingValues(), isScrolling)
            AnimatedVisibility(
                route in MAIN_PAGES && !isSelecting,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
            ) { TabBar(route) { navController.open(it) } }
            VaultWork(Modifier.align(Alignment.TopCenter))
        }
    }
}
