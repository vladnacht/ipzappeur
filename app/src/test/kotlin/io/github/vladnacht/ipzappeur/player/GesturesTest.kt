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
}
