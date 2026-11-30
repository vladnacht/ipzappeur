package io.github.vladnacht.ipzappeur.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** [id] is the Xtream stream id, or the stream URL itself for an M3U playlist. */
@Serializable
data class Channel(
    val id: String,
    val number: Int,
    val name: String,
    val logo: String? = null,
    val categoryId: String,
    val epgId: String? = null,
    val adult: Boolean = false,
    val url: String? = null,
)

@Serializable
data class Category(val id: String, val name: String, val adult: Boolean = false)

@Serializable
sealed class Account {
    @Serializable
    @SerialName("xtream")
    data class Xtream(
        val server: String,
        val username: String,
        val password: String,
        val allowedFormats: List<String>,
        val expiresAt: Long?,
        val status: String,
        val maxConnections: Int?,
    ) : Account()

    @Serializable
    @SerialName("m3u")
    data class M3u(val url: String) : Account()
}

/** [start] and [end] are epoch seconds. */
data class Program(val title: String, val start: Long, val end: Long)

data class NowNext(val now: Program?, val next: Program?)

data class Playlist(val categories: List<Category>, val channels: List<Channel>)

enum class StreamFormat { AUTO, HLS, TS }

// Ids of the two built-in lists. The leading NUL keeps them apart from any provider category,
// even an M3U group literally named "all" or "fav": category ids are list keys and must be unique.
const val CAT_FAVORITES = "\u0000fav"
const val CAT_ALL = "\u0000all"
