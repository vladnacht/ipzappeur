package io.github.vladnacht.ipzappeur.data

import io.github.vladnacht.ipzappeur.data.m3u.M3uParser
import io.github.vladnacht.ipzappeur.data.model.Playlist
import io.github.vladnacht.ipzappeur.data.xtream.XtreamClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

fun interface ChannelSource {
    suspend fun fetch(): Playlist
}

class XtreamChannelSource(private val client: XtreamClient) : ChannelSource {
    override suspend fun fetch(): Playlist = client.fetchPlaylist()
}

class M3uChannelSource(private val http: OkHttpClient, private val url: String) : ChannelSource {
    /** @throws IllegalArgumentException when the link is not an M3U playlist, IOException on network failure. */
    override suspend fun fetch(): Playlist = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder().url(url.trim()).build()
        } catch (e: IllegalArgumentException) {
            throw IOException("Adresse invalide", e)
        }
        // shortcut: the whole playlist is read as one string (about 10 MB for 30 000 channels); parse line by line from the stream if that ever hurts a small box.
        val text = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.string()
        }
        M3uParser.parse(text)
    }
}
