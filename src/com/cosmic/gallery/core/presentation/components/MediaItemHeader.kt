/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core.presentation.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cosmic.gallery.R

/** A day or a month among the photos. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaItemHeader(text: String, isBig: Boolean, isSelecting: Boolean, isChosen: Boolean, modifier: Modifier = Modifier, onSelect: () -> Unit) = Row(
    modifier
        .fillMaxWidth()
        .combinedClickable(interactionSource = null, indication = null, onLongClick = onSelect, onClick = { if (isSelecting) onSelect() })
        .padding(start = 14.dp, end = 14.dp, top = if (isBig) 30.dp else 20.dp, bottom = if (isBig) 4.dp else 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text.replace("Today", stringResource(R.string.header_today)).replace("Yesterday", stringResource(R.string.header_yesterday)),
        Modifier.weight(1f).semantics { heading() },
        style = if (isBig) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
    )
    AnimatedVisibility(isSelecting && !isBig) { CheckBox(isChecked = isChosen, modifier = Modifier.size(24.dp)) }
}
