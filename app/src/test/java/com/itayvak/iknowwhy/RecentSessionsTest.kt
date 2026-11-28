package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.service.RecentSessions
import com.itayvak.iknowwhy.service.SessionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentSessionsTest {

    private val window = 3 * 60_000L

    @Test
    fun sessionCanBeContinuedWithinTheWindow() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 1_000)
        assertEquals(RecentSessions.Recent("session-1", 60_000L), recent.get("youtube", now = 61_000, window))
        assertEquals("session-1", recent.get("youtube", now = 1_000 + window, window)?.value)
    }

    @Test
    fun sessionExpiresAfterTheWindow() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        assertNull(recent.get("youtube", now = window + 1, window))
        // Expired entries are forgotten, not just hidden.
        assertNull(recent.get("youtube", now = 0, window))
    }

    @Test
    fun onlyTheSameAppCanContinue() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        assertNull(recent.get("instagram", now = 1_000, window))
    }

    @Test
    fun removedSessionCannotBeContinued() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        recent.remove("youtube")
        assertNull(recent.get("youtube", now = 1_000, window))
    }

    @Test
    fun aNewerSessionReplacesTheOlderOne() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        recent.put("youtube", "session-2", endedAt = 5_000)
        assertEquals("session-2", recent.get("youtube", now = 6_000, window)?.value)
    }

    @Test
    fun offTurnsContinuingOff() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        assertNull(recent.get("youtube", now = 0, windowMillis = 0))
    }

    @Test
    fun longerWindowKeepsSessionsAvailableLonger() {
        val recent = RecentSessions<String>()
        recent.put("youtube", "session-1", endedAt = 0)
        assertEquals("session-1", recent.get("youtube", now = 10 * 60_000L, windowMillis = 15 * 60_000L)?.value)
    }

    @Test
    fun continuedSessionKeepsCountingFromWhereItStopped() {
        val tracker = SessionTracker()
        tracker.start("youtube", now = 500_000, alreadyElapsed = 240_000)
        assertEquals(300_000L, tracker.end(now = 560_000))
    }
}
