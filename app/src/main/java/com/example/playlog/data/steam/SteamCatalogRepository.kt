package com.example.playlog.data.steam

import com.example.playlog.data.CachedHttp
import com.example.playlog.data.CatalogRepository
import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import kotlinx.coroutines.CancellationException

class SteamCatalogRepository : CatalogRepository {
    private val http = CachedHttp("Steam")

    override suspend fun popular(page: Int): List<Game> =
        SteamParser.parseSteamSpyList(http.get(STEAMSPY, "request" to "top100in2weeks"))
            .drop((page - 1) * PAGE_SIZE)
            .take(PAGE_SIZE)

    override suspend fun search(query: String, page: Int): List<Game> {
        if (page > 1) return emptyList()
        return SteamParser.parseSearch(http.get("${STORE}storesearch/", "term" to query, "l" to "english", "cc" to "US"))
    }

    override suspend fun gameDetails(id: Int): Game {
        val details = http.get("${STORE}appdetails", "appids" to id, "l" to "english", "cc" to "US")
        val rating = try {
            SteamParser.parseSteamSpyRating(http.get(STEAMSPY, "request" to "appdetails", "appid" to id))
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
            for (game in SteamParser.parseSteamSpyList(http.get(STEAMSPY, "request" to "genre", "genre" to genre.name), genre)) {
                val known = byId[game.id]
                byId[game.id] = if (known == null) game else known.copy(genres = (known.genres + genre).distinct())
            }
        }
        return byId.values.take(pageSize)
    }

    private companion object {
        const val STORE = "https://store.steampowered.com/api/"
        const val STEAMSPY = "https://steamspy.com/api.php"
        const val PAGE_SIZE = 20
    }
}
