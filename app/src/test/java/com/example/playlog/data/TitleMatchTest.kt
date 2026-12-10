package com.example.playlog.data

import com.example.playlog.model.Game
import com.example.playlog.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TitleMatchTest {
    private fun game(id: Int, name: String, rating: Double = 0.0, genres: List<Genre> = emptyList()) =
        Game(id, name, null, null, rating, genres)

    @Test
    fun key_ignoresStoreDifferences() {
        assertEquals(TitleMatch.key("The Witcher"), TitleMatch.key("The Witcher®: Enhanced Edition"))
        assertEquals(TitleMatch.key("The Witcher 3: Wild Hunt"), TitleMatch.key("The Witcher 3: Wild Hunt - Complete Edition"))
        assertEquals(TitleMatch.key("Heroes of Might & Magic III"), TitleMatch.key("Heroes of Might and Magic 3"))
        assertEquals(TitleMatch.key("Dragon Age™: Origins"), TitleMatch.key("Dragon Age: Origins - Ultimate Edition"))
        assertEquals(TitleMatch.key("Baldur's Gate"), TitleMatch.key("Baldurs Gate"))
        assertEquals(TitleMatch.key("Pokémon"), TitleMatch.key("Pokemon"))
        assertEquals(TitleMatch.key("Fallout: New Vegas"), TitleMatch.key("Fallout: New Vegas Ultimate Edition"))
        assertEquals(TitleMatch.key("Heroes of Might and Magic III"), TitleMatch.key("Heroes of Might and Magic® 3: Complete"))
        assertNotEquals(TitleMatch.key("Halo"), TitleMatch.key("Halo: The Master Chief Collection"))
    }

    @Test
    fun key_keepsDifferentGamesApart() {
        assertNotEquals(TitleMatch.key("Diablo"), TitleMatch.key("Diablo II"))
        assertNotEquals(TitleMatch.key("Tomb Raider"), TitleMatch.key("Tomb Raider: Anniversary"))
        assertNotEquals(TitleMatch.key("Minecraft: Java Edition"), TitleMatch.key("Minecraft: Bedrock Edition"))
    }

    @Test
    fun merge_keepsTheFirstStoreAndInterleaves() {
        val rpg = Genre("rpg", "RPG")
        val steam = listOf(game(20900, "The Witcher: Enhanced Edition Director's Cut"), game(570, "Dota 2"))
        val gog = listOf(game(1207658924, "The Witcher: Enhanced Edition", 4.4, listOf(rpg)), game(1207658930, "Heroes 3"))
        val free = listOf(game(-1, "Dota 2"), game(-2, "League of Legends"))

        val merged = TitleMatch.merge(listOf(steam, gog, free))

        assertEquals(listOf(20900, 1207658930, -2, 570), merged.map { it.id })
        // The GOG copy fills what the Steam search result lacks.
        assertEquals(4.4, merged[0].rating, 1e-9)
        assertEquals(listOf(rpg), merged[0].genres)
    }

    @Test
    fun hasQueryWord_dropsLooseMatches() {
        assertEquals(true, TitleMatch.hasQueryWord("The Witcher 3: Wild Hunt", "witcher"))
        assertEquals(true, TitleMatch.hasQueryWord("Baldurs Gate", "baldur's gate"))
        assertEquals(false, TitleMatch.hasQueryWord("Creature Kitchen", "witcher"))
        assertEquals(false, TitleMatch.hasQueryWord("Witch of Eclipse", "witcher"))
    }

    @Test
    fun rankForSearch_putsTheSameNameFirst() {
        val games = listOf(game(1, "Legends of Runeterra"), game(2, "League of Legends: Wild Rift"), game(3, "League of Legends"))
        assertEquals(listOf(3, 2, 1), TitleMatch.rankForSearch(games, "league of legends").map { it.id })
    }
}
