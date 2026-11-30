package io.github.vladnacht.ipzappeur.data

import io.github.vladnacht.ipzappeur.data.model.Account
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrefsTest {
    private fun file() = File.createTempFile("prefs", ".preferences_pb").also { it.delete() }

    @Test
    fun storesAndReadsBack() = runTest {
        val f = file()
        val prefs = Prefs(createPrefsStore(f, backgroundScope))
        assertNull(prefs.account.first())
        prefs.setAccount(Account.M3u("http://x/list.m3u"))
        prefs.toggleFavorite("7")
        assertEquals(Account.M3u("http://x/list.m3u"), prefs.account.first())
        assertEquals(setOf("7"), prefs.favorites.first())
        prefs.clearAll()
        assertNull(prefs.account.first())
    }

    @Test
    fun aCorruptFileStartsFreshInsteadOfCrashing() = runTest {
        val f = file()
        f.writeBytes(ByteArray(64) { 0xFF.toByte() })
        val prefs = Prefs(createPrefsStore(f, backgroundScope))
        assertNull(prefs.account.first())
        assertTrue(prefs.favorites.first().isEmpty())
        prefs.toggleFavorite("7")
        assertEquals(setOf("7"), prefs.favorites.first())
    }
}
