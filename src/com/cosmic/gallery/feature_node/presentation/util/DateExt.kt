/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.util

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

/** The names of days and months in the language of the phone, as they are today. */
class DayNames(private val zone: ZoneId = ZoneId.systemDefault(), private val locale: Locale = Locale.getDefault()) {

    private val today = LocalDate.now(zone)

    private fun pattern(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    private val weekday = pattern("EEEE")
    private val thisYear = pattern("EEEMMMMd")
    private val otherYear = pattern("EEEMMMdyyyy")
    private val month = DateTimeFormatter.ofPattern("LLLL", locale)
    private val monthOfYear = pattern("LLLLyyyy")

    fun day(seconds: Long): LocalDate = Instant.ofEpochSecond(seconds).atZone(zone).toLocalDate()

    fun name(day: LocalDate): String = when (ChronoUnit.DAYS.between(day, today)) {
        0L -> TODAY
        1L -> YESTERDAY
        in 2..6 -> weekday.format(day)
        else -> if (day.year == today.year) thisYear.format(day) else otherYear.format(day)
    }

    fun name(of: YearMonth): String = (if (of.year == today.year) month else monthOfYear).format(of)

    companion object {
        /** These two stand for words that only a page can translate. */
        const val TODAY = "Today"
        const val YESTERDAY = "Yesterday"
    }
}

/** The day of a moment, given in seconds, and the time of it, each in the way the phone writes them. */
fun Long.dayAndTime(context: Context): Pair<String, String> {
    val date = Date(this * 1000)
    val isThisYear = Instant.ofEpochSecond(this).atZone(ZoneId.systemDefault()).year == LocalDate.now().year
    val day = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), if (isThisYear) "MMMMd" else "MMMMdyyyy"), date).toString()
    return day to DateFormat.getTimeFormat(context).format(date)
}

/** A length in milliseconds as minutes and seconds, with hours only if there are any. */
fun Long.formatMinSec(): String = DateUtils.formatElapsedTime(this / 1000)

fun String?.formatMinSec(): String = this?.toLongOrNull()?.formatMinSec().orEmpty()
