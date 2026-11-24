package com.example.playlog.data.steam

import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import org.json.JSONObject
import java.io.IOException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

object SteamParser {
    /**
     * Builds the address of the Steam header image of a game (460x215).
     *
     * @param appId Steam id of the game
     * @return the image URL
     */
    fun headerImage(appId: Int) = "https://cdn.akamai.steamstatic.com/steam/apps/$appId/header.jpg"

    /**
     * Turns a genre name into the slug saved in Firestore, for example "Massively Multiplayer" becomes
     * "massively-multiplayer".
     *
     * @param genreName name of the genre
     * @return the slug
     */
    fun slug(genreName: String) = genreName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /**
     * Turns Steam reviews into a rating out of 5.
     *
     * @param positive number of positive reviews
     * @param negative number of negative reviews
     * @return 5 times the share of positive reviews, or 0 without reviews
     */
    fun rating(positive: Int, negative: Int): Double {
        val total = positive + negative
        return if (total <= 0) 0.0 else 5.0 * positive / total
    }

    /**
     * Reads a SteamSpy list: the top 100 or the games of a genre.
     *
     * @param json body of the answer
     * @param genre the genre that was asked for, since SteamSpy lists have no genres
     * @return the games, most reviewed first
     */
    fun parseSteamSpyList(json: String, genre: Genre? = null): List<Game> {
        val root = JSONObject(json)
        return root.keys().asSequence()
            .mapNotNull { root.optJSONObject(it) }
            .filter { it.optInt("appid") > 0 && !it.optString("name").isNullOrBlank() }
            .sortedByDescending { it.optInt("positive") }
            .map { o ->
                val id = o.optInt("appid")
                Game(
                    id = id,
                    name = o.optString("name"),
                    imageUrl = headerImage(id),
                    released = null,
                    rating = rating(o.optInt("positive"), o.optInt("negative")),
                    genres = listOfNotNull(genre)
                )
            }
            .toList()
    }

    /**
     * Reads a Steam store search. Bundles and soundtracks are left out. The rating stays 0 because the search
     * only has a Metacritic score.
     *
     * @param json body of the answer
     * @return the games found
     */
    fun parseSearch(json: String): List<Game> {
        val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
        return (0 until items.length())
            .mapNotNull { items.optJSONObject(it) }
            .filter { it.optString("type") == "app" && it.optInt("id") > 0 && !isSoundtrack(it.optString("name")) }
            .map { o ->
                val id = o.optInt("id")
                Game(
                    id = id,
                    name = o.optString("name"),
                    imageUrl = headerImage(id),
                    released = null,
                    rating = 0.0,
                    genres = emptyList()
                )
            }
    }

    /**
     * Tells if a Steam app is a soundtrack, from its name.
     *
     * @param name name of the app
     * @return true if the name has "soundtrack" or "OST" in it
     */
    private fun isSoundtrack(name: String) = Regex("""\b(soundtrack|ost)\b""", RegexOption.IGNORE_CASE).containsMatchIn(name)

    /**
     * Reads the Steam details of a game. Throws an IOException if Steam says the game does not exist.
     *
     * @param json body of the answer
     * @param appId Steam id of the game
     * @param rating rating out of 5 from SteamSpy
     * @return the full game
     */
    fun parseDetails(json: String, appId: Int, rating: Double): Game {
        val entry = JSONObject(json).optJSONObject(appId.toString())
        val data = entry?.optJSONObject("data")
        if (entry == null || !entry.optBoolean("success") || data == null) throw IOException("Game not found on Steam")
        val genres = data.optJSONArray("genres")
        val platforms = data.optJSONObject("platforms")
        return Game(
            id = appId,
            name = data.optString("name"),
            imageUrl = data.optString("header_image").ifBlank { headerImage(appId) },
            released = isoDate(data.optJSONObject("release_date")?.optString("date")),
            rating = rating,
            genres = if (genres == null) emptyList() else (0 until genres.length())
                .mapNotNull { genres.optJSONObject(it)?.optString("description")?.ifBlank { null } }
                .map { Genre(slug(it), it) },
            platforms = listOfNotNull(
                "Windows".takeIf { platforms?.optBoolean("windows") == true },
                "macOS".takeIf { platforms?.optBoolean("mac") == true },
                "Linux".takeIf { platforms?.optBoolean("linux") == true }
            ),
            description = plainText(data.optString("short_description"))
        )
    }

    /**
     * Reads the rating of a game from the SteamSpy details.
     *
     * @param json body of the answer
     * @return the rating out of 5
     */
    fun parseSteamSpyRating(json: String): Double {
        val o = JSONObject(json)
        return rating(o.optInt("positive"), o.optInt("negative"))
    }

    /**
     * Turns a Steam release date such as "24 Feb, 2022" or "Feb 24, 2022" into "2022-02-24".
     *
     * @param steamDate date written by Steam
     * @return the date, or null for "Coming soon" and other texts
     */
    fun isoDate(steamDate: String?): String? {
        if (steamDate.isNullOrBlank()) return null
        val out = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        for (pattern in listOf("d MMM, yyyy", "MMM d, yyyy")) {
            val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
            try {
                return out.format(parser.parse(steamDate.trim()) ?: continue)
            } catch (_: ParseException) {
            }
        }
        return null
    }

    /**
     * Removes the HTML tags and entities Steam puts in descriptions.
     *
     * @param html text with HTML
     * @return plain text
     */
    fun plainText(html: String): String =
        html.replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .trim()
}
