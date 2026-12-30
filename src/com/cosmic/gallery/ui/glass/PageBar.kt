/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.glass

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cosmic.glass.glass
import com.cosmic.gallery.R
import com.cosmic.gallery.ui.theme.LocalLook

/** The button that leaves a page. */
@Composable
fun BackButton(modifier: Modifier = Modifier, size: Dp = 44.dp, onClick: (() -> Unit)? = null) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    GlassButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back_cd), modifier, size) { onClick?.invoke() ?: back?.onBackPressed() }
}

/** The title of a page in the letters of the theme, beside its planet. Scrolled away it is small, and the page fades out below it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior?,
    modifier: Modifier = Modifier,
    line: String? = null,
    leaving: (@Composable () -> Unit)? = { BackButton() },
    actions: @Composable RowScope.() -> Unit = {},
) {
    val top = LocalLook.current.theme.world.top
    LargeTopAppBar(
        modifier = modifier.drawBehind {
            val gone = scrollBehavior?.state?.collapsedFraction ?: 0f
            if (gone > 0) drawRect(Brush.verticalGradient(0f to top.copy(alpha = 0.86f * gone), 0.6f to top.copy(alpha = 0.6f * gone), 1f to Color.Transparent))
        },
        title = {
            // The bar sets the size of what is in it, so both titles fit where they are.
            val isSmall = LocalTextStyle.current.fontSize < 26.sp
            Column {
                Text(title, style = if (isSmall) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displaySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line != null) Text(line, style = MaterialTheme.typography.bodyMedium, color = LocalLook.current.theme.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = { if (leaving != null) Row(Modifier.padding(start = 12.dp, end = 6.dp)) { leaving() } },
        actions = { Floating { Row(Modifier.padding(end = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, actions) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
        scrollBehavior = scrollBehavior,
    )
}
