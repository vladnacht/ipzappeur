package io.github.vladnacht.ipzappeur.data.xtream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class XtreamUrlsTest {
    @Test
    fun addsSchemeAndKeepsPort() =
        assertEquals("http://exemple.com:8080", normalizeServerUrl("exemple.com:8080"))

    @Test
    fun stripsTrailingSlashAndPath() {
        assertEquals("http://exemple.com:8080", normalizeServerUrl("http://exemple.com:8080/"))
        assertEquals("https://tv.exemple.com", normalizeServerUrl(" https://tv.exemple.com/player_api.php "))
        assertEquals(
            "http://exemple.com:8080",
            normalizeServerUrl("http://exemple.com:8080/get.php?username=a&password=b"),
        )
    }

    @Test
    fun playerApiEncodesCredentials() {
        val u = XtreamUrls("http://s", "user", "p@ss w")
        assertEquals("http://s/player_api.php?username=user&password=p%40ss+w", u.playerApi())
        assertEquals(
            "http://s/player_api.php?username=user&password=p%40ss+w&action=get_short_epg&stream_id=5&limit=2",
            u.playerApi("get_short_epg", mapOf("stream_id" to "5", "limit" to "2")),
        )
    }

    @Test
    fun liveUrl() =
        assertEquals("http://s/live/user/pass/12.ts", XtreamUrls("http://s", "user", "pass").live("12", "ts"))

    @Test
    fun rejectsAddressWithoutHost() {
        assertThrows(IllegalArgumentException::class.java) { normalizeServerUrl("") }
        assertThrows(IllegalArgumentException::class.java) { normalizeServerUrl("http://") }
        assertThrows(IllegalArgumentException::class.java) { normalizeServerUrl("pas une adresse") }
    }

    @Test
    fun playlistLinkGetsASchemeWhenMissing() {
        assertEquals("http://exemple.com/get.php?username=a&password=b", normalizePlaylistUrl(" exemple.com/get.php?username=a&password=b "))
        assertEquals("https://exemple.com/liste.m3u", normalizePlaylistUrl("https://exemple.com/liste.m3u"))
    }

    @Test
    fun playlistAddressIsShownWithoutItsCredentials() {
        assertEquals("exemple.com:8080", maskPlaylistUrl("http://exemple.com:8080/get.php?username=a&password=b"))
        assertEquals("exemple.com", maskPlaylistUrl("https://exemple.com/secret-user/secret-pass/liste.m3u"))
        assertEquals("exemple.com", maskPlaylistUrl("https://user:pass@exemple.com/liste.m3u"))
        assertEquals(null, maskPlaylistUrl("pas une adresse"))
    }
}
