/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.domain.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Exposure
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Panorama
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.DecimalFormatSymbols
import kotlin.math.roundToInt

/** What a photo or a video says about itself, as it was when it was last [changed]. */
@Entity(tableName = "media_metadata")
data class MediaMetadata(
    @PrimaryKey val mediaId: Long,
    val changed: Long,
    val imageDescription: String? = null,
    val dateTimeOriginal: String? = null,
    val manufacturerName: String? = null,
    val modelName: String? = null,
    val aperture: Double? = null,
    val exposureTime: Double? = null,
    val iso: Int? = null,
    val focalLength: Double? = null,
    val gpsLatitude: Double? = null,
    val gpsLongitude: Double? = null,
    val gpsLocationName: String? = null,
    val gpsLocationNameCountry: String? = null,
    val gpsLocationNameCity: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long? = null,
    val frameRate: Float? = null,
    val bitRate: Int? = null,
    val isNightMode: Boolean = false,
    val isPanorama: Boolean = false,
    val isLongExposure: Boolean = false,
    val isMotionPhoto: Boolean = false,
) {
    val formattedCords: String?
        get() = if (gpsLatitude != null && gpsLongitude != null) "%.3f, %.3f".format(gpsLatitude, gpsLongitude) else null

    val camera: String?
        get() = when {
            modelName.isNullOrBlank() -> manufacturerName?.trim()?.ifEmpty { null }
            manufacturerName.isNullOrBlank() || modelName.startsWith(manufacturerName.trim(), ignoreCase = true) -> modelName.trim()
            else -> "${manufacturerName.trim()} ${modelName.trim()}"
        }

    /** How it was taken: the opening, the time and the sensitivity. */
    val exposure: List<String>
        get() = listOfNotNull(
            aperture?.let { "f/${it.short()}" },
            exposureTime?.let { if (it < 0.5) "1/${(1 / it).roundToInt()} s" else "${it.short()} s" },
            focalLength?.let { "${it.short()} mm" },
            iso?.let { "ISO $it" },
        )

    val icon: ImageVector?
        get() = when {
            isMotionPhoto -> Icons.Outlined.MotionPhotosOn
            isNightMode -> Icons.Outlined.NightsStay
            isPanorama -> Icons.Outlined.Panorama
            isLongExposure -> Icons.Outlined.Exposure
            else -> null
        }

    private fun Double.short() = "%.1f".format(this).removeSuffix("${DecimalFormatSymbols.getInstance().decimalSeparator}0")
}
