/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import android.net.Uri

/** The pages of the gallery. */
object Screen {
    const val TIMELINE = "timeline"
    const val ALBUMS = "albums"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val HIDDEN = "hidden"
    const val VAULT = "vault"
    const val PLACES = "places"
    const val FAVORITES = "favorites"
    const val TRASH = "trash"
    const val ALBUM = "album/{id}?name={name}"
    const val PLACE = "place?city={city}&country={country}"
    const val VIEW = "view/{id}?from={from}"

    fun album(id: Long, name: String) = "album/$id?name=${Uri.encode(name)}"

    fun place(city: String, country: String) = "place?city=${Uri.encode(city)}&country=${Uri.encode(country)}"

    /** A photo among those of the page [from] which it was opened. */
    fun view(id: Long, from: String) = "view/$id?from=${Uri.encode(from)}"
}
