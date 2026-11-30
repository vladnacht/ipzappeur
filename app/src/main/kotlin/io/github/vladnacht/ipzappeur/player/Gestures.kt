package io.github.vladnacht.ipzappeur.player

import kotlin.math.abs

/**
 * Turns a finished vertical drag on the video into a channel change: +1 (next) for a drag up,
 * -1 (previous) for a drag down, 0 when the finger travelled less than a quarter of the screen
 * height, so brushing the screen never zaps.
 */
fun swipeToZap(dragPx: Float, heightPx: Int): Int {
    if (heightPx <= 0 || abs(dragPx) < heightPx / 4f) return 0
    return if (dragPx < 0) 1 else -1
}
