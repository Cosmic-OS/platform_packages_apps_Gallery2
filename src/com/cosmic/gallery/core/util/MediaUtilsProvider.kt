package com.cosmic.gallery.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.cosmic.gallery.core.LocalEventHandler
import com.cosmic.gallery.core.LocalMediaDistributor
import com.cosmic.gallery.core.LocalMediaHandler
import com.cosmic.gallery.core.LocalMediaSelector
import com.cosmic.gallery.core.MediaDistributor
import com.cosmic.gallery.core.MediaHandler
import com.cosmic.gallery.core.MediaSelector
import com.cosmic.gallery.feature_node.domain.util.EventHandler

@Composable
fun SetupMediaProviders(
    eventHandler: EventHandler,
    mediaDistributor: MediaDistributor,
    mediaHandler: MediaHandler,
    mediaSelector: MediaSelector,
    content: @Composable () -> Unit
) = CompositionLocalProvider(
    LocalEventHandler provides eventHandler,
    LocalMediaDistributor provides mediaDistributor,
    LocalMediaHandler provides mediaHandler,
    LocalMediaSelector provides mediaSelector,
    content = content
)
