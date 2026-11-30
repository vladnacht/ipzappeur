package io.github.vladnacht.ipzappeur.data.m3u

import io.github.vladnacht.ipzappeur.data.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    private val m3u = "﻿#EXTM3U\r\n" +
        "#EXTINF:-1 tvg-id=\"cs1.fr\" tvg-logo=\"http://l/cs1.png\" group-title=\"Sport\" tvg-chno=\"124\",Canal Sport 1\r\n" +
        "http://s/live/u/p/101.ts\r\n" +
        "#EXTINF:-1 group-title=\"Infos\",Info 24, la chaîne\r\n" +
        "http://s/live/u/p/102.ts\r\n" +
        "#EXTINF:-1,Nom simple\r\n" +
        "\r\n" +
        "http://s/live/u/p/103.ts\r\n" +
        "#EXTINF:-1 group-title=\"XXX\",Interdit\r\n" +
        "#EXTVLCOPT:http-user-agent=x\r\n" +
        "http://s/live/u/p/104.ts\r\n" +
        "#EXTINF:-1,Sans URL\r\n"

    @Test
    fun parsesChannelsAndCategories() {
        val p = M3uParser.parse(m3u)
        assertEquals(4, p.channels.size)
        assertEquals(
            Channel(
                id = "http://s/live/u/p/101.ts", number = 124, name = "Canal Sport 1", logo = "http://l/cs1.png",
                categoryId = "Sport", epgId = "cs1.fr",
            ),
            p.channels[0],
        )
        assertEquals("Info 24, la chaîne", p.channels[1].name)
        assertEquals(2, p.channels[1].number)
        assertEquals("Autres", p.channels[2].categoryId)
        assertNull(p.channels[2].logo)
        assertTrue(p.channels[3].adult)
        assertEquals(listOf("Sport", "Infos", "Autres", "XXX"), p.categories.map { it.id })
        assertTrue(p.categories[3].adult)
    }

    @Test
    fun rejectsNonM3u() {
        assertThrows(IllegalArgumentException::class.java) { M3uParser.parse("<html>") }
    }

    @Test
    fun acceptsUnixLineEndingsAndNoBom() {
        val p = M3uParser.parse("#EXTM3U\n#EXTINF:-1,Une\nhttp://x/1.ts\n")
        assertEquals(listOf("Une"), p.channels.map { it.name })
    }

    @Test
    fun readsFromAStreamLineByLine() {
        val p = M3uParser.parse(java.io.StringReader(m3u))
        assertEquals(4, p.channels.size)
        assertEquals("Canal Sport 1", p.channels[0].name)
    }

    @Test
    fun rejectsAStreamThatIsNotAPlaylist() {
        assertThrows(IllegalArgumentException::class.java) { M3uParser.parse(java.io.StringReader("<html>\n<body>")) }
        assertThrows(IllegalArgumentException::class.java) { M3uParser.parse(java.io.StringReader("")) }
    }

    @Test
    fun filmsAndSeriesOfAPlaylistAreNotChannels() {
        val p = M3uParser.parse(
            "#EXTM3U\n" +
                "#EXTINF:-1 group-title=\"Sport\",Direct\nhttp://s/live/u/p/1.ts\n" +
                "#EXTINF:-1 group-title=\"Sport\",Direct sans extension\nhttp://s/u/p/2\n" +
                "#EXTINF:-1 group-title=\"Sport\",Direct HLS\nhttp://s/live/u/p/3.m3u8?token=x\n" +
                "#EXTINF:-1 group-title=\"Films\",Un film\nhttp://s/movie/u/p/10.mkv\n" +
                "#EXTINF:-1 group-title=\"Films\",Un film mp4\nhttp://s/u/p/11.MP4\n" +
                "#EXTINF:-1 group-title=\"Séries\",Épisode\nhttp://s/series/u/p/12.ts\n",
        )
        assertEquals(listOf("Direct", "Direct sans extension", "Direct HLS"), p.channels.map { it.name })
        assertEquals(listOf(1, 2, 3), p.channels.map { it.number })
        assertEquals(listOf("Sport"), p.categories.map { it.id })
    }
}
