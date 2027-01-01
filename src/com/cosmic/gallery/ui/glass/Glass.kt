/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.annotation.OptIn
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cosmic.glass.Backdrop
import app.cosmic.glass.GlassKind
import app.cosmic.glass.LocalBackdrop
import app.cosmic.glass.glass
import app.cosmic.glass.keepFor
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass

/** The page as it is seen through what floats above it, such as bars and sheets. */
val LocalPage = staticCompositionLocalOf<Backdrop?> { null }

/** The pages that are there now, the newest last. While one turns into another there are two. */
private val LocalPages = staticCompositionLocalOf<SnapshotStateList<Any>?> { null }

/** Holds the pages of an activity and what floats above them. */
@Composable
fun Pages(content: @Composable () -> Unit) {
    val page = remember { Backdrop() }
    val pages = remember { mutableStateListOf<Any>() }
    CompositionLocalProvider(LocalPage provides page, LocalPages provides pages, content = content)
}

/** What this draws is seen through the glass that floats above it. [moving] reads whatever moves it, such as how far it is scrolled. */
@Composable
fun Modifier.behindGlass(moving: () -> Unit = {}): Modifier {
    val page = LocalPage.current ?: return this
    val pages = LocalPages.current ?: return this
    val me = remember { Any() }
    DisposableEffect(pages) {
        pages += me
        onDispose { pages -= me }
    }
    // There is one picture for the glass. If a page that leaves kept itself there too, each would show the other.
    val isNewest by remember(pages) { derivedStateOf { pages.lastOrNull().let { it == null || it === me } } }
    if (!isNewest) return this
    return keepFor(page, LocalView.current, LocalLook.current.sky, moving = moving)
}

/** A pane of the theme's glass, or of a [colour]. It gives way under a finger if it is told of its [touch]. */
@Composable
fun Modifier.pane(corner: Dp = 26.dp, kind: GlassKind = GlassKind.CARD, colour: Color? = null, touch: InteractionSource? = null): Modifier {
    val look = LocalLook.current
    return glass(corner, colour ?: look.tint, kind, look.theme.glass, touch = touch)
}

/** Everything in here floats above the page, and shows it through its glass. */
@Composable
fun Floating(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalBackdrop provides (LocalPage.current ?: LocalBackdrop.current), content = content)

/** A card on the sky. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    kind: GlassKind = GlassKind.CARD,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) = OnGlass {
    Column(
        modifier
            .pane(corner, kind)
            .clip(RoundedCornerShape(corner))
            .then(if (onClick != null) Modifier.clickable(enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(padding),
        content = content,
    )
}

/** A round button of glass. [chosen] fills it with the colour of the theme. */
@Composable
fun GlassButton(icon: ImageVector, says: String?, modifier: Modifier = Modifier, size: Dp = 44.dp, enabled: Boolean = true, chosen: Boolean = false, onClick: () -> Unit) = OnGlass {
    val look = LocalLook.current
    val touch = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(size)
            .pane(size / 2, if (chosen) GlassKind.CHOSEN else GlassKind.CHIP, if (chosen) look.accent else null, touch)
            .clip(RoundedCornerShape(size / 2))
            .clickable(touch, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, says, Modifier.size(size * 0.5f), tint = if (chosen) look.onAccent else LocalContentColor.current)
    }
}

/** A sheet from below, of the same glass as everything else. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = LocalLook.current.cardInk,
        scrimColor = Color.Black.copy(alpha = 0.28f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Floating {
            OnGlass {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp).navigationBarsPadding().padding(bottom = 10.dp).pane(34.dp, GlassKind.SHEET).clip(RoundedCornerShape(34.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Grip()
                    content()
                }
            }
        }
    }
}

/** What a sheet is held by. */
@Composable
private fun Grip() = Box(Modifier.padding(top = 12.dp, bottom = 10.dp).size(36.dp, 4.dp).background(LocalContentColor.current.copy(alpha = 0.3f), RoundedCornerShape(2.dp)))

/** A menu that opens where it is asked for. */
@Composable
fun GlassMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = OnGlass {
    Floating {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier.pane(24.dp, GlassKind.SHEET),
            shape = RoundedCornerShape(24.dp),
            containerColor = Color.Transparent,
            shadowElevation = 0.dp,
            content = content,
        )
    }
}
