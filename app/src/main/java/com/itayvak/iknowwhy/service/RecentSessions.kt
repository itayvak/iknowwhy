package com.itayvak.iknowwhy.service

/**
 * Sessions that ended recently, one per app, so returning to an app shortly after leaving it
 * (e.g. to answer a text) can continue the same session instead of starting a new one.
 * Pure logic with an injected clock, for unit tests.
 */
class RecentSessions<T> {

    data class Recent<T>(val value: T, val endedAgoMillis: Long)

    private class Entry<T>(val value: T, val endedAt: Long)

    private val entries = HashMap<String, Entry<T>>()

    fun put(packageName: String, value: T, endedAt: Long) {
        entries[packageName] = Entry(value, endedAt)
    }

    /** The app's last session if it ended no more than [windowMillis] ago (0 = never). */
    fun get(packageName: String, now: Long, windowMillis: Long): Recent<T>? {
        val entry = entries[packageName] ?: return null
        val ago = now - entry.endedAt
        if (windowMillis <= 0) return null
        if (ago > windowMillis) {
            entries.remove(packageName)
            return null
        }
        return Recent(entry.value, ago)
    }

    fun remove(packageName: String) {
        entries.remove(packageName)
    }

}
