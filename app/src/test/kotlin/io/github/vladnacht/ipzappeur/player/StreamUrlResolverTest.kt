package io.github.vladnacht.ipzappeur.player

import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamUrlResolverTest {
    private val acc = Account.Xtream(
        "http://s", "u", "p", allowedFormats = listOf("m3u8", "ts"), expiresAt = null, status = "Active", maxConnections = 1,
    )
    private val ch = Channel("12", 1, "C", categoryId = "1")

    @Test
    fun autoPrefersTsWhenAllowed() =
        assertEquals(listOf("ts", "m3u8"), StreamUrlResolver.extsToTry(acc, StreamFormat.AUTO))

    @Test
    fun autoStartsWithHlsWhenTsNotAllowed() =
        assertEquals(
            listOf("m3u8", "ts"),
            StreamUrlResolver.extsToTry(acc.copy(allowedFormats = listOf("m3u8")), StreamFormat.AUTO),
        )

    @Test
    fun autoWithNoDeclaredFormatsTriesTsFirst() =
        assertEquals(listOf("ts", "m3u8"), StreamUrlResolver.extsToTry(acc.copy(allowedFormats = emptyList()), StreamFormat.AUTO))

    @Test
    fun forcedFormats() {
        assertEquals(listOf("m3u8"), StreamUrlResolver.extsToTry(acc, StreamFormat.HLS))
        assertEquals(listOf("ts"), StreamUrlResolver.extsToTry(acc, StreamFormat.TS))
    }

    @Test
    fun m3uAccountsPlayTheirOwnUrl() {
        val m3u = Account.M3u("http://x/list.m3u")
        assertEquals(listOf(""), StreamUrlResolver.extsToTry(m3u, StreamFormat.HLS))
        assertEquals("http://x/y.ts", StreamUrlResolver.url(m3u, ch.copy(url = "http://x/y.ts"), ""))
    }

    @Test
    fun xtreamUrl() = assertEquals("http://s/live/u/p/12.ts", StreamUrlResolver.url(acc, ch, "ts"))
}
