/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.work.Configuration
import androidx.work.WorkManager
import app.cosmic.pages.CosmicPages
import app.cosmic.pages.PageBook
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.maySeePhotos
import com.cosmic.gallery.core.workers.readNewPhotos
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltAndroidApp(Application::class)
class GalleryApp : Hilt_GalleryApp(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var workManager: Lazy<WorkManager>

    @Inject lateinit var distributor: MediaDistributor

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        CosmicPages.install(this, object : PageBook {})
        distributor.hasPermission.value = maySeePhotos()
        // New photos are read as they come, but not each on its own.
        ProcessLifecycleOwner.get().lifecycleScope.launch {
            distributor.everything.filter { it.isNotEmpty() }.map { all -> all.size to all.maxOf { it.timestamp } }.distinctUntilChanged().debounce(3_000).collect { workManager.get().readNewPhotos() }
        }
    }
}
