package com.benchmon.productivity.gate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BypassTapTrackerTest {
    @Test
    fun fourTaps_areNotEnough() {
        val tracker = BypassTapTracker()
        assertFalse(tracker.tap(0))
        assertFalse(tracker.tap(200))
        assertFalse(tracker.tap(400))
        assertFalse(tracker.tap(600))
    }

    @Test
    fun fifthTapWithinTwoSeconds_triggers() {
        val tracker = BypassTapTracker()
        tracker.tap(0)
        tracker.tap(300)
        tracker.tap(600)
        tracker.tap(900)
        assertTrue(tracker.tap(1200))
    }

    @Test
    fun slowTaps_doNotCountTogether() {
        val tracker = BypassTapTracker()
        tracker.tap(0)
        tracker.tap(600)
        tracker.tap(1200)
        tracker.tap(1800)
        assertFalse(tracker.tap(2100))
        assertTrue(tracker.tap(2200))
    }

    @Test
    fun reset_startsAFreshWindow() {
        val tracker = BypassTapTracker()
        tracker.tap(0)
        tracker.tap(100)
        tracker.tap(200)
        tracker.tap(300)
        tracker.reset()
        assertFalse(tracker.tap(400))
        assertFalse(tracker.tap(500))
        assertFalse(tracker.tap(600))
        assertFalse(tracker.tap(700))
        assertTrue(tracker.tap(800))
    }
}
