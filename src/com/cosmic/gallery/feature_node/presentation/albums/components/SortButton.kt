/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.albums.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.cosmic.gallery.R
import com.cosmic.gallery.core.FilterKind
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.data.data_source.albums
import com.cosmic.gallery.feature_node.domain.util.OrderType
import com.cosmic.gallery.ui.glass.Between
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.GlassMenu

/** By what something is put in order, and in which direction. */
@Composable
fun SortButton(sort: Settings.Album.LastSort, onSort: (Settings.Album.LastSort) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        GlassButton(Icons.AutoMirrored.Outlined.Sort, stringResource(R.string.sort)) { isOpen = true }
        GlassMenu(isOpen, { isOpen = false }) {
            @Composable
            fun choice(name: Int, isOn: Boolean, to: Settings.Album.LastSort) = DropdownMenuItem(
                text = { Text(stringResource(name)) },
                onClick = { onSort(to); isOpen = false },
                trailingIcon = { if (isOn) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) },
            )
            choice(R.string.sort_by_date_taken, sort.kind == FilterKind.DATE, sort.copy(kind = FilterKind.DATE))
            choice(R.string.sort_by_date_modified, sort.kind == FilterKind.DATE_MODIFIED, sort.copy(kind = FilterKind.DATE_MODIFIED))
            choice(R.string.sort_by_file_name, sort.kind == FilterKind.NAME, sort.copy(kind = FilterKind.NAME))
            Between(withIcon = false)
            choice(R.string.sort_descending, sort.orderType == OrderType.Descending, sort.copy(orderType = OrderType.Descending))
            choice(R.string.sort_ascending, sort.orderType == OrderType.Ascending, sort.copy(orderType = OrderType.Ascending))
        }
    }
}
