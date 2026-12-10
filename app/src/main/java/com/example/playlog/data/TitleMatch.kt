package com.example.playlog.data

import com.example.playlog.model.Game
import java.text.Normalizer
import java.util.Locale

/** Compares game names across stores, so the same game sold on Steam and GOG is shown once. */
object TitleMatch {
    private val EDITION = Regex(
        """\b(game of the year|goty|enhanced|definitive|ultimate|complete|deluxe|digital deluxe|gold|standard|special|""" +
            """collector'?s|anniversary|premium)\s+edition\b|\bedition\b|\bdirector'?s cut\b|\bgoty\b"""
    )
    /** Edition word at the end of a name, after a colon or a dash: "Heroes of Might and Magic 3: Complete". */
    private val TRAILING_EDITION = Regex("""\s*[:\-–—]\s*(complete|gold|deluxe|definitive|ultimate|goty)\s*$""")
    private val ROMAN = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10")

    /**
     * Builds the key two stores share for the same game. Case, accents, ™ ® ©, punctuation, edition words
     * ("Enhanced Edition", "GOTY", "Director's Cut", a final ": Complete") and Roman numerals do not count, so
     * "The Witcher®: Enhanced Edition" and "The Witcher" have the same key.
     *
     * @param name name of the game
     * @return the key, only lowercase letters and digits
     */
    fun key(name: String): String {
        val plain = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace(Regex("""\p{M}+"""), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("""[™®©]"""), "")
            .replace("&", " and ")
            .replace(EDITION, " ")
            .replace(TRAILING_EDITION, "")
        return plain.split(Regex("""[^a-z0-9']+"""))
            .map { it.replace("'", "") }
            .filter { it.isNotEmpty() }
            .joinToString("") { ROMAN[it] ?: it }
    }

    /**
     * Merges the answers of several stores. A game whose key was already given by an earlier store is left
     * out, and its genres and rating fill the gaps of the game that was kept. The stores are then
     * interleaved, so every store shows near the top.
     *
     * @param lists one list per store, the preferred store first
     * @return each game once
     */
    fun merge(lists: List<List<Game>>): List<Game> {
        val kept = linkedMapOf<String, Game>()
        val keysOf = lists.map { list ->
            list.mapNotNull { game ->
                val key = key(game.name).ifEmpty { "#${game.id}" }
                val known = kept[key]
                if (known == null) {
                    kept[key] = game
                    key
                } else {
                    kept[key] = fill(known, game)
                    null
                }
            }
        }
        val out = mutableListOf<Game>()
        val longest = keysOf.maxOfOrNull { it.size } ?: 0
        for (i in 0 until longest) for (keys in keysOf) keys.getOrNull(i)?.let { out += kept.getValue(it) }
        return out
    }

    /**
     * Tells if a name has one of the words of a search, to drop the loose matches some stores return.
     *
     * @param name name of the game
     * @param query text typed by the user
     * @return true if the name has the whole query or one of its words of 3 letters or more
     */
    fun hasQueryWord(name: String, query: String): Boolean {
        val k = key(name)
        val words = query.split(Regex("""\s+""")).map(::key).filter { it.length >= 3 } + key(query)
        return words.any { it.isNotEmpty() && k.contains(it) }
    }

    /**
     * Orders games by how well their name matches a search: same name first, then names that start with
     * it, then names that have it inside. The order of the stores is kept inside each group.
     *
     * @param games the games found
     * @param query text typed by the user
     * @return the games, best matches first
     */
    fun rankForSearch(games: List<Game>, query: String): List<Game> {
        val q = key(query)
        if (q.isEmpty()) return games
        return games.sortedBy { game ->
            val k = key(game.name)
            when {
                k == q -> 0
                k.startsWith(q) -> 1
                k.contains(q) -> 2
                else -> 3
            }
        }
    }

    private fun fill(kept: Game, other: Game) = kept.copy(
        imageUrl = kept.imageUrl ?: other.imageUrl,
        released = kept.released ?: other.released,
        rating = if (kept.rating > 0) kept.rating else other.rating,
        genres = (kept.genres + other.genres).distinct(),
        platforms = kept.platforms.ifEmpty { other.platforms },
        description = kept.description.ifBlank { other.description }
    )
}
