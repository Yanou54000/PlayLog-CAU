package com.example.playlog.data.steam

import com.example.playlog.data.CatalogRepository
import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class SteamCatalogRepository : CatalogRepository {
    private val cache = ConcurrentHashMap<String, String>()

    override suspend fun popular(page: Int): List<Game> =
        SteamParser.parseSteamSpyList(get(STEAMSPY, "request" to "top100in2weeks"))
            .drop((page - 1) * PAGE_SIZE)
            .take(PAGE_SIZE)

    override suspend fun search(query: String, page: Int): List<Game> {
        if (page > 1) return emptyList()
        return SteamParser.parseSearch(get("${STORE}storesearch/", "term" to query, "l" to "english", "cc" to "US"))
    }

    override suspend fun gameDetails(id: Int): Game {
        val details = get("${STORE}appdetails", "appids" to id, "l" to "english", "cc" to "US")
        val rating = try {
            SteamParser.parseSteamSpyRating(get(STEAMSPY, "request" to "appdetails", "appid" to id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            0.0
        }
        return SteamParser.parseDetails(details, id, rating)
    }

    override suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int): List<Game> {
        val byId = linkedMapOf<Int, Game>()
        for (slug in genreSlugs.distinct()) {
            val genre = Genre(slug, Genres.nameOf(slug))
            for (game in SteamParser.parseSteamSpyList(get(STEAMSPY, "request" to "genre", "genre" to genre.name), genre)) {
                val known = byId[game.id]
                byId[game.id] = if (known == null) game else known.copy(genres = (known.genres + genre).distinct())
            }
        }
        return byId.values.take(pageSize)
    }

    /**
     * Sends a GET request on a background thread. Answers are kept in memory while the app runs, so
     * the same request is only sent once. Throws an IOException if the answer is not HTTP 200.
     *
     * @param url address of the API
     * @param params query parameters, encoded for the URL
     * @return the body of the answer
     */
    private suspend fun get(url: String, vararg params: Pair<String, Any>): String = withContext(Dispatchers.IO) {
        val query = params.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v.toString(), "UTF-8") }
        val address = "$url?$query"
        cache[address]?.let { return@withContext it }
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "PlayLog")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("Steam request failed (HTTP $code)")
            connection.inputStream.bufferedReader().use { it.readText() }.also { cache[address] = it }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val STORE = "https://store.steampowered.com/api/"
        const val STEAMSPY = "https://steamspy.com/api.php"
        const val PAGE_SIZE = 20
        const val TIMEOUT_MS = 10_000
    }
}
