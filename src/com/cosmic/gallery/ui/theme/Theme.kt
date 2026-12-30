/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.cosmic.glass.Backdrop
import app.cosmic.glass.LocalBackdrop
import app.cosmic.hue.Hues
import app.cosmic.pages.CosmicPages
import app.cosmic.pages.PageLook
import app.cosmic.world.PhoneTheme

/** What the gallery wears: the theme of the phone, and what cards made for it look like. */
class Look(val theme: PhoneTheme, val tint: Color, val cardInk: Color, val sky: Backdrop?) {
    val accent get() = theme.accent
    val onAccent get() = theme.onAccent
}

val LocalLook = staticCompositionLocalOf<Look> { error("There is no GalleryTheme around this") }

private fun Context.activity(): Activity? {
    var context: Context? = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

/** Colours for what stands on [ink]'s ground. Where nothing else is said, a surface is only a breath of that ink. */
private fun scheme(ink: Color, accent: Color, chosen: Color, onChosen: Color): ColorScheme {
    val isDark = ink.luminance() > 0.5f
    val error = if (isDark) Color(0xFFFF9A90) else Color(0xFFB3322A)
    val muted = ink.copy(alpha = 0.72f)
    return (if (isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent,
        onPrimary = if (accent.luminance() > 0.42f) Color(0xFF17120C) else Color.White,
        primaryContainer = chosen,
        onPrimaryContainer = onChosen,
        inversePrimary = accent,
        secondary = accent,
        onSecondary = onChosen,
        secondaryContainer = accent.copy(alpha = 0.24f),
        onSecondaryContainer = ink,
        tertiary = accent,
        onTertiary = onChosen,
        tertiaryContainer = accent.copy(alpha = 0.18f),
        onTertiaryContainer = ink,
        background = Color.Transparent,
        onBackground = ink,
        surface = Color.Transparent,
        onSurface = ink,
        surfaceVariant = ink.copy(alpha = 0.12f),
        onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        error = error,
        errorContainer = error.copy(alpha = 0.18f),
        onErrorContainer = error,
        outline = ink.copy(alpha = 0.36f),
        outlineVariant = ink.copy(alpha = 0.16f),
        surfaceBright = ink.copy(alpha = 0.12f),
        surfaceDim = Color.Transparent,
        surfaceContainerLowest = ink.copy(alpha = 0.04f),
        surfaceContainerLow = ink.copy(alpha = 0.06f),
        surfaceContainer = ink.copy(alpha = 0.08f),
        surfaceContainerHigh = ink.copy(alpha = 0.1f),
        surfaceContainerHighest = ink.copy(alpha = 0.14f),
    )
}

/** The big letters are the theme's own, as on its clock, and the rest are those of the whole phone. */
private fun letters(theme: PhoneTheme, body: FontFamily): Typography {
    val face = theme.face
    fun big(size: Float) = TextStyle(fontFamily = face.family, fontWeight = FontWeight(face.weight), fontSize = PageLook.fit(theme, size).sp, lineHeight = (PageLook.fit(theme, size) * 1.18f).sp)
    val plain = Typography()
    fun TextStyle.ours() = copy(fontFamily = body)
    return Typography(
        displayLarge = big(56f), displayMedium = big(46f), displaySmall = big(38f),
        headlineLarge = big(34f), headlineMedium = big(30f), headlineSmall = big(26f),
        titleLarge = big(23f),
        titleMedium = plain.titleMedium.ours(), titleSmall = plain.titleSmall.ours(),
        bodyLarge = plain.bodyLarge.ours(), bodyMedium = plain.bodyMedium.ours(), bodySmall = plain.bodySmall.ours(),
        labelLarge = plain.labelLarge.ours(), labelMedium = plain.labelMedium.ours(), labelSmall = plain.labelSmall.ours(),
    )
}

/** The look of everything on the sky. It changes at once when the phone goes to another theme. */
@Composable
fun GalleryTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val dresser = remember(context) { context.activity()?.let(CosmicPages::of) }
    var theme by remember(dresser) { mutableStateOf(dresser?.theme ?: PageLook.theme(context)) }
    LaunchedEffect(dresser) { dresser?.wear(view) { theme = dresser.theme } }
    val look = remember(theme) { Look(theme, PageLook.tint(context, theme), Color(PageLook.cardInk(context)), dresser?.sky?.backdrop) }
    val letters = remember(theme) { letters(theme, FontFamily(PageLook.body(context))) }
    CompositionLocalProvider(LocalLook provides look, LocalBackdrop provides look.sky) {
        MaterialTheme(remember(theme) { scheme(theme.ink, theme.accent, theme.accent, theme.onAccent) }, Shapes, letters) {
            CompositionLocalProvider(LocalContentColor provides theme.ink, content = content)
        }
    }
}

/** The colours for what stands on a pane, which is pale by day and dark by night whatever the sky is. */
@Composable
fun OnGlass(content: @Composable () -> Unit) {
    val look = LocalLook.current
    val colours = remember(look) {
        // A pale accent can't be read on a pale card, so there it is mixed with ink.
        val readable = if (look.cardInk.luminance() < 0.5f && look.accent.luminance() > 0.28f) Color(Hues.mix(look.accent.toArgb(), look.cardInk.toArgb(), 0.52f)) else look.accent
        scheme(look.cardInk, readable, look.accent, look.onAccent)
    }
    MaterialTheme(colours, MaterialTheme.shapes, MaterialTheme.typography) { CompositionLocalProvider(LocalContentColor provides look.cardInk, content = content) }
}

/** For what stands on a photo, which is always light on dark. */
@Composable
fun OnPhoto(content: @Composable () -> Unit) {
    val look = LocalLook.current
    val colours = remember(look) { scheme(Color.White, if (look.accent.luminance() < 0.3f) Color(Hues.mix(look.accent.toArgb(), -1, 0.45f)) else look.accent, look.accent, look.onAccent) }
    MaterialTheme(colours, MaterialTheme.shapes, MaterialTheme.typography) { CompositionLocalProvider(LocalContentColor provides Color.White, content = content) }
}
