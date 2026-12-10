package com.example.playlog.data.gog

import com.example.playlog.data.steam.SteamParser
import com.example.playlog.model.Game
import com.example.playlog.model.GameSource
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

object GogParser {
    /** GOG genre slugs that have another name in our genres. */
    private val ALIASES = mapOf("role-playing" to "rpg")

    /**
     * Turns a GOG genre or tag into one of our genres when it is one of them, so "Role-playing" becomes RPG.
     *
     * @param name name written by GOG
     * @return our genre, or a new genre with the slug of the name
     */
    fun genre(name: String): Genre {
        val slug = SteamParser.slug(name).let { ALIASES[it] ?: it }
        return Genres.ALL.find { it.slug == slug } ?: Genre(slug, name.trim())
    }

    /**
     * Reads a GOG catalog page: trending games, a search or the games of a genre. The rating comes from
     * GOG reviews, given out of 50.
     *
     * @param json body of the answer
     * @param genre the genre that was asked for, added to every game
     * @return the games, in the order of GOG
     */
    fun parseCatalog(json: String, genre: Genre? = null): List<Game> {
        val products = JSONObject(json).optJSONArray("products") ?: return emptyList()
        return objects(products).mapNotNull { o ->
            val id = o.optString("id").toIntOrNull()?.takeIf { it >= GameSource.GOG_FIRST_ID }
            val name = o.optString("title")
            if (id == null || name.isBlank()) return@mapNotNull null
            val genres = objects(o.optJSONArray("genres")).mapNotNull { it.optString("name").ifBlank { null } }.map(::genre)
            // Only the tags that are one of our genres, such as Indie, so other tags do not flood the genres.
            val tags = objects(o.optJSONArray("tags")).mapNotNull { it.optString("name").ifBlank { null } }
                .map(::genre).filter { it in Genres.ALL }
            Game(
                id = id,
                name = name,
                imageUrl = o.optString("coverHorizontal").ifBlank { null },
                released = isoDate(o.optString("releaseDate")),
                rating = o.optInt("reviewsRating") / 10.0,
                genres = (listOfNotNull(genre) + genres + tags).distinct(),
                platforms = platforms(strings(o.optJSONArray("operatingSystems")))
            )
        }
    }

    /**
     * Reads the GOG details of a game. Throws an IOException if the answer is not a game.
     *
     * @param json body of the answer of api.gog.com/v2/games
     * @param id GOG id of the game
     * @param rating rating out of 5 from GOG reviews
     * @return the full game
     */
    fun parseDetails(json: String, id: Int, rating: Double): Game {
        val root = JSONObject(json)
        val embedded = root.optJSONObject("_embedded")
        val product = embedded?.optJSONObject("product")
        val name = product?.optString("title").orEmpty()
        if (product == null || name.isBlank()) throw IOException("Game not found on GOG")
        val image = product.optJSONObject("_links")?.optJSONObject("image")?.optString("href").orEmpty()
        return Game(
            id = id,
            name = name,
            // The image address is a template: without the "_{formatter}" part it is the full-size cover.
            imageUrl = image.replace("_{formatter}", "").ifBlank { null },
            released = isoDate(product.optString("globalReleaseDate")),
            rating = rating,
            genres = objects(embedded.optJSONArray("tags")).mapNotNull { it.optString("name").ifBlank { null } }
                .map(::genre).distinct(),
            platforms = platforms(
                objects(embedded.optJSONArray("supportedOperatingSystems"))
                    .mapNotNull { it.optJSONObject("operatingSystem")?.optString("name") }
            ),
            description = summary(root.optString("description"))
        )
    }

    /**
     * Reads the average rating of a game from GOG reviews.
     *
     * @param json body of the answer of reviews.gog.com
     * @return the rating out of 5, or 0 without reviews
     */
    fun parseRating(json: String): Double {
        val o = JSONObject(json)
        return if (o.optInt("count") <= 0) 0.0 else o.optDouble("value", 0.0).coerceIn(0.0, 5.0)
    }

    /**
     * Turns a GOG date such as "2015.05.19" or "2015-05-19T01:00:00+02:00" into "2015-05-19".
     *
     * @param gogDate date written by GOG
     * @return the date, or null if it is missing
     */
    fun isoDate(gogDate: String?): String? {
        val match = Regex("""^(\d{4})[.-](\d{2})[.-](\d{2})""").find(gogDate?.trim().orEmpty()) ?: return null
        val (y, m, d) = match.destructured
        return "$y-$m-$d"
    }

    /**
     * Turns a long HTML description into plain text of a few sentences. Short lines that are not sentences,
     * such as headings and bullet lists ("- Awakening Expansion Pack"), are left out.
     *
     * @param html description with HTML
     * @param max maximum number of characters
     * @return the start of the text, cut after a sentence when it is too long
     */
    fun summary(html: String, max: Int = 600): String {
        val lines = SteamParser.plainText(html.replace(BLOCK_END, "\n"))
            .lines()
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotEmpty() }
        val sentences = lines.filter { it.length >= MIN_PROSE_LINE || it.last() in ".!?…\"'”" }
        val text = sentences.ifEmpty { lines }.joinToString(" ")
        if (text.length <= max) return text
        val cut = text.substring(0, max)
        val end = cut.lastIndexOf(". ")
        return if (end > max / 3) cut.substring(0, end + 1) else cut.trimEnd() + "…"
    }

    private val BLOCK_END = Regex("""<br\s*/?>|</p>|<li[^>]*>|</li>|</h\d>|</div>""", RegexOption.IGNORE_CASE)
    private const val MIN_PROSE_LINE = 80

    private fun platforms(systems: List<String>) = listOfNotNull(
        "Windows".takeIf { "windows" in systems },
        "macOS".takeIf { "osx" in systems || "mac" in systems },
        "Linux".takeIf { "linux" in systems }
    )

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }

    private fun strings(array: JSONArray?): List<String> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optString(it).ifBlank { null } }
}
