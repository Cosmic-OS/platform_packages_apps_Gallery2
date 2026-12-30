/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import android.content.Context
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cosmic.gallery.core.util.rememberPreference
import com.cosmic.gallery.core.util.rememberPreferenceSerializable
import com.cosmic.gallery.feature_node.domain.model.Album
import com.cosmic.gallery.feature_node.domain.util.MediaOrder
import com.cosmic.gallery.feature_node.domain.util.OrderType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** What can be chosen about the gallery. How it looks isn't among it: that is up to the theme of the phone. */
object Settings {

    object Album {

        private val ORDER = stringPreferencesKey("order_of_albums")
        private val PHOTO_ORDER = stringPreferencesKey("order_in_albums")

        @Serializable
        data class LastSort(val orderType: OrderType = OrderType.Descending, val kind: FilterKind = FilterKind.DATE) {
            val order: MediaOrder
                get() = when (kind) {
                    FilterKind.DATE -> MediaOrder.Date(orderType)
                    FilterKind.DATE_MODIFIED -> MediaOrder.DateModified(orderType)
                    FilterKind.NAME -> MediaOrder.Label(orderType)
                }
        }

        private fun Context.sort(key: Preferences.Key<String>) =
            dataStore.data.map { prefs -> prefs[key]?.let { runCatching { Json.decodeFromString<LastSort>(it) }.getOrNull() } ?: LastSort() }.distinctUntilChanged()

        fun getLastSort(context: Context): Flow<LastSort> = context.sort(ORDER)

        fun getAlbumMediaSortFlow(context: Context): Flow<LastSort> = context.sort(PHOTO_ORDER)

        @Composable
        fun rememberLastSort() = rememberPreferenceSerializable(ORDER, LastSort())

        @Composable
        fun rememberAlbumMediaSort() = rememberPreferenceSerializable(PHOTO_ORDER, LastSort())

        @Composable
        fun rememberAlbumGridSize() = rememberCells("album_cells", albumCellsList, 2, 4)
    }

    object Search {

        private val HISTORY = stringPreferencesKey("searches")
        private val BY_MEANING = booleanPreferencesKey("search_by_meaning")

        /** What was searched for last comes first. */
        fun getHistory(context: Context): Flow<List<String>> = context.dataStore.data.map { it[HISTORY].orEmpty().lines().filter(String::isNotBlank) }

        suspend fun addHistory(context: Context, query: String) = change(context) { listOf(query) + (it - query) }

        suspend fun removeHistory(context: Context, query: String) = change(context) { it - query }

        private suspend fun change(context: Context, by: (List<String>) -> List<String>) {
            context.dataStore.edit { it[HISTORY] = by(it[HISTORY].orEmpty().lines().filter(String::isNotBlank)).take(12).joinToString("\n") }
        }

        /** Whether photos are looked at, on the phone itself, so that they can be found by what is in them. */
        fun isByMeaning(context: Context): Flow<Boolean> = context.dataStore.data.map { it[BY_MEANING] ?: true }.distinctUntilChanged()

        @Composable
        fun rememberByMeaning() = rememberPreference(BY_MEANING, true)
    }

    object Misc {

        private val TRASH = booleanPreferencesKey("use_bin")
        private val SECURE = booleanPreferencesKey("no_screenshots")
        private val BY_MONTH = booleanPreferencesKey("group_by_month")
        private val GROUP_SIMILAR = booleanPreferencesKey("group_similar")
        private val AUTOPLAY = booleanPreferencesKey("play_at_once")
        private val AUDIO_FOCUS = booleanPreferencesKey("quiet_others")
        private val FULL_BRIGHTNESS = booleanPreferencesKey("full_brightness")

        @Composable
        fun rememberTrashEnabled() = rememberPreference(TRASH, true)

        fun getTrashEnabled(context: Context) = context.dataStore.data.map { it[TRASH] ?: true }

        @Composable
        fun rememberSecureMode() = rememberPreference(SECURE, false)

        fun getSecureMode(context: Context) = context.dataStore.data.map { it[SECURE] ?: false }

        @Composable
        fun rememberTimelineGroupByMonth() = rememberPreference(BY_MONTH, false)

        fun getGroupByMonth(context: Context) = context.dataStore.data.map { it[BY_MONTH] ?: false }.distinctUntilChanged()

        @Composable
        fun rememberGroupSimilarMedia() = rememberPreference(GROUP_SIMILAR, true)

        fun getGroupSimilar(context: Context) = context.dataStore.data.map { it[GROUP_SIMILAR] ?: true }.distinctUntilChanged()

        @Composable
        fun rememberVideoAutoplay() = rememberPreference(AUTOPLAY, true)

        @Composable
        fun rememberAudioFocus() = rememberPreference(AUDIO_FOCUS, true)

        @Composable
        fun rememberFullBrightnessView() = rememberPreference(FULL_BRIGHTNESS, false)

        @Composable
        fun rememberGridSize() = rememberCells("photo_cells", cellsList, 4, 7)
    }

    /** How many stand beside each other, for a narrow and for a wide window. It is read at once, so that a page never jumps. */
    @Composable
    private fun rememberCells(key: String, cells: List<GridCells>, narrow: Int, wide: Int): MutableState<Int> {
        val prefs = LocalContext.current.getSharedPreferences("cells", Context.MODE_PRIVATE)
        val isWide = LocalConfiguration.current.screenWidthDp >= 600
        val name = if (isWide) key + "_wide" else key
        return remember(name) {
            val state = mutableIntStateOf(prefs.getInt(name, cells.indexOf(GridCells.Fixed(if (isWide) wide else narrow))).coerceIn(cells.indices))
            object : MutableState<Int> by state {
                override var value: Int
                    get() = state.intValue
                    set(value) {
                        if (value !in cells.indices || value == state.intValue) return
                        state.intValue = value
                        prefs.edit().putInt(name, value).apply()
                    }
            }
        }
    }
}

enum class FilterKind { DATE, DATE_MODIFIED, NAME }
