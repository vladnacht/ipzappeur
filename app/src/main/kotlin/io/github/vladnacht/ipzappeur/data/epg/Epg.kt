package io.github.vladnacht.ipzappeur.data.epg

import io.github.vladnacht.ipzappeur.data.model.NowNext
import io.github.vladnacht.ipzappeur.data.model.Program
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import io.github.vladnacht.ipzappeur.data.xtream.text
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okio.ByteString.Companion.decodeBase64
import java.util.concurrent.ConcurrentHashMap

/** Xtream sends EPG titles in base64. Text that does not decode cleanly is returned as it came. */
fun decodeB64(s: String): String {
    val decoded = s.trim().decodeBase64()?.utf8() ?: return s
    return if ('�' in decoded) s else decoded
}

/**
 * Reads a get_short_epg answer. "Now" is the listing covering [nowSec], or the first one when
 * none does; "next" is the one after it. An unreadable answer simply gives no programme.
 */
fun parseShortEpg(body: String, nowSec: Long): NowNext {
    val listings = runCatching {
        (XtreamJson.parseToJsonElement(body) as? JsonObject)?.get("epg_listings") as? JsonArray
    }.getOrNull().orEmpty()
    val programs = listings.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val start = o["start_timestamp"].text()?.toLongOrNull() ?: return@mapNotNull null
        val end = o["stop_timestamp"].text()?.toLongOrNull() ?: return@mapNotNull null
        Program(decodeB64(o["title"].text().orEmpty()).trim(), start, end)
    }
    if (programs.isEmpty()) return NowNext(null, null)
    val current = programs.indexOfFirst { nowSec >= it.start && nowSec < it.end }.takeIf { it >= 0 } ?: 0
    return NowNext(programs[current], programs.getOrNull(current + 1))
}

/** Keeps each channel's now/next for ten minutes so moving through the list does not hammer the provider. */
class EpgCache(
    private val fetch: suspend (streamId: String) -> NowNext,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Entry(val at: Long, val value: NowNext)

    private val entries = ConcurrentHashMap<String, Entry>()

    suspend fun get(streamId: String): NowNext {
        val now = clock()
        entries[streamId]?.let { if (now - it.at <= TTL_MS) return it.value }
        val value = try {
            fetch(streamId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return NowNext(null, null) // not cached: the next focus tries again
        }
        if (entries.size >= MAX_ENTRIES) entries.clear()
        entries[streamId] = Entry(now, value)
        return value
    }

    private companion object {
        const val TTL_MS = 10 * 60_000L
        const val MAX_ENTRIES = 300
    }
}
