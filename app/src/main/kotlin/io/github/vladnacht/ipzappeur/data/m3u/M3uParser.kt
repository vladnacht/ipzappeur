package io.github.vladnacht.ipzappeur.data.m3u

import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.Playlist
import io.github.vladnacht.ipzappeur.data.xtream.isAdultName
import java.io.Reader
import java.io.StringReader

object M3uParser {
    private const val DEFAULT_GROUP = "Autres"
    private val attribute = Regex("""(\S+?)="(.*?)"""")

    fun parse(text: String): Playlist = parse(StringReader(text))

    /**
     * Reads the playlist line by line, so a provider's 50 MB list never sits in memory as one string.
     * @throws IllegalArgumentException when the content is not an M3U playlist.
     */
    fun parse(reader: Reader): Playlist {
        val lines = reader.buffered().lineSequence().map { it.removePrefix("\uFEFF").trim() }.filter { it.isNotEmpty() }.iterator()
        require(lines.hasNext() && lines.next().startsWith("#EXTM3U")) { "Ce lien n'est pas une playlist M3U" }

        val channels = ArrayList<Channel>()
        val categories = LinkedHashMap<String, Category>()
        var pending: String? = null
        for (line in lines) {
            when {
                line.startsWith("#EXTINF") -> pending = line
                line.startsWith("#") -> Unit
                pending != null -> {
                    val info = pending
                    pending = null
                    // The app plays live channels only: the films and series of a playlist are left out.
                    if (isVideoOnDemand(line)) continue
                    val attrs = attribute.findAll(info).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    val group = attrs["group-title"]?.trim().takeUnless { it.isNullOrEmpty() } ?: DEFAULT_GROUP
                    val category = categories.getOrPut(group) { Category(group, group, adult = isAdultName(group)) }
                    channels += Channel(
                        id = line,
                        number = attrs["tvg-chno"]?.toIntOrNull() ?: (channels.size + 1),
                        name = nameOf(info, hasAttributes = attrs.isNotEmpty()).ifEmpty { "Chaîne ${channels.size + 1}" },
                        logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                        categoryId = group,
                        epgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
                        adult = category.adult,
                        // The id already is the stream URL: storing it twice would double the list in memory.
                    )
                }
            }
        }
        return Playlist(categories.values.toList(), channels)
    }

    private val videoFiles = listOf(".mp4", ".mkv", ".avi", ".mov", ".m4v", ".flv", ".wmv", ".mpg", ".mpeg", ".webm")

    private fun isVideoOnDemand(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return "/movie/" in path || "/series/" in path || videoFiles.any(path::endsWith)
    }

    // With attributes the name follows the last `",` so commas inside the name or a value survive.
    private fun nameOf(info: String, hasAttributes: Boolean): String {
        val cut = if (hasAttributes) info.lastIndexOf("\",").let { if (it >= 0) it + 1 else info.indexOf(',') } else info.indexOf(',')
        return if (cut >= 0) info.substring(cut + 1).trim() else ""
    }
}
