package io.github.vladnacht.ipzappeur.data.xtream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamParseTest {
    private val login =
        """{"user_info":{"auth":1,"status":"Active","exp_date":"1710000000","max_connections":"1","allowed_output_formats":["m3u8","ts"]},"server_info":{"url":"s"}}"""

    @Test
    fun parsesActiveLogin() {
        val l = parseLogin(login)
        assertTrue(l.auth)
        assertEquals("Active", l.status)
        assertEquals(1710000000L, l.expiresAt)
        assertEquals(listOf("m3u8", "ts"), l.allowedFormats)
        assertEquals(1, l.maxConnections)
    }

    @Test
    fun authAsStringAndNullExpiry() {
        val l = parseLogin("""{"user_info":{"auth":"1","status":"Active","exp_date":null,"allowed_output_formats":["ts"]}}""")
        assertTrue(l.auth)
        assertNull(l.expiresAt)
        assertNull(l.maxConnections)
    }

    @Test
    fun refusedLogin() = assertFalse(parseLogin("""{"user_info":{"auth":0}}""").auth)

    @Test
    fun loginWithoutUserInfoIsRefused() = assertFalse(parseLogin("""{}""").auth)

    @Test
    fun htmlInsteadOfJsonIsAnIoError() {
        assertThrows(java.io.IOException::class.java) { parseLogin("<html>503</html>") }
        assertThrows(java.io.IOException::class.java) { parseStreams("<html>", emptySet()) }
        assertThrows(java.io.IOException::class.java) { parseCategories("<html>503</html>") }
    }

    @Test
    fun categoriesWithAdultFlag() {
        val c = parseCategories(
            """[{"category_id":"1","category_name":"Sport","parent_id":0},{"category_id":"39","category_name":"XXX Adult","parent_id":0},{"category_id":7,"category_name":null}]""",
        )
        assertEquals(listOf("1", "39", "7"), c.map { it.id })
        assertFalse(c[0].adult)
        assertTrue(c[1].adult)
        assertEquals("Catégorie 7", c[2].name)
    }

    @Test
    fun streamsTolerateMessyFields() {
        val body = """[
          {"num":12,"name":"Canal Sport 1","stream_id":101,"stream_icon":"http://l/1.png","category_id":"1","is_adult":"0","epg_channel_id":"cs1.fr","extra":{"x":1}},
          {"num":"13","name":" Café TV ","stream_id":"102","stream_icon":"","category_id":"9999"},
          {"name":"Sans numéro","stream_id":103,"category_id":"39","is_adult":"1"},
          {"name":"Sans id","category_id":"1"},
          {"name":null,"stream_id":104,"category_id":null,"is_adult":1}]"""
        val s = parseStreams(body, adultCategoryIds = setOf("39"))
        assertEquals(4, s.size)
        assertEquals(listOf(12, 13, 3, 5), s.map { it.number })
        assertEquals("Café TV", s[1].name)
        assertNull(s[1].logo)
        assertEquals("9999", s[1].categoryId)
        assertEquals("101", s[0].id)
        assertEquals("cs1.fr", s[0].epgId)
        assertFalse(s[0].adult)
        assertTrue(s[2].adult)
        assertEquals("Chaîne 104", s[3].name)
        assertEquals("", s[3].categoryId)
        assertTrue(s[3].adult)
    }

    @Test
    fun adultNames() {
        assertTrue(isAdultName("Films XXX"))
        assertTrue(isAdultName("18+ Cinéma"))
        assertTrue(isAdultName("ADULT"))
        assertFalse(isAdultName("Sport"))
        assertFalse(isAdultName("Enfants"))
    }

    @Test
    fun authSentAsBooleanIsAccepted() =
        assertTrue(parseLogin("""{"user_info":{"auth":true,"status":"Active"}}""").auth)

    @Test
    fun accountIsActiveUnlessTheProviderSaysOtherwise() {
        assertTrue(parseLogin("""{"user_info":{"auth":1,"status":"Active"}}""").active)
        assertTrue(parseLogin("""{"user_info":{"auth":1,"status":"active"}}""").active)
        assertTrue(parseLogin("""{"user_info":{"auth":1}}""").active)
        assertFalse(parseLogin("""{"user_info":{"auth":1,"status":"Expired"}}""").active)
        assertFalse(parseLogin("""{"user_info":{"auth":1,"status":"Banned"}}""").active)
    }
}
