/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cosmic.glass.glass
import com.cosmic.gallery.ui.theme.LocalLook

/** What stands above a card, on the sky. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(start = 8.dp, top = 22.dp, bottom = 10.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

/** A row of a card or a sheet. */
@Composable
fun Line(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    colour: Color = Color.Unspecified,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit = {},
) = Row(
    modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.combinedClickable(enabled, onLongClick = onLongClick, role = Role.Button, onClick = onClick) else Modifier)
        .alpha(if (enabled) 1f else 0.42f)
        .defaultMinSize(minHeight = 62.dp)
        .padding(horizontal = 18.dp, vertical = 11.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    val ink = if (colour == Color.Unspecified) LocalContentColor.current else colour
    if (icon != null) Icon(icon, null, Modifier.size(24.dp), tint = if (colour == Color.Unspecified) MaterialTheme.colorScheme.primary else colour)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = ink)
        if (!summary.isNullOrBlank()) Text(summary, style = MaterialTheme.typography.bodySmall, color = if (colour == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else colour)
    }
    end()
}

/** A row that is on or off. */
@Composable
fun SwitchLine(title: String, on: Boolean, modifier: Modifier = Modifier, summary: String? = null, icon: ImageVector? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val look = LocalLook.current
    Line(title, modifier.toggleable(on, enabled, Role.Switch, onValueChange = onChange), summary, icon, enabled = enabled) {
        Switch(on, null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = look.accent, checkedThumbColor = look.onAccent, uncheckedTrackColor = LocalContentColor.current.copy(alpha = 0.12f), uncheckedBorderColor = Color.Transparent))
    }
}

/** Between two rows, from where their text begins. */
@Composable
fun Between(withIcon: Boolean = true) = HorizontalDivider(Modifier.padding(start = if (withIcon) 58.dp else 18.dp, end = 18.dp), 0.7.dp, LocalContentColor.current.copy(alpha = 0.13f))

/** Several [rows] with a line between each two. */
@Composable
fun ColumnScope.Rows(vararg rows: (@Composable () -> Unit)?, withIcons: Boolean = true) = rows.filterNotNull().forEachIndexed { i, row ->
    if (i > 0) Between(withIcons)
    row()
}
