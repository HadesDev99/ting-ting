package com.tuan.tingting.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursScheduleTest {

    @Test
    fun `overnight schedule matches evening and early morning hours`() {
        val start = 22 * 60 // 22:00
        val end = 7 * 60 // 07:00

        assertFalse(QuietHoursSchedule.isWithinQuietHours(false, start, end, 23 * 60))
        assertTrue(QuietHoursSchedule.isWithinQuietHours(true, start, end, 22 * 60))
        assertTrue(QuietHoursSchedule.isWithinQuietHours(true, start, end, 2 * 60 + 5))
        assertTrue(QuietHoursSchedule.isWithinQuietHours(true, start, end, 6 * 60 + 59))
        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, start, end, 7 * 60))
        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, start, end, 14 * 60))
        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, start, end, 21 * 60 + 59))
    }

    @Test
    fun `same-day schedule and equal endpoints behave accurately`() {
        val start = 12 * 60 // 12:00
        val end = 14 * 60 // 14:00

        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, start, end, 11 * 60 + 59))
        assertTrue(QuietHoursSchedule.isWithinQuietHours(true, start, end, 12 * 60))
        assertTrue(QuietHoursSchedule.isWithinQuietHours(true, start, end, 13 * 60 + 30))
        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, start, end, 14 * 60))

        // Equal start and end disables quiet hours
        assertFalse(QuietHoursSchedule.isWithinQuietHours(true, 10 * 60, 10 * 60, 10 * 60))
    }

    @Test
    fun `formats minutes cleanly as HH colon mm`() {
        assertEquals("00:00", QuietHoursSchedule.formatMinutes(0))
        assertEquals("07:05", QuietHoursSchedule.formatMinutes(7 * 60 + 5))
        assertEquals("22:00", QuietHoursSchedule.formatMinutes(22 * 60))
        assertEquals("23:59", QuietHoursSchedule.formatMinutes(23 * 60 + 59))
    }
}
