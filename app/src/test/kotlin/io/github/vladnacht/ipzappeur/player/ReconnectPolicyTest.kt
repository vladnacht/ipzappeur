package io.github.vladnacht.ipzappeur.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconnectPolicyTest {
    @Test
    fun delaysAndExhaustion() {
        val p = ReconnectPolicy()
        assertEquals(5, p.maxAttempts)
        assertEquals(1_000L, p.delayFor(1))
        assertEquals(2_000L, p.delayFor(2))
        assertEquals(16_000L, p.delayFor(5))
        assertNull(p.delayFor(6))
        assertNull(p.delayFor(0))
    }
}
