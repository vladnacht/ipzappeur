package io.github.vladnacht.ipzappeur.data.epg

import io.github.vladnacht.ipzappeur.data.model.NowNext
import io.github.vladnacht.ipzappeur.data.model.Program
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class EpgTest {
    private val body = """{"epg_listings":[
        {"title":"TGlndWUgZGVzIGNoYW1waW9ucw==","start_timestamp":"1000","stop_timestamp":"2000"},
        {"title":"!!!pas-du-base64","start_timestamp":2000,"stop_timestamp":3000}]}"""

    @Test
    fun decodesTitlesAndPicksNowNext() {
        val nn = parseShortEpg(body, nowSec = 1500)
        assertEquals(Program("Ligue des champions", 1000, 2000), nn.now)
        assertEquals(Program("!!!pas-du-base64", 2000, 3000), nn.next)
    }

    @Test
    fun picksTheListingCoveringNow() {
        val nn = parseShortEpg(body, nowSec = 2500)
        assertEquals("!!!pas-du-base64", nn.now?.title)
        assertEquals(null, nn.next)
    }

    @Test
    fun emptyOrUnreadableListingsGiveNothing() {
        assertEquals(NowNext(null, null), parseShortEpg("""{"epg_listings":[]}""", 0))
        assertEquals(NowNext(null, null), parseShortEpg("""[]""", 0))
        assertEquals(NowNext(null, null), parseShortEpg("<html>", 0))
    }

    @Test
    fun cacheHonoursTtl() = runTest {
        var calls = 0
        var now = 0L
        val c = EpgCache({ calls++; NowNext(null, null) }) { now }
        c.get("1")
        c.get("1")
        assertEquals(1, calls)
        now += 10 * 60_000L + 1
        c.get("1")
        assertEquals(2, calls)
    }

    @Test
    fun failuresAreNotCached() = runTest {
        var calls = 0
        val c = EpgCache({ calls++; throw IOException("down") }) { 0L }
        assertEquals(NowNext(null, null), c.get("1"))
        c.get("1")
        assertEquals(2, calls)
    }
}
