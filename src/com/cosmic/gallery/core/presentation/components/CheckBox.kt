/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cosmic.gallery.ui.theme.LocalLook

/** Whether something is chosen: a small ball in the colour of the theme. */
@Composable
fun CheckBox(isChecked: Boolean, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val fill by animateColorAsState(if (isChecked) look.accent else Color.Black.copy(alpha = 0.22f), label = "fill")
    val mark by animateFloatAsState(if (isChecked) 1f else 0f, label = "mark")
    Box(modifier.background(fill, CircleShape).border(1.5.dp, Color.White.copy(alpha = if (isChecked) 0.4f else 0.9f), CircleShape), Alignment.Center) {
        Icon(Icons.Rounded.Check, null, Modifier.size(16.dp).scale(mark), tint = look.onAccent)
    }
}
