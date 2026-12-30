/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.cosmic.glass.GlassKind
import app.cosmic.glass.glass
import com.cosmic.gallery.ui.theme.LocalLook

/** A place to write something, on a sheet. */
@Composable
fun GlassField(text: String, label: String, modifier: Modifier = Modifier, isSingle: Boolean = false, onChange: (String) -> Unit) {
    val ink = LocalContentColor.current
    BasicTextField(
        value = text,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = isSingle,
        minLines = if (isSingle) 1 else 3,
        maxLines = if (isSingle) 1 else 6,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink),
        cursorBrush = SolidColor(LocalLook.current.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (isSingle) ImeAction.Done else ImeAction.Default),
    ) { field ->
        Column(Modifier.pane(20.dp, GlassKind.CHIP).padding(horizontal = 18.dp, vertical = 11.dp)) {
            Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Box(Modifier.padding(top = 3.dp)) { field() }
        }
    }
}
