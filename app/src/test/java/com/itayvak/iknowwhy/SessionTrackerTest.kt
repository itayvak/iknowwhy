package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.service.SessionNotifier
import com.itayvak.iknowwhy.service.SessionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrackerTest {

    @Test
    fun measuresTimeFromStartToEnd() {
        val tracker = SessionTracker()
        tracker.start("insta", now = 1_000)
        assertEquals(60_000L, tracker.end(now = 61_000))
        assertFalse(tracker.isActive)
    }

    @Test
    fun screenOffTimeIsNotCounted() {
        val tracker = SessionTracker()
        tracker.start("insta", now = 0)
        tracker.pause(now = 10_000)
        tracker.resume(now = 500_000)
        assertEquals(15_000L, tracker.end(now = 505_000))
    }

    @Test
    fun endingWhilePausedUsesTimeUpToThePause() {
        val tracker = SessionTracker()
        tracker.start("insta", now = 0)
        tracker.pause(now = 20_000)
        assertEquals(20_000L, tracker.end(now = 900_000))
    }

    @Test
    fun repeatedPauseAndResumeAreHarmless() {
        val tracker = SessionTracker()
        tracker.start("insta", now = 0)
        tracker.resume(now = 5_000)
        tracker.pause(now = 10_000)
        tracker.pause(now = 20_000)
        assertEquals(10_000L, tracker.elapsed(now = 30_000))
    }

    @Test
    fun resumeWithoutSessionDoesNothing() {
        val tracker = SessionTracker()
        tracker.resume(now = 5_000)
        assertFalse(tracker.isActive)
        assertNull(tracker.end(now = 10_000))
    }

    @Test
    fun startingAgainResetsTheClock() {
        val tracker = SessionTracker()
        tracker.start("insta", now = 0)
        tracker.start("tiktok", now = 100_000)
        assertEquals("tiktok", tracker.packageName)
        assertEquals(5_000L, tracker.end(now = 105_000))
    }

    @Test
    fun runningReflectsPauseAndResume() {
        val tracker = SessionTracker()
        assertFalse(tracker.isRunning)
        tracker.start("insta", now = 0)
        assertTrue(tracker.isRunning)
        tracker.pause(now = 1_000)
        assertFalse(tracker.isRunning)
        tracker.resume(now = 2_000)
        assertTrue(tracker.isRunning)
    }

    @Test
    fun overPlanOnlyAfterPassingThePlannedTime() {
        assertFalse(SessionNotifier.isOverPlan(elapsedMillis = 600_000, plannedMillis = 600_000))
        assertTrue(SessionNotifier.isOverPlan(elapsedMillis = 600_001, plannedMillis = 600_000))
        assertFalse(SessionNotifier.isOverPlan(elapsedMillis = 9_999_999, plannedMillis = null))
    }

    @Test
    fun overtimeLabelFitsTheChip() {
        assertEquals("+1m", SessionNotifier.overtimeLabel(1))
        assertEquals("+1m", SessionNotifier.overtimeLabel(60_000))
        assertEquals("+3m", SessionNotifier.overtimeLabel(150_000))
        assertEquals("+59m", SessionNotifier.overtimeLabel(59 * 60_000L))
        assertEquals("+1h05m", SessionNotifier.overtimeLabel(65 * 60_000L))
        assertTrue(SessionNotifier.overtimeLabel(23 * 3_600_000L + 59 * 60_000L).length < 7)
        assertEquals("+23h", SessionNotifier.overtimeLabel(23 * 3_600_000L + 59 * 60_000L))
    }
}
