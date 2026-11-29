package io.github.vladnacht.ipzappeur

import io.github.vladnacht.ipzappeur.ui.common.initialsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test
    fun initials() {
        assertEquals("CS1", initialsOf("Canal Sport 1"))
        assertEquals("AR", initialsOf("Arte"))
        assertEquals("CT", initialsOf("  café   tv "))
        assertEquals("?", initialsOf("   "))
    }
}
