package com.example.playlog.data.gog

import com.example.playlog.model.GameSource
import com.example.playlog.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GogParserTest {
    private val catalog = """
        {"products": [
          {"id": "1207658924", "title": "The Witcher: Enhanced Edition",
           "coverHorizontal": "https://images.gog-statics.com/abc.png", "releaseDate": "2007.10.26",
           "reviewsRating": 44, "operatingSystems": ["windows", "osx"],
           "genres": [{"name": "Role-playing", "slug": "rpg"}, {"name": "Fantasy", "slug": "fantasy"}],
           "tags": [{"name": "Indie", "slug": "indie"}, {"name": "Story Rich", "slug": "story-rich"}]},
          {"id": "42", "title": "Too small to be a GOG id"},
          {"id": "1500000000", "title": ""}
        ]}
    """.trimIndent()

    @Test
    fun parseCatalog_readsGamesAndSkipsInvalid() {
        val games = GogParser.parseCatalog(catalog)
        assertEquals(1, games.size)
        val g = games[0]
        assertEquals(1207658924, g.id)
        assertEquals(GameSource.GOG, g.source)
        assertEquals("https://images.gog-statics.com/abc.png", g.imageUrl)
        assertEquals("2007-10-26", g.released)
        assertEquals(4.4, g.rating, 1e-9)
        assertEquals(listOf("rpg", "fantasy", "indie"), g.genres.map { it.slug })
        assertEquals("RPG", g.genres[0].name)
        assertEquals(listOf("Windows", "macOS"), g.platforms)
    }

    @Test
    fun parseCatalog_tagsTheQueriedGenreOnce() {
        val rpg = Genre("rpg", "RPG")
        val genres = GogParser.parseCatalog(catalog, rpg)[0].genres
        assertEquals(rpg, genres[0])
        assertEquals(1, genres.count { it.slug == "rpg" })
    }

    @Test
    fun parseDetails_readsTheV2Answer() {
        val json = """
            {"description": "<p>The Witcher is a <b>role-playing</b> game.<br>It is dark.</p>",
             "_embedded": {
               "product": {"title": "The Witcher: Enhanced Edition", "globalReleaseDate": "2007-10-26T00:00:00+02:00",
                 "_links": {"image": {"href": "https://images.gog-statics.com/abc_{formatter}.png"}}},
               "tags": [{"name": "Role-playing"}, {"name": "Action"}],
               "supportedOperatingSystems": [{"operatingSystem": {"name": "windows"}}, {"operatingSystem": {"name": "linux"}}]
             }}
        """.trimIndent()
        val g = GogParser.parseDetails(json, 1207658924, 4.4)
        assertEquals("The Witcher: Enhanced Edition", g.name)
        assertEquals("https://images.gog-statics.com/abc.png", g.imageUrl)
        assertEquals("2007-10-26", g.released)
        assertEquals(listOf("rpg", "action"), g.genres.map { it.slug })
        assertEquals(listOf("Windows", "Linux"), g.platforms)
        assertEquals("The Witcher is a role-playing game. It is dark.", g.description)
        assertEquals(4.4, g.rating, 1e-9)
    }

    @Test(expected = IOException::class)
    fun parseDetails_throwsWithoutProduct() {
        GogParser.parseDetails("""{"_embedded": {}}""", 1207658924, 0.0)
    }

    @Test
    fun parseRating_isZeroWithoutReviews() {
        assertEquals(4.4, GogParser.parseRating("""{"value": 4.4000000000000004, "count": 3447}"""), 1e-9)
        assertEquals(0.0, GogParser.parseRating("""{"value": 0, "count": 0}"""), 1e-9)
    }

    @Test
    fun isoDate_readsBothFormats() {
        assertEquals("2015-05-19", GogParser.isoDate("2015.05.19"))
        assertEquals("2015-05-19", GogParser.isoDate("2015-05-19T01:00:00+0200"))
        assertNull(GogParser.isoDate(""))
        assertNull(GogParser.isoDate(null))
    }

    @Test
    fun summary_skipsHeadingsAndBullets() {
        val html = "<b>Ultimate Edition includes:<br>- Origins <br>- Awakening Expansion Pack</b><br><br>" +
            "<b>Dragon Age: Origins</b><br>You are a Grey Warden.<br><br>Fight for Thedas."
        assertEquals("You are a Grey Warden. Fight for Thedas.", GogParser.summary(html))
    }

    @Test
    fun summary_cutsAfterASentence() {
        val text = "This first sentence is long enough here. " + "word ".repeat(200)
        val s = GogParser.summary(text, 100)
        assertEquals("This first sentence is long enough here.", s)
        assertTrue(GogParser.summary("short").length <= 600)
    }
}
