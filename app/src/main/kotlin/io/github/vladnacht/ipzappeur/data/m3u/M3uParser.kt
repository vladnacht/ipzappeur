package io.github.vladnacht.ipzappeur.data.m3u

import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.Playlist
import io.github.vladnacht.ipzappeur.data.xtream.isAdultName

object M3uParser {
    private const val DEFAULT_GROUP = "Autres"
    private val attribute = Regex("""(\S+?)="(.*?)"""")

    /** @throws IllegalArgumentException when the text is not an M3U playlist. */
    fun parse(text: String): Playlist {
        val body = text.removePrefix("﻿")
        require(body.trimStart().startsWith("#EXTM3U")) { "Ce lien n'est pas une playlist M3U" }

        val channels = ArrayList<Channel>()
        val categories = LinkedHashMap<String, Category>()
        var pending: String? = null
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF") -> pending = line
                line.startsWith("#") -> Unit
                pending != null -> {
                    val info = pending
                    pending = null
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
                        url = line,
                    )
                }
            }
        }
        return Playlist(categories.values.toList(), channels)
    }

    // With attributes the name follows the last `",` so commas inside the name or a value survive.
    private fun nameOf(info: String, hasAttributes: Boolean): String {
        val cut = if (hasAttributes) info.lastIndexOf("\",").let { if (it >= 0) it + 1 else info.indexOf(',') } else info.indexOf(',')
        return if (cut >= 0) info.substring(cut + 1).trim() else ""
    }
}
