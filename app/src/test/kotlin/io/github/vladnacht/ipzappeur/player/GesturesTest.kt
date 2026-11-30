package io.github.vladnacht.ipzappeur.player

import org.junit.Assert.assertEquals
import org.junit.Test

class GesturesTest {
    @Test
    fun aQuarterOfTheScreenUpwardsIsNext() = assertEquals(1, swipeToZap(-270f, 1080))

    @Test
    fun aQuarterOfTheScreenDownwardsIsPrevious() = assertEquals(-1, swipeToZap(270f, 1080))

    @Test
    fun aShortDragDoesNothing() {
        assertEquals(0, swipeToZap(-269f, 1080))
        assertEquals(0, swipeToZap(40f, 1080))
    }

    @Test
    fun unknownHeightDoesNothing() = assertEquals(0, swipeToZap(-900f, 0))

    @Test
    fun aSwipeStartingAtAScreenEdgeBelongsToTheSystem() {
        // 1080 px high, 126 px edge band: these bring the status or navigation bar back.
        assertEquals(0, swipeToZap(400f, 1080, startY = 20f, edgePx = 126f))
        assertEquals(0, swipeToZap(-400f, 1080, startY = 1070f, edgePx = 126f))
    }

    @Test
    fun aSwipeStartingInsideTheScreenStillZaps() {
        assertEquals(-1, swipeToZap(400f, 1080, startY = 300f, edgePx = 126f))
        assertEquals(1, swipeToZap(-400f, 1080, startY = 800f, edgePx = 126f))
    }
}
