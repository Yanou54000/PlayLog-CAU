package com.example.playlog.data.freetogame

import com.example.playlog.data.CachedHttp
import com.example.playlog.data.CatalogRepository
import com.example.playlog.data.TitleMatch
import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres

/**
 * Catalog of FreeToGame: free-to-play PC and browser games, many of which are not on Steam (League of
 * Legends, Valorant, Fortnite). Its API needs no key. It has no search, so the search reads the whole list
 * of about 400 games once and filters it on the phone.
 */
class FreeToGameCatalogRepository : CatalogRepository {
    private val http = CachedHttp("FreeToGame")

    private suspend fun all(): List<Game> = FreeToGameParser.parseList(http.get("${API}games", "sort-by" to "popularity"))

    override suspend fun popular(page: Int): List<Game> = all().drop((page - 1) * PAGE_SIZE).take(PAGE_SIZE)

    override suspend fun search(query: String, page: Int): List<Game> {
        val key = TitleMatch.key(query)
        if (page > 1 || key.isEmpty()) return emptyList()
        return all().filter { TitleMatch.key(it.name).contains(key) }.take(PAGE_SIZE)
    }

    override suspend fun gameDetails(id: Int): Game =
        FreeToGameParser.parseDetails(http.get("${API}game", "id" to -id))

    override suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int): List<Game> {
        val byId = linkedMapOf<Int, Game>()
        for (slug in genreSlugs.distinct()) {
            val genre = Genre(slug, Genres.nameOf(slug))
            val games = when (slug) {
                // Every FreeToGame game is free to play.
                "free-to-play" -> all().map { it.copy(genres = (listOf(genre) + it.genres).distinct()) }
                else -> FreeToGameParser.parseList(
                    http.get("${API}games", "category" to (CATEGORIES[slug] ?: continue), "sort-by" to "popularity"),
                    genre
                )
            }
            for (game in games) {
                val known = byId[game.id]
                byId[game.id] = if (known == null) game else known.copy(genres = (known.genres + game.genres).distinct())
            }
        }
        return byId.values.take(pageSize)
    }

    private companion object {
        const val API = "https://www.freetogame.com/api/"
        const val PAGE_SIZE = 20

        /** FreeToGame category for each of our genres that has one. */
        val CATEGORIES = mapOf(
            "action" to "action",
            "rpg" to "action-rpg",
            "strategy" to "strategy",
            "racing" to "racing",
            "sports" to "sports",
            "massively-multiplayer" to "mmo"
        )
    }
}
