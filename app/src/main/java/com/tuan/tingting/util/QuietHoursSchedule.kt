package com.tuan.tingting.util

import java.util.Calendar
import java.util.Locale

object QuietHoursSchedule {
    const val DEFAULT_START_MINUTES = 22 * 60
    const val DEFAULT_END_MINUTES = 7 * 60

    fun isWithinQuietHours(
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        nowMinutes: Int
    ): Boolean {
        if (!enabled) return false
        val start = startMinutes.coerceIn(0, 1439)
        val end = endMinutes.coerceIn(0, 1439)
        val now = nowMinutes.coerceIn(0, 1439)
        if (start == end) return false

        return if (start < end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    fun currentMinuteOfDay(calendar: Calendar = Calendar.getInstance()): Int {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        return (hour * 60) + minute
    }

    fun formatMinutes(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        val hour = clamped / 60
        val minute = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }
}
