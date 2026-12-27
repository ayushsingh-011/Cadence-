package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateKeys {
    private val dateFmt: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val monthFmt: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM", Locale.US)

    private val monthLabelFmt: SimpleDateFormat
        get() = SimpleDateFormat("MMMM yyyy", Locale.US)

    private val displayDateFmt: SimpleDateFormat
        get() = SimpleDateFormat("EEE, MMM d", Locale.US)

    fun todayKey(): String = dateFmt.format(Date())

    fun tomorrowKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return dateFmt.format(cal.time)
    }

    fun yesterdayKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return dateFmt.format(cal.time)
    }

    fun currentMonthKey(): String = monthFmt.format(Date())

    fun previousMonthKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        return monthFmt.format(cal.time)
    }

    fun monthDisplayName(monthKey: String): String {
        return try {
            val parsed = monthFmt.parse(monthKey) ?: return monthKey
            monthLabelFmt.format(parsed)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun displayDate(dateKey: String): String {
        return try {
            val parsed = dateFmt.parse(dateKey) ?: return dateKey
            displayDateFmt.format(parsed)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun currentWeekKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun lastNDaysKeys(days: Int): List<String> {
        val cal = Calendar.getInstance()
        val result = ArrayList<String>(days)
        for (i in (days - 1) downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -i)
            result.add(dateFmt.format(c.time))
        }
        return result
    }

    fun daysAndHoursUntilMonthReset(): Pair<Int, Int> {
        val now = Calendar.getInstance()
        val nextMonth = Calendar.getInstance().apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = (nextMonth.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
        val totalHours = diffMillis / (1000L * 60L * 60L)
        val days = (totalHours / 24L).toInt()
        val hours = (totalHours % 24L).toInt()
        return days to hours
    }

    fun parseScheduledStartMillis(dateKey: String, startTime: String): Long {
        val cal = Calendar.getInstance()
        try {
            val parsedDate = dateFmt.parse(dateKey)
            if (parsedDate != null) {
                cal.time = parsedDate
            }
            val parts = startTime.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        } catch (_: Exception) {
            cal.set(Calendar.HOUR_OF_DAY, 9)
            cal.set(Calendar.MINUTE, 0)
        }
        return cal.timeInMillis
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatCountdown(secondsRemaining: Int): String {
        val safe = secondsRemaining.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
