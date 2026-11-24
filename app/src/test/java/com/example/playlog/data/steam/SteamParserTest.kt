package com.example.playlog.data.steam

import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SteamParserTest {
    private val steamSpyList = """
        {"570": {"appid": 570, "name": "Dota 2", "positive": 100, "negative": 100},
         "730": {"appid": 730, "name": "Counter-Strike 2", "positive": 900, "negative": 100},
         "0": {"appid": 0, "name": ""}}
    """.trimIndent()

    @Test
    fun parseSteamSpyList_sortsByReviewsAndSkipsInvalid() {
        val games = SteamParser.parseSteamSpyList(steamSpyList)
        assertEquals(listOf(730, 570), games.map { it.id })
        assertEquals(4.5, games[0].rating, 1e-9)
        assertEquals("https://cdn.akamai.steamstatic.com/steam/apps/730/header.jpg", games[0].imageUrl)
        assertTrue(games[0].genres.isEmpty())
    }

    @Test
    fun parseSteamSpyList_tagsTheQueriedGenre() {
        val rpg = Genre("rpg", "RPG")
        assertTrue(SteamParser.parseSteamSpyList(steamSpyList, rpg).all { it.genres == listOf(rpg) })
    }

    @Test
    fun parseSearch_keepsAppsOnly() {
        val json = """
            {"total": 2, "items": [
              {"type": "app", "name": "ELDEN RING", "id": 1245620, "metascore": "94"},
              {"type": "sub", "name": "Bundle", "id": 99},
              {"type": "app", "name": "Hades Original Soundtrack", "id": 98},
              {"type": "app", "name": "Hades II OST", "id": 97},
              {"type": "app", "name": "No score", "id": 5, "metascore": ""}]}
        """.trimIndent()
        val games = SteamParser.parseSearch(json)
        assertEquals(listOf(1245620, 5), games.map { it.id })
        assertTrue(games.all { it.rating == 0.0 })
    }

    @Test
    fun parseDetails_mapsAllFields() {
        val json = """
            {"1245620": {"success": true, "data": {
              "name": "ELDEN RING",
              "short_description": "Rise, Tarnished &amp; be <b>guided</b> by &quot;grace&quot;.",
              "header_image": "https://example.com/header.jpg",
              "release_date": {"coming_soon": false, "date": "24 Feb, 2022"},
              "platforms": {"windows": true, "mac": false, "linux": true},
              "genres": [{"id": "1", "description": "Action"}, {"id": "29", "description": "Massively Multiplayer"}]}}}
        """.trimIndent()
        val game = SteamParser.parseDetails(json, 1245620, 4.2)
        assertEquals("ELDEN RING", game.name)
        assertEquals("2022-02-24", game.released)
        assertEquals("https://example.com/header.jpg", game.imageUrl)
        assertEquals(listOf("Windows", "Linux"), game.platforms)
        assertEquals(listOf(Genre("action", "Action"), Genre("massively-multiplayer", "Massively Multiplayer")), game.genres)
        assertEquals("Rise, Tarnished & be guided by \"grace\".", game.description)
        assertEquals(4.2, game.rating, 1e-9)
    }

    @Test(expected = IOException::class)
    fun parseDetails_unknownAppThrows() {
        SteamParser.parseDetails("""{"42": {"success": false}}""", 42, 0.0)
    }

    @Test
    fun isoDate_handlesSteamFormats() {
        assertEquals("2022-02-24", SteamParser.isoDate("24 Feb, 2022"))
        assertEquals("2012-08-21", SteamParser.isoDate("Aug 21, 2012"))
        assertNull(SteamParser.isoDate("Coming soon"))
        assertNull(SteamParser.isoDate(null))
    }

    @Test
    fun steamSpyRating_withoutReviewsIsZero() {
        assertEquals(0.0, SteamParser.parseSteamSpyRating("""{"appid": 1, "positive": 0, "negative": 0}"""), 1e-9)
    }

    @Test
    fun profileGenres_matchSteamSlugs() {
        Genres.ALL.forEach { assertEquals(it.slug, SteamParser.slug(it.name)) }
    }
}
