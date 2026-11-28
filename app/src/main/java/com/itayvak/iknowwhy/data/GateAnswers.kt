package com.itayvak.iknowwhy.data

/** What the user wrote in the gate form before opening a tracked app. */
data class GateAnswers(
    val reason: String,
    val alternative: String,
    val intendedMinutes: Int
) {
    companion object {
        const val MAX_MINUTES = 24 * 60

        /** Returns answers only when every field is filled in and valid; null otherwise. */
        fun fromInput(reason: String, alternative: String, minutes: String): GateAnswers? {
            val trimmedReason = reason.trim()
            val trimmedAlternative = alternative.trim()
            val parsedMinutes = minutes.trim().toIntOrNull()
            if (trimmedReason.isEmpty() || trimmedAlternative.isEmpty()) return null
            if (parsedMinutes == null || parsedMinutes !in 1..MAX_MINUTES) return null
            return GateAnswers(trimmedReason, trimmedAlternative, parsedMinutes)
        }
    }
}
