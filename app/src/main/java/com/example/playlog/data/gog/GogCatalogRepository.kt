package com.example.playlog.data.gog

import com.example.playlog.data.CachedHttp
import com.example.playlog.data.CatalogRepository
import com.example.playlog.data.TitleMatch
import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import com.example.playlog.model.Genres
import kotlinx.coroutines.CancellationException

/** Catalog of the GOG store. Its public catalog and product APIs need no key. */
class GogCatalogRepository : CatalogRepository {
    private val http = CachedHttp("GOG")

    override suspend fun popular(page: Int): List<Game> =
        GogParser.parseCatalog(catalog(page, PAGE_SIZE, "order" to "desc:trending"))

    override suspend fun search(query: String, page: Int): List<Game> {
        if (query.isBlank()) return emptyList()
        // GOG also returns names that only look alike ("Creature Kitchen" for "witcher"), so those are dropped.
        return GogParser.parseCatalog(catalog(page, PAGE_SIZE, "query" to "like:${query.trim()}", "order" to "desc:score"))
            .filter { TitleMatch.hasQueryWord(it.name, query) }
    }

    override suspend fun gameDetails(id: Int): Game {
        val details = http.get("https://api.gog.com/v2/games/$id", "locale" to "en-US")
        val rating = try {
            GogParser.parseRating(
                http.get("https://reviews.gog.com/v1/products/$id/averageRating", "reviewer" to "verified_owner")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            0.0
        }
        return GogParser.parseDetails(details, id, rating)
    }

    override suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int): List<Game> {
        val byId = linkedMapOf<Int, Game>()
        for (slug in genreSlugs.distinct()) {
            val filter = FILTERS[slug] ?: continue
            val genre = Genre(slug, Genres.nameOf(slug))
            for (game in GogParser.parseCatalog(catalog(1, pageSize, filter, "order" to "desc:trending"), genre)) {
                val known = byId[game.id]
                byId[game.id] = if (known == null) game else known.copy(genres = (known.genres + game.genres).distinct())
            }
        }
        return byId.values.take(pageSize)
    }

    private suspend fun catalog(page: Int, limit: Int, vararg params: Pair<String, Any>): String =
        http.get(
            "https://catalog.gog.com/v1/catalog",
            *params,
            "productType" to "in:game",
            "limit" to limit,
            "page" to page,
            "locale" to "en-US",
            "countryCode" to "US"
        )

    private companion object {
        const val PAGE_SIZE = 20

        /** Catalog filter for each of our genres. GOG has no massively multiplayer games. */
        val FILTERS = mapOf(
            "action" to ("genres" to "in:action"),
            "adventure" to ("genres" to "in:adventure"),
            "rpg" to ("genres" to "in:rpg"),
            "strategy" to ("genres" to "in:strategy"),
            "simulation" to ("genres" to "in:simulation"),
            "racing" to ("genres" to "in:racing"),
            "sports" to ("genres" to "in:sports"),
            "indie" to ("tags" to "in:indie"),
            "casual" to ("tags" to "in:casual"),
            "free-to-play" to ("price" to "between:0,0")
        )
    }
}
