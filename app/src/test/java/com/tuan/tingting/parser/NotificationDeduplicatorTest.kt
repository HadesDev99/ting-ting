package com.tuan.tingting.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeduplicatorTest {

    @Test
    fun `detects duplicates within time window and allows after expiry`() {
        var now = 1_000_000L
        val deduplicator = NotificationDeduplicator(
            windowMs = 10_000L,
            nowProvider = { now }
        )

        assertFalse(deduplicator.isDuplicate("com.VCB", 150_000L, "TK +150,000 VND"))
        // Same notification 2 seconds later -> duplicate
        now += 2_000L
        assertTrue(deduplicator.isDuplicate("com.VCB", 150_000L, "TK  +150,000  VND"))

        // Different amount in same window -> allowed
        assertFalse(deduplicator.isDuplicate("com.VCB", 200_000L, "TK +200,000 VND"))

        // After 10s window expires -> allowed again
        now += 10_001L
        assertFalse(deduplicator.isDuplicate("com.VCB", 150_000L, "TK +150,000 VND"))
    }

    @Test
    fun `supports clockMs parameter and default monotonic clock`() {
        var monotonicMs = 5_000L
        val deduplicator = NotificationDeduplicator(
            windowMs = 10_000L,
            clockMs = { monotonicMs }
        )

        assertFalse(deduplicator.isDuplicate("com.MB", 50_000L, "GD +50,000 VND"))
        monotonicMs += 1_500L
        assertTrue(deduplicator.isDuplicate("com.MB", 50_000L, "GD +50,000 VND"))
        monotonicMs += 10_000L
        assertFalse(deduplicator.isDuplicate("com.MB", 50_000L, "GD +50,000 VND"))

        val defaultDeduplicator = NotificationDeduplicator(windowMs = 10_000L)
        assertFalse(defaultDeduplicator.isDuplicate("com.VCB", 10_000L, "TK +10,000 VND"))
        assertTrue(defaultDeduplicator.isDuplicate("com.VCB", 10_000L, "TK +10,000 VND"))
    }
}
