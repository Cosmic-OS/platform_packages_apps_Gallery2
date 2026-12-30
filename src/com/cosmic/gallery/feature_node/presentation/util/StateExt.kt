/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import com.cosmic.gallery.feature_node.domain.model.Media
import com.cosmic.gallery.feature_node.domain.model.MediaItem
import com.cosmic.gallery.feature_node.domain.model.MediaState
import com.cosmic.gallery.feature_node.domain.util.groupKey
import com.cosmic.gallery.feature_node.domain.util.selectRepresentative
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Puts [data], in the order it comes, under its days or months, and what belongs together onto one pile. */
suspend fun <T : Media> mapMediaToItem(data: List<T>, groupByMonth: Boolean = false, groupSimilarMedia: Boolean = false): MediaState<T> = withContext(Dispatchers.Default) {
    val names = DayNames()
    val byDay = ArrayList<MediaItem<T>>(data.size + 64)
    val withMonths = ArrayList<MediaItem<T>>(data.size + 80)
    val shown = ArrayList<T>(data.size)
    val piles = HashMap<Long, List<T>>()
    var lastMonth: YearMonth? = null
    data.groupBy { names.day(it.definedTimestamp).let { day -> if (groupByMonth) day.withDayOfMonth(1) else day } }.forEach { (day, ofDay) ->
        val month = YearMonth.from(day)
        val header = MediaItem.Header<T>("header_$day", if (groupByMonth) names.name(month) else names.name(day), ofDay.mapTo(HashSet()) { it.id })
        // The first month is the one at the top of the page, which doesn't have to be told.
        if (!groupByMonth && month != lastMonth && lastMonth != null) withMonths += MediaItem.Header("header_big_$month", names.name(month), emptySet())
        lastMonth = month
        byDay += header
        withMonths += header
        for (pile in if (groupSimilarMedia) ofDay.groupBy { it.groupKey }.values else ofDay.map(::listOf)) {
            val first = pile.selectRepresentative()
            shown += first
            if (pile.size > 1) piles[first.id] = pile
            val item = MediaItem.MediaViewItem("media_${first.id}", first, pile.size)
            byDay += item
            withMonths += item
        }
    }
    MediaState(data, shown, piles, byDay, withMonths, isLoading = false)
}
