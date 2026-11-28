package com.itayvak.iknowwhy.service

/**
 * Measures how long a confirmed app stays in use. Time only accumulates while the session is
 * running; it pauses while the screen is off. Pure logic with an injected clock, for unit tests.
 */
class SessionTracker {

    /** Package of the running session, or null when there is none. */
    var packageName: String? = null
        private set

    val isActive: Boolean get() = packageName != null

    /** Active and not paused (i.e. the clock is ticking). */
    val isRunning: Boolean get() = segmentStart != null

    private var accumulatedMillis = 0L
    private var segmentStart: Long? = null

    /** Starts timing [packageName]; [alreadyElapsed] continues a session that was used before. */
    fun start(packageName: String, now: Long, alreadyElapsed: Long = 0L) {
        this.packageName = packageName
        accumulatedMillis = alreadyElapsed
        segmentStart = now
    }

    fun pause(now: Long) {
        segmentStart?.let { accumulatedMillis += now - it }
        segmentStart = null
    }

    fun resume(now: Long) {
        if (isActive && segmentStart == null) segmentStart = now
    }

    fun elapsed(now: Long): Long = accumulatedMillis + (segmentStart?.let { now - it } ?: 0L)

    /** Ends the session and returns its total duration, or null if none was running. */
    fun end(now: Long): Long? {
        if (!isActive) return null
        val total = elapsed(now)
        packageName = null
        accumulatedMillis = 0L
        segmentStart = null
        return total
    }
}
