package io.github.vladnacht.ipzappeur.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.async
import kotlinx.coroutines.CompletableDeferred
import io.github.vladnacht.ipzappeur.data.model.CAT_ALL
import io.github.vladnacht.ipzappeur.data.model.CAT_FAVORITES
import io.github.vladnacht.ipzappeur.data.model.Category
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.Playlist
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelRepositoryTest {
    private val sport = Category("1", "Sport")
    private val adult = Category("39", "XXX", adult = true)
    private val a = Channel("101", 124, "Canal Sport 1", categoryId = "1")
    private val b = Channel("102", 13, "Café TV", categoryId = "9999")
    private val x = Channel("103", 3, "Interdit", categoryId = "39", adult = true)
    private val playlist = Playlist(listOf(sport, adult), listOf(a, b, x))
    private var now = 1_000_000_000_000L
    private fun repo(file: File) = ChannelRepository(ChannelCache(file, XtreamJson)) { now }
    private val tmp get() = File.createTempFile("channels", ".json").also { it.delete() }

    @Test
    fun refreshStoresFilteredCatalogAndWritesCache() = runTest {
        val f = tmp
        val r = repo(f)
        assertTrue(r.refresh { playlist }.isSuccess)
        assertEquals(listOf("102", "101"), r.catalog.value.channels.map { it.id })
        assertEquals(listOf("1"), r.catalog.value.categories.map { it.id })
        assertEquals(now, r.catalog.value.savedAt)
        assertTrue(f.exists())
        val again = repo(f)
        again.loadFromCache()
        assertEquals(2, again.catalog.value.channels.size)
        assertEquals(now, again.catalog.value.savedAt)
    }

    @Test
    fun failedRefreshKeepsPreviousCatalog() = runTest {
        val r = repo(tmp)
        r.refresh { playlist }
        val res = r.refresh { throw IOException("down") }
        assertTrue(res.isFailure)
        assertEquals(2, r.catalog.value.channels.size)
    }

    @Test
    fun corruptCacheIsIgnored() {
        val f = tmp
        f.writeText("{ pas du json")
        val r = repo(f)
        r.loadFromCache()
        assertTrue(r.catalog.value.channels.isEmpty())
        assertTrue(r.isStale())
    }

    @Test
    fun categoriesAndMembership() = runTest {
        val r = repo(tmp)
        r.refresh { playlist }
        val cats = r.categoriesForUi(favorites = setOf("102"))
        assertEquals(listOf(CAT_FAVORITES, CAT_ALL, "1"), cats.map { it.id })
        assertEquals(listOf(1, 2, 1), cats.map { it.count })
        assertEquals(listOf("102"), r.channelsIn(CAT_FAVORITES, setOf("102")).map { it.id })
        assertEquals(listOf("102", "101"), r.channelsIn(CAT_ALL, emptySet()).map { it.id })
        assertEquals(listOf("101"), r.channelsIn("1", emptySet()).map { it.id })
    }

    @Test
    fun searchIgnoresAccentsAndCase() = runTest {
        val r = repo(tmp)
        r.refresh { playlist }
        assertEquals(listOf("102"), r.search("CAFE").map { it.id })
        assertTrue(r.search("").isEmpty())
        assertTrue(r.search("   ").isEmpty())
    }

    @Test
    fun staleness() = runTest {
        val r = repo(tmp)
        assertTrue(r.isStale())
        r.refresh { playlist }
        assertFalse(r.isStale())
        now += 25 * 3600_000L
        assertTrue(r.isStale())
    }

    @Test
    fun lookups() = runTest {
        val r = repo(tmp)
        r.refresh { playlist }
        assertEquals("101", r.byNumber(124)?.id)
        assertNull(r.byNumber(999_999))
        assertEquals("102", r.byId("102")?.id)
        assertNull(r.byId("103"))
    }

    @Test
    fun clearEmptiesCatalogAndDeletesCache() = runTest {
        val f = tmp
        val r = repo(f)
        r.refresh { playlist }
        r.clear()
        assertTrue(r.catalog.value.channels.isEmpty())
        assertFalse(f.exists())
    }

    @Test
    fun duplicateIdsAreDroppedSoListKeysStayUnique() = runTest {
        val r = repo(tmp)
        r.refresh { Playlist(listOf(sport), listOf(a, a.copy(name = "Doublon"), b)) }
        assertEquals(listOf("102", "101"), r.catalog.value.channels.map { it.id })
        assertEquals("Canal Sport 1", r.byId("101")?.name)
    }

    @Test
    fun duplicateCategoriesAreDroppedSoListKeysStayUnique() = runTest {
        val r = repo(tmp)
        r.refresh { Playlist(listOf(sport, sport.copy(name = "Sport bis"), adult), listOf(a, b)) }
        assertEquals(listOf("1"), r.catalog.value.categories.map { it.id })
        assertEquals(listOf(CAT_FAVORITES, CAT_ALL, "1"), r.categoriesForUi(emptySet()).map { it.id })
    }

    @Test
    fun providerCategoriesCannotCollideWithTheBuiltInLists() = runTest {
        val r = repo(tmp)
        r.refresh { Playlist(listOf(Category("all", "all"), Category("fav", "fav")), listOf(a.copy(categoryId = "all"), b.copy(categoryId = "fav"))) }
        val ids = r.categoriesForUi(emptySet()).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(4, ids.size)
    }

    @Test
    fun aRefreshThatFinishesAfterALogoutLeavesNothingBehind() = runTest {
        val f = tmp
        val r = repo(f)
        val gate = CompletableDeferred<Unit>()
        val refresh = async { r.refresh { gate.await(); playlist } }
        runCurrent()
        r.clear()
        gate.complete(Unit)
        assertTrue(refresh.await().isFailure)
        assertTrue(r.catalog.value.channels.isEmpty())
        assertFalse(f.exists())
        assertFalse(File(f.parentFile, f.name + ".tmp").exists())
    }
}
