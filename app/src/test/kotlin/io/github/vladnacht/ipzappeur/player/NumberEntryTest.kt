package io.github.vladnacht.ipzappeur.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberEntryTest {
    @Test
    fun buildsNumberAndCaps() {
        val n = NumberEntry()
        assertNull(n.value())
        n.press(1)
        n.press(2)
        assertEquals("124", n.press(4))
        assertEquals(124, n.value())
        n.press(5)
        n.press(6)
        assertEquals("12456", n.press(7))
        n.clear()
        assertNull(n.value())
        assertEquals("", n.digits)
    }

    @Test
    fun leadingZerosAreKeptOnScreenButNotInValue() {
        val n = NumberEntry()
        n.press(0)
        assertEquals("07", n.press(7))
        assertEquals(7, n.value())
    }
}
