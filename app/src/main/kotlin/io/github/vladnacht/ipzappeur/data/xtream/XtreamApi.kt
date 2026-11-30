package io.github.vladnacht.ipzappeur.data.xtream

import io.github.vladnacht.ipzappeur.data.HttpStatusException
import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.Playlist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeToSequence
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URLEncoder

/**
 * Reduces whatever the user typed or pasted (no scheme, trailing slash, a full
 * player_api.php or get.php link) to "scheme://host[:port]".
 */
fun normalizeServerUrl(input: String): String {
    val trimmed = input.trim()
    val withScheme = if ("://" in trimmed) trimmed else "http://$trimmed"
    val uri = runCatching { URI(withScheme) }.getOrNull()
    val host = uri?.host
    require(!host.isNullOrBlank()) { "Adresse de serveur invalide" }
    val port = if (uri.port != -1) ":${uri.port}" else ""
    return "${uri.scheme.lowercase()}://$host$port"
}

/** A playlist link typed without its scheme gets http://, like the server address. */
fun normalizePlaylistUrl(input: String): String {
    val trimmed = input.trim()
    return if ("://" in trimmed) trimmed else "http://$trimmed"
}

/**
 * What may be shown on screen of a playlist link: its host only. Providers put the user name
 * and password in the query or in the path, so neither is ever displayed. Null when unreadable.
 */
fun maskPlaylistUrl(url: String): String? {
    val uri = runCatching { URI(url.trim()) }.getOrNull()
    val host = uri?.host?.takeIf { it.isNotBlank() } ?: return null
    return if (uri.port != -1) "$host:${uri.port}" else host
}

class XtreamUrls(val server: String, val username: String, val password: String) {

    fun playerApi(action: String? = null, params: Map<String, String> = emptyMap()): String = buildString {
        append(server).append("/player_api.php?username=").append(query(username))
        append("&password=").append(query(password))
        if (action != null) append("&action=").append(query(action))
        params.forEach { (k, v) -> append('&').append(query(k)).append('=').append(query(v)) }
    }

    fun live(streamId: String, ext: String): String =
        "$server/live/${path(username)}/${path(password)}/$streamId.$ext"

    private fun query(s: String) = URLEncoder.encode(s, "UTF-8")

    // In a path segment "+" is a literal plus, so spaces must be %20.
    private fun path(s: String) = query(s).replace("+", "%20")
}

/** Providers send numbers as strings, strings as numbers, nulls and unknown keys: accept all of it. */
val XtreamJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

data class LoginInfo(
    val auth: Boolean,
    val status: String,
    val expiresAt: Long?,
    val allowedFormats: List<String>,
    val maxConnections: Int?,
) {
    /** Panels that send no status at all are taken as active: refusing them would lock the user out. */
    val active: Boolean get() = status.isBlank() || status.equals("Active", ignoreCase = true)
}

internal fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

/** Anything that is not the JSON we expect (an HTML error page, a truncated body) is an I/O failure. */
private inline fun <T> readingJson(block: () -> T): T = try {
    block()
} catch (e: SerializationException) {
    throw IOException("Réponse illisible du fournisseur", e)
}

/** Lenient parsing reads an HTML error page as one bare string: reject anything that is not an object or array. */
private fun parseRoot(body: String): JsonElement = readingJson {
    XtreamJson.parseToJsonElement(body).also {
        if (it is JsonPrimitive) throw IOException("Réponse illisible du fournisseur")
    }
}

fun parseLogin(body: String): LoginInfo {
    val user = (parseRoot(body) as? JsonObject)?.get("user_info") as? JsonObject
    return LoginInfo(
        auth = user?.get("auth").text().let { it == "1" || it.equals("true", ignoreCase = true) },
        status = user?.get("status").text().orEmpty(),
        expiresAt = user?.get("exp_date").text()?.toLongOrNull(),
        allowedFormats = (user?.get("allowed_output_formats") as? JsonArray).orEmpty().mapNotNull { it.text() },
        maxConnections = user?.get("max_connections").text()?.toIntOrNull(),
    )
}

fun isAdultName(name: String): Boolean {
    val n = name.lowercase()
    return "adult" in n || "xxx" in n || "18+" in n
}

fun parseCategories(body: String): List<Category> =
    (parseRoot(body) as? JsonArray).orEmpty().mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val id = o["category_id"].text() ?: return@mapNotNull null
        val name = o["category_name"].text()?.trim().takeUnless { it.isNullOrEmpty() } ?: "Catégorie $id"
        Category(id, name, adult = isAdultName(name))
    }

@Serializable
private class StreamDto(
    val num: JsonElement? = null,
    val name: JsonElement? = null,
    @SerialName("stream_id") val streamId: JsonElement? = null,
    @SerialName("stream_icon") val icon: JsonElement? = null,
    @SerialName("category_id") val categoryId: JsonElement? = null,
    @SerialName("epg_channel_id") val epgId: JsonElement? = null,
    @SerialName("is_adult") val isAdult: JsonElement? = null,
)

fun parseStreams(body: String, adultCategoryIds: Set<String>): List<Channel> =
    parseStreams(body.byteInputStream(), adultCategoryIds)

/** Decodes the array one element at a time so a 30 000-channel list never sits in memory twice. */
@OptIn(ExperimentalSerializationApi::class)
internal fun parseStreams(input: InputStream, adultCategoryIds: Set<String>): List<Channel> = readingJson {
    val out = ArrayList<Channel>()
    var index = 0
    for (dto in XtreamJson.decodeToSequence<StreamDto>(input, DecodeSequenceMode.ARRAY_WRAPPED)) {
        index++
        val id = dto.streamId.text() ?: continue
        val categoryId = dto.categoryId.text().orEmpty()
        out += Channel(
            id = id,
            number = dto.num.text()?.toIntOrNull() ?: index,
            name = dto.name.text()?.trim().takeUnless { it.isNullOrEmpty() } ?: "Chaîne $id",
            logo = dto.icon.text()?.takeIf { it.isNotBlank() },
            categoryId = categoryId,
            epgId = dto.epgId.text()?.takeIf { it.isNotBlank() },
            adult = dto.isAdult.text() == "1" || categoryId in adultCategoryIds,
        )
    }
    out
}

class XtreamClient(private val http: OkHttpClient, private val urls: XtreamUrls) {

    suspend fun login(): LoginInfo = get(urls.playerApi()) { parseLogin(it.string()) }

    suspend fun fetchPlaylist(): Playlist {
        val categories = get(urls.playerApi("get_live_categories")) { parseCategories(it.string()) }
        val adultIds = categories.filter { it.adult }.mapTo(HashSet()) { it.id }
        val channels = get(urls.playerApi("get_live_streams")) { parseStreams(it.byteStream(), adultIds) }
        return Playlist(categories, channels)
    }

    suspend fun shortEpgBody(streamId: String): String =
        get(urls.playerApi("get_short_epg", mapOf("stream_id" to streamId, "limit" to "2"))) { it.string() }

    private suspend fun <T> get(url: String, read: (ResponseBody) -> T): T = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            throw IOException("Adresse invalide", e)
        }
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            read(response.body)
        }
    }
}
