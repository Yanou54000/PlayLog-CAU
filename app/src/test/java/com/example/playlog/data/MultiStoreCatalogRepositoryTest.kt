package com.example.playlog.data

import com.example.playlog.model.Game
import com.example.playlog.model.GameSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class MultiStoreCatalogRepositoryTest {
    private class FakeStore(private val games: List<Game>, private val fails: Boolean = false) : CatalogRepository {
        var detailsAsked = mutableListOf<Int>()
        private fun answer() = if (fails) throw IOException("down") else games
        override suspend fun popular(page: Int) = answer()
        override suspend fun search(query: String, page: Int) = answer()
        override suspend fun gameDetails(id: Int): Game {
            detailsAsked += id
            return games.first { it.id == id }
        }
        override suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int) = answer()
    }

    private fun game(id: Int, name: String) = Game(id, name, null, null, 0.0, emptyList())

    private val steam = FakeStore(listOf(game(292030, "The Witcher 3: Wild Hunt"), game(1, "Steam Only")))
    private val gog = FakeStore(listOf(game(1207664643, "The Witcher 3: Wild Hunt"), game(1207658924, "The Witcher")))
    private val free = FakeStore(listOf(game(-5, "The Witcher Online")))

    @Test
    fun search_mergesStoresWithoutDuplicates() = runBlocking {
        val catalog = MultiStoreCatalogRepository(
            listOf(GameSource.STEAM to steam, GameSource.GOG to gog, GameSource.FREE_TO_GAME to free)
        )
        val ids = catalog.search("the witcher").map { it.id }
        assertEquals(listOf(1207658924, 292030, -5, 1), ids)
    }

    @Test
    fun gameDetails_asksTheStoreOfTheId() = runBlocking {
        val catalog = MultiStoreCatalogRepository(
            listOf(GameSource.STEAM to steam, GameSource.GOG to gog, GameSource.FREE_TO_GAME to free)
        )
        catalog.gameDetails(1207658924)
        catalog.gameDetails(-5)
        assertEquals(listOf(1207658924), gog.detailsAsked)
        assertEquals(listOf(-5), free.detailsAsked)
        assertEquals(emptyList<Int>(), steam.detailsAsked)
    }

    @Test
    fun popular_skipsAStoreThatFails() = runBlocking {
        val catalog = MultiStoreCatalogRepository(listOf(GameSource.STEAM to FakeStore(emptyList(), fails = true), GameSource.GOG to gog))
        assertEquals(2, catalog.popular().size)
    }

    @Test(expected = IOException::class)
    fun popular_failsWhenEveryStoreFails() {
        runBlocking {
            MultiStoreCatalogRepository(listOf(GameSource.STEAM to FakeStore(emptyList(), fails = true))).popular()
        }
    }
}
