package com.example.playlog.data

import com.example.playlog.model.Game
import com.example.playlog.model.GameSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Catalog that asks several stores at once and shows each game once. When a game is sold in more than one
 * store, the first store of the list wins, since reviews and libraries already saved use its id. A store that
 * fails is skipped; the call only fails when every store fails.
 *
 * @param stores one catalog per store, the preferred store first
 */
class MultiStoreCatalogRepository(private val stores: List<Pair<GameSource, CatalogRepository>>) : CatalogRepository {

    override suspend fun popular(page: Int): List<Game> =
        TitleMatch.merge(askAll { it.popular(page) }).take(PAGE_SIZE)

    override suspend fun search(query: String, page: Int): List<Game> =
        TitleMatch.rankForSearch(TitleMatch.merge(askAll { it.search(query, page) }), query)

    override suspend fun gameDetails(id: Int): Game {
        val source = GameSource.of(id)
        val store = stores.firstOrNull { it.first == source }?.second
            ?: throw IllegalArgumentException("No catalog for ${source.label} games")
        return store.gameDetails(id)
    }

    override suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int): List<Game> =
        TitleMatch.merge(askAll { it.gamesByGenres(genreSlugs, pageSize) }).take(pageSize)

    /**
     * Asks every store in parallel.
     *
     * @param request what to ask one store
     * @return one answer per store, in the order of the stores, empty for a store that failed
     */
    private suspend fun askAll(request: suspend (CatalogRepository) -> List<Game>): List<List<Game>> {
        val answers = coroutineScope {
            stores.map { (_, store) ->
                async {
                    try {
                        Result.success(request(store))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        if (answers.isNotEmpty() && answers.all { it.isFailure }) throw answers.first().exceptionOrNull()!!
        return answers.map { it.getOrDefault(emptyList()) }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
