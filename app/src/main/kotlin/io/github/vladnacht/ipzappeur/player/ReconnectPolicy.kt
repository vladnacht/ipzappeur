package io.github.vladnacht.ipzappeur.player

/** Five automatic attempts, waiting 1, 2, 4, 8 then 16 seconds. */
class ReconnectPolicy(val delaysMs: List<Long> = listOf(1_000, 2_000, 4_000, 8_000, 16_000)) {
    val maxAttempts: Int get() = delaysMs.size

    /** Delay before attempt 1..[maxAttempts]; null once the attempts are used up. */
    fun delayFor(attempt: Int): Long? = delaysMs.getOrNull(attempt - 1)
}
