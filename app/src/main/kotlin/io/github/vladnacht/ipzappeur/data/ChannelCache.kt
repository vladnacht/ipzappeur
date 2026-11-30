package io.github.vladnacht.ipzappeur.data

import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File

@Serializable
data class Cached(val savedAt: Long, val categories: List<Category>, val channels: List<Channel>)

/** The channel list as one JSON file: read once at launch, rewritten at each refresh. */
@OptIn(ExperimentalSerializationApi::class)
class ChannelCache(private val file: File, private val json: Json) {

    /** A missing or unreadable file is simply no cache. */
    fun read(): Cached? = runCatching {
        file.inputStream().buffered().use { json.decodeFromStream<Cached>(it) }
    }.getOrNull()

    private val tmp = File(file.parentFile, file.name + ".tmp")

    fun write(cached: Cached) {
        // Write beside the file then rename, so a kill mid-write never leaves a truncated cache.
        tmp.outputStream().buffered().use { json.encodeToStream(cached, it) }
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    fun delete() {
        file.delete()
        tmp.delete()
    }
}
