/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import androidx.core.net.toFile
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cosmic.gallery.R
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.util.getUri
import com.cosmic.gallery.feature_node.domain.util.isImage
import com.cosmic.gallery.feature_node.domain.util.isVideo
import com.cosmic.gallery.feature_node.presentation.edit.EditActivity

const val FILES = "com.cosmic.gallery.files"

@Composable
fun rememberWindow(): Window? = LocalActivity.current?.window

/** Makes the screen as bright as it gets while photos are looked at, if that is wanted. */
@Composable
fun FullBrightness() {
    val window = rememberWindow() ?: return
    val isWanted by Settings.Misc.rememberFullBrightnessView()
    DisposableEffect(isWanted) {
        fun set(brightness: Float) {
            window.attributes = window.attributes.apply { screenBrightness = brightness }
        }
        if (isWanted) set(BRIGHTNESS_OVERRIDE_FULL)
        onDispose { set(BRIGHTNESS_OVERRIDE_NONE) }
    }
}

/** Keeps what is on the screen out of screenshots and out of the recent apps. */
@Composable
fun Secret() {
    val window = rememberWindow() ?: return
    val isAlways by Settings.Misc.rememberSecureMode()
    DisposableEffect(isAlways) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (!isAlways) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/** Light signs in the bars of the system, for as long as something dark is behind them. */
@Composable
fun BarsOnPhoto(areShown: Boolean = true) {
    val window = rememberWindow() ?: return
    val bars = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }
    DisposableEffect(bars) {
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(bars, areShown) {
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (areShown) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
    }
}

fun Window.setHdr(isOn: Boolean) {
    val mode = if (isOn) ActivityInfo.COLOR_MODE_HDR else ActivityInfo.COLOR_MODE_DEFAULT
    if (colorMode != mode) colorMode = mode
}

fun Activity.toggleOrientation() {
    requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}

fun Context.tell(text: Int) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

class FeedbackManager(private val view: View) {
    fun vibrate() {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

@Composable
fun rememberFeedbackManager(): FeedbackManager {
    val view = LocalView.current
    return remember(view) { FeedbackManager(view) }
}

/** Old apps still name files by their path. The gallery's own files are nobody's business. */
fun Uri.isForAll() = scheme == ContentResolver.SCHEME_CONTENT || scheme == ContentResolver.SCHEME_FILE && toFile().canonicalPath.startsWith("/storage/")

/** An address that other apps can open too. */
fun Uri.authorizedUri(context: Context): Uri = if (scheme == ContentResolver.SCHEME_CONTENT) this else FileProvider.getUriForFile(context, FILES, toFile())

private fun Context.hand(action: String, uri: Uri, type: String) = Intent(action)
    .addCategory(Intent.CATEGORY_DEFAULT)
    .setDataAndType(uri.authorizedUri(this), type)
    .putExtra("mimeType", type)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

/** Photos are edited here; for videos another app is needed. */
fun Context.edit(media: Media) {
    if (media.isImage) EditActivity.launchEditor(this, media.getUri().authorizedUri(this))
    else startActivity(Intent.createChooser(hand(Intent.ACTION_EDIT, media.getUri(), media.mimeType), getString(R.string.edit)))
}

fun Context.useAs(media: Media) = startActivity(Intent.createChooser(hand(Intent.ACTION_ATTACH_DATA, media.getUri(), media.mimeType), getString(R.string.set_as)))

fun Context.openWith(media: Media) = startActivity(Intent.createChooser(hand(Intent.ACTION_VIEW, media.getUri(), media.mimeType), getString(R.string.open_with)))

fun Context.showOnMap(latitude: Double, longitude: Double) = try {
    startActivity(Intent(Intent.ACTION_VIEW, "geo:$latitude,$longitude?q=$latitude,$longitude".toUri()))
} catch (e: ActivityNotFoundException) {
    tell(R.string.no_map_app)
}

fun Context.shareMedia(media: List<Media>) {
    if (media.isEmpty()) return
    val type = if (media.all { it.isImage }) "image/*" else if (media.all { it.isVideo }) "video/*" else "*/*"
    ShareCompat.IntentBuilder(this).setType(media.singleOrNull()?.mimeType ?: type).apply { media.forEach { addStream(it.getUri().authorizedUri(this@shareMedia)) } }.startChooser()
}

/** The system shows by itself that something was copied. */
fun Context.copyToClipboard(media: Media) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(contentResolver, media.label, media.getUri().authorizedUri(this)))
