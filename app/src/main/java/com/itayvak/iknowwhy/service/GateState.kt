package com.itayvak.iknowwhy.service

/**
 * Pure decision logic for the "Are you sure?" gate, kept free of Android types
 * so it can be unit tested.
 */
class GateState(private val isIgnored: (String) -> Boolean) {

    sealed interface Decision {
        data object Keep : Decision
        data object Hide : Decision
        data class Show(val packageName: String) : Decision
    }

    /** Package the user already confirmed; stays allowed until they leave it. */
    private var allowed: String? = null

    val allowedPackage: String? get() = allowed

    /** Package the overlay is currently shown for. */
    private var pending: String? = null

    fun onForeground(packageName: String, tracked: Set<String>): Decision {
        if (isIgnored(packageName)) return Decision.Keep
        if (packageName == allowed || packageName == pending) return Decision.Keep

        allowed = null
        pending = null
        return if (packageName in tracked) {
            pending = packageName
            Decision.Show(packageName)
        } else {
            Decision.Hide
        }
    }

    /** The user pressed confirm; returns the package that was confirmed, if any. */
    fun confirm(): String? {
        val confirmed = pending ?: return null
        allowed = confirmed
        pending = null
        return confirmed
    }

    /** The user declined (Go back / Back key). */
    fun dismiss() {
        pending = null
    }
}
