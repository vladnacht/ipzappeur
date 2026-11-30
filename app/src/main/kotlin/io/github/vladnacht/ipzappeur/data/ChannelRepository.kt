package io.github.vladnacht.ipzappeur.data

import io.github.vladnacht.ipzappeur.data.model.CAT_ALL
import io.github.vladnacht.ipzappeur.data.model.CAT_FAVORITES
import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Adult content is already removed; [channels] are sorted by number. */
data class Catalog(val savedAt: Long?, val categories: List<Category>, val channels: List<Channel>)

data class UiCategory(val id: String, val name: String, val count: Int)

class ChannelRepository(
    private val cache: ChannelCache,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Lookup tables built once per catalog; they hold references, never copies of the channels. */
    private class Index(catalog: Catalog) {
        val byId: Map<String, Channel> = catalog.channels.associateBy { it.id }
        val byNumber: Map<Int, Channel> = HashMap<Int, Channel>().apply {
            catalog.channels.forEach { putIfAbsent(it.number, it) }
        }
        val byCategory: Map<String, List<Channel>> = catalog.channels.groupBy { it.categoryId }
        val foldedNames: List<String> by lazy { catalog.channels.map { it.name.foldAccents() } }
    }

    private val empty = Catalog(null, emptyList(), emptyList())
    private val _catalog = MutableStateFlow(empty)
    val catalog: StateFlow<Catalog> = _catalog

    @Volatile
    private var index = Index(empty)

    // Bumped by clear(): a refresh that started before a logout must not bring the list back.
    @Volatile
    private var generation = 0

    private fun publish(catalog: Catalog) {
        index = Index(catalog)
        _catalog.value = catalog
    }

    /** Blocking file read: call it off the main thread. */
    fun loadFromCache() {
        cache.read()?.let { publish(Catalog(it.savedAt, it.categories, it.channels)) }
    }

    /** On failure the previous catalog stays in place, so a provider outage never empties the list. */
    suspend fun refresh(source: ChannelSource): Result<Unit> = try {
        val startedIn = generation
        val playlist = source.fetch()
        val fresh = withContext(Dispatchers.Default) {
            Catalog(
                savedAt = clock(),
                // Providers do send the same category twice; ids are list keys in the UI.
                categories = playlist.categories.filterNot { it.adult }.distinctBy { it.id },
                // Ids are list keys in the UI: a playlist that lists a stream twice keeps the first.
                channels = playlist.channels.filterNot { it.adult }.distinctBy { it.id }.sortedBy { it.number },
            )
        }
        check(generation == startedIn) { "Déconnexion pendant l'actualisation" }
        withContext(Dispatchers.IO) { cache.write(Cached(fresh.savedAt!!, fresh.categories, fresh.channels)) }
        if (generation != startedIn) {
            // Logged out while the file was being written: the list holds stream URLs, it must not stay.
            cache.delete()
            error("Déconnexion pendant l'actualisation")
        }
        publish(fresh)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun isStale(): Boolean {
        val savedAt = _catalog.value.savedAt ?: return true
        return clock() - savedAt > STALE_AFTER_MS
    }

    fun clear() {
        generation++
        cache.delete()
        publish(empty)
    }

    /** Favorites, then everything, then the provider's categories that still have channels. */
    fun categoriesForUi(favorites: Set<String>): List<UiCategory> {
        val idx = index
        val catalog = _catalog.value
        return buildList {
            add(UiCategory(CAT_FAVORITES, CAT_FAVORITES, favorites.count { it in idx.byId }))
            add(UiCategory(CAT_ALL, CAT_ALL, catalog.channels.size))
            catalog.categories.forEach { c ->
                val count = idx.byCategory[c.id]?.size ?: 0
                if (count > 0) add(UiCategory(c.id, c.name, count))
            }
        }
    }

    fun channelsIn(categoryId: String, favorites: Set<String>): List<Channel> = when (categoryId) {
        CAT_ALL -> _catalog.value.channels
        CAT_FAVORITES -> _catalog.value.channels.filter { it.id in favorites }
        else -> index.byCategory[categoryId].orEmpty()
    }

    fun search(query: String): List<Channel> {
        val q = query.trim().foldAccents()
        if (q.isEmpty()) return emptyList()
        val idx = index
        val channels = _catalog.value.channels
        return channels.filterIndexed { i, _ -> q in idx.foldedNames[i] }
    }

    fun byNumber(number: Int): Channel? = index.byNumber[number]

    fun byId(id: String): Channel? = index.byId[id]

    private companion object {
        const val STALE_AFTER_MS = 24 * 3600_000L
    }
}
