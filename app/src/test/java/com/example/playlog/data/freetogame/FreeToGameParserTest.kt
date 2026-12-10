package com.example.playlog.data.freetogame

import com.example.playlog.model.GameSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class FreeToGameParserTest {
    @Test
    fun parseList_storesNegativeIds() {
        val json = """
            [{"id": 452, "title": "Call of Duty: Warzone", "thumbnail": "https://www.freetogame.com/g/452/thumbnail.jpg",
              "short_description": "Battle royale.", "genre": "Shooter", "platform": "PC (Windows)", "release_date": "2020-03-10"},
             {"id": 0, "title": "broken"}]
        """.trimIndent()
        val games = FreeToGameParser.parseList(json)
        assertEquals(1, games.size)
        val g = games[0]
        assertEquals(-452, g.id)
        assertEquals(GameSource.FREE_TO_GAME, g.source)
        assertEquals("2020-03-10", g.released)
        assertEquals(listOf("action", "free-to-play"), g.genres.map { it.slug })
        assertEquals(listOf("Windows"), g.platforms)
        assertEquals(0.0, g.rating, 1e-9)
    }

    @Test
    fun genres_mapsToOurGenresAndKeepsTheOthers() {
        assertEquals(listOf("massively-multiplayer", "rpg", "free-to-play"), FreeToGameParser.genres("MMORPG").map { it.slug })
        assertEquals(listOf("strategy", "free-to-play"), FreeToGameParser.genres("Strategy").map { it.slug })
        assertEquals(listOf("card-game", "free-to-play"), FreeToGameParser.genres("Card Game").map { it.slug })
    }

    @Test
    fun platforms_readsBrowserGames() {
        assertEquals(listOf("Windows", "Browser"), FreeToGameParser.platforms("PC (Windows), Web Browser"))
        assertEquals(listOf("Browser"), FreeToGameParser.platforms("Web Browser"))
    }

    @Test
    fun parseDetails_usesTheLongDescription() {
        val g = FreeToGameParser.parseDetails(
            """{"id": 452, "title": "Warzone", "genre": "Shooter", "platform": "Windows",
                "short_description": "Short.", "description": "Long text.\r\n\r\nMore text."}"""
        )
        assertEquals(-452, g.id)
        assertEquals("Long text. More text.", g.description)
    }

    @Test(expected = IOException::class)
    fun parseDetails_throwsForUnknownGame() {
        FreeToGameParser.parseDetails("""{"status": 0, "status_message": "No game found with that id"}""")
    }
}
