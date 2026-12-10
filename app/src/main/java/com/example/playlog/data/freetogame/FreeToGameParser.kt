package com.example.playlog.data.freetogame

import com.example.playlog.data.gog.GogParser
import com.example.playlog.data.steam.SteamParser
import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

object FreeToGameParser {
    private val FREE_TO_PLAY = Genres.ALL.first { it.slug == "free-to-play" }

    /** FreeToGame genres that are one or more of our genres. */
    private val KNOWN = mapOf(
        "mmorpg" to listOf("massively-multiplayer", "rpg"),
        "mmo" to listOf("massively-multiplayer"),
        "mmoarpg" to listOf("massively-multiplayer", "action", "rpg"),
        "arpg" to listOf("action", "rpg"),
        "action-rpg" to listOf("action", "rpg"),
        "action-game" to listOf("action"),
        "shooter" to listOf("action"),
        "battle-royale" to listOf("action"),
        "fighting" to listOf("action"),
        "moba" to listOf("strategy")
    )

    /**
     * Turns a FreeToGame id into the id of the catalog. FreeToGame ids are small and would clash with
     * Steam ids, so they are stored negative.
     *
     * @param freeToGameId id on FreeToGame
     * @return the catalog id
     */
    fun catalogId(freeToGameId: Int) = -freeToGameId

    /**
     * Turns the genre of a FreeToGame game into our genres. Every game gets Free To Play, and the genre
     * itself is kept when it is not one of ours, so "Card Game" stays.
     *
     * @param name genre written by FreeToGame, such as "MMORPG"
     * @return the genres
     */
    fun genres(name: String): List<Genre> {
        val slug = SteamParser.slug(name)
        val own = Genres.ALL.find { it.slug == slug }
        val mapped = KNOWN[slug].orEmpty().map { s -> Genres.ALL.first { it.slug == s } }
        val extra = if (own == null && mapped.isEmpty() && slug.isNotEmpty()) listOf(Genre(slug, name.trim())) else emptyList()
        return (listOfNotNull(own) + mapped + extra + FREE_TO_PLAY).distinct()
    }

    /**
     * Reads a FreeToGame list of games.
     *
     * @param json body of the answer
     * @param genre the genre that was asked for, added to every game
     * @return the games, in the order of FreeToGame
     */
    fun parseList(json: String, genre: Genre? = null): List<Game> {
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optInt("id")
            val name = o.optString("title").trim()
            if (id <= 0 || name.isBlank()) null else game(o, id, name, genre)
        }
    }

    /**
     * Reads the FreeToGame details of a game. Throws an IOException if FreeToGame does not know it.
     *
     * @param json body of the answer
     * @return the full game
     */
    fun parseDetails(json: String): Game {
        val o = JSONObject(json)
        val id = o.optInt("id")
        val name = o.optString("title").trim()
        if (id <= 0 || name.isBlank()) throw IOException("Game not found on FreeToGame")
        return game(o, id, name, null).copy(
            description = GogParser.summary(o.optString("description").ifBlank { o.optString("short_description") })
        )
    }

    private fun game(o: JSONObject, id: Int, name: String, genre: Genre?) = Game(
        id = catalogId(id),
        name = name,
        imageUrl = o.optString("thumbnail").ifBlank { null },
        released = GogParser.isoDate(o.optString("release_date")),
        // FreeToGame has no user score.
        rating = 0.0,
        genres = (listOfNotNull(genre) + genres(o.optString("genre"))).distinct(),
        platforms = platforms(o.optString("platform")),
        description = o.optString("short_description").trim()
    )

    /**
     * Reads the platforms of a game, such as "PC (Windows), Web Browser".
     *
     * @param platform platforms written by FreeToGame
     * @return Windows and/or Browser
     */
    fun platforms(platform: String): List<String> = listOfNotNull(
        "Windows".takeIf { platform.contains("windows", ignoreCase = true) },
        "Browser".takeIf { platform.contains("browser", ignoreCase = true) }
    )
}
