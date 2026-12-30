/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cosmic.gallery.R
import com.cosmic.gallery.ui.glass.GlassCard

/** Stands where there is nothing yet. */
@Composable
fun EmptyMedia(modifier: Modifier = Modifier, title: String = stringResource(R.string.no_media_title), icon: ImageVector = Icons.Outlined.Photo) =
    Column(modifier.padding(32.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
        GlassCard(Modifier.size(104.dp), corner = 52.dp) { Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary) } }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
