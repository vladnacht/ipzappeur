package io.github.vladnacht.ipzappeur.player

/**
 * Decides what to do each time the stream of one channel breaks. Pure logic, no player:
 * a format that never played falls back to the next one for free, then retries follow
 * [policy]; a format that has played is kept.
 */
class PlaybackSession(
    private val exts: List<String>,
    private val policy: ReconnectPolicy,
    private val autoReconnect: () -> Boolean,
) {
    sealed interface Step {
        /** Try [ext] right away; this does not count as an attempt. */
        data object SwitchFormat : Step
        data class RetryAfter(val attempt: Int, val delayMs: Long) : Step
        data object GiveUp : Step
    }

    private var index = 0
    private var working: String? = null
    private var triedAll = exts.size <= 1

    val ext: String get() = working ?: exts[index]

    var attempt = 0
        private set

    val maxAttempts: Int get() = policy.maxAttempts

    fun onPlaying() {
        working = exts[index]
        attempt = 0
    }

    fun onInterrupted(): Step {
        if (working == null && !triedAll) {
            index++
            triedAll = index == exts.lastIndex
            return Step.SwitchFormat
        }
        if (!autoReconnect()) return Step.GiveUp
        val delayMs = policy.delayFor(attempt + 1) ?: return Step.GiveUp
        attempt++
        // Nothing has ever played: alternate formats from one attempt to the next.
        if (working == null) index = (attempt - 1) % exts.size
        return Step.RetryAfter(attempt, delayMs)
    }

    fun retryNow() {
        attempt = 0
    }
}
