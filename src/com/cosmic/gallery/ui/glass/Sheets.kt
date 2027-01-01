/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import app.cosmic.glass.GlassKind
import app.cosmic.glass.glass
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.util.AppBottomSheetState
import com.cosmic.gallery.ui.theme.LocalLook
import kotlinx.coroutines.launch

/** A sheet that is only there while [state] is shown. [content] can close it. */
@Composable
fun StateSheet(state: AppBottomSheetState, modifier: Modifier = Modifier, content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit) {
    if (!state.isVisible) return
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> Unit = { then ->
        scope.launch {
            state.hide()
            then()
        }
    }
    GlassSheet(onDismissRequest = { close {} }, modifier = modifier, sheetState = state.sheetState) { content(close) }
}

/** What a sheet is about, in the letters of the theme. */
@Composable
fun SheetTitle(title: String, line: String? = null, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 10.dp)) {
    Text(title, style = MaterialTheme.typography.headlineSmall)
    if (line != null) Text(line, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The answers at the end of a sheet: [no] leaves it, [yes] goes on. */
@Composable
fun Answers(yes: String, onYes: () -> Unit, no: String? = null, onNo: () -> Unit = {}, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Row(modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp), Arrangement.spacedBy(12.dp)) {
        if (no != null) PillButton(no, Modifier.weight(1f), onClick = onNo)
        PillButton(yes, Modifier.weight(1f), chosen = true, enabled = enabled, onClick = onYes)
    }

/** A wide button of glass. [chosen] fills it with the colour of the theme. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, chosen: Boolean = false, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val look = LocalLook.current
    val ink = if (chosen) look.onAccent else LocalContentColor.current
    val touch = remember { MutableInteractionSource() }
    Row(
        modifier
            .height(50.dp)
            .pane(25.dp, if (chosen) GlassKind.CHOSEN else GlassKind.CHIP, if (chosen) look.accent else null, touch)
            .clip(RoundedCornerShape(25.dp))
            .clickable(touch, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.42f)
            .padding(horizontal = 18.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A question before something happens. */
@Composable
fun AskSheet(state: AppBottomSheetState, title: String, line: String, yes: String, onYes: () -> Unit) = StateSheet(state) { close ->
    SheetTitle(title, line)
    Answers(yes, { close(onYes) }, stringResource(R.string.action_cancel), { close {} })
}
