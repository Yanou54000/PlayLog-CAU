package com.example.playlog.recommendation

import com.example.playlog.model.Game
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.Recommendation
import kotlin.math.sqrt

object Recommender {
    private const val GENRE_WEIGHT = 0.8
    private const val RATING_WEIGHT = 0.2
    private const val FAVORITE_GENRE_BONUS = 1.5

    /**
     * Gives a score to each genre from the library. A rated game adds its rating minus 3 to each of its
     * genres, so 5 stars is +2 and 1 star is -2. A game without rating adds 1 if Completed or Playing, 0.5 if
     * Want to Play. Each favourite genre adds 1.5.
     *
     * @param entries games of the library
     * @param favoriteGenres favourite genre slugs of the profile
     * @return the score of each genre slug
     */
    fun tasteProfile(entries: List<LibraryEntry>, favoriteGenres: List<String>): Map<String, Double> {
        val profile = mutableMapOf<String, Double>()
        for (entry in entries) {
            val weight = entryWeight(entry)
            for (slug in entry.genres.distinct()) {
                profile[slug] = (profile[slug] ?: 0.0) + weight
            }
        }
        for (slug in favoriteGenres.distinct()) {
            profile[slug] = (profile[slug] ?: 0.0) + FAVORITE_GENRE_BONUS
        }
        return profile
    }

    /**
     * Gives the weight of one library game: its rating when it has one, its status otherwise.
     *
     * @param entry the library game
     * @return the weight, between -2 and 2
     */
    private fun entryWeight(entry: LibraryEntry): Double =
        if (entry.rating in 1..5) {
            (entry.rating - 3).toDouble()
        } else {
            when (entry.status) {
                GameStatus.COMPLETED -> 1.0
                GameStatus.PLAYING -> 1.0
                GameStatus.WANT_TO_PLAY -> 0.5
            }
        }

    /**
     * Picks the genres the user likes most. Only positive scores count, ties are sorted by slug.
     *
     * @param profile score of each genre
     * @param count how many genres to keep
     * @return the best genre slugs, best first
     */
    fun topGenres(profile: Map<String, Double>, count: Int = 3): List<String> =
        profile.entries
            .filter { it.value > 0 }
            .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(count)
            .map { it.key }

    /**
     * Scores the candidate games and keeps the best ones. Score = 0.8 x cosine(profile, genres of the game) +
     * 0.2 x (rating / 5).
     *
     * @param profile score of each genre
     * @param candidates games to rank
     * @param excludedIds ids of games already in the library
     * @param limit how many games to keep
     * @return the recommendations, best first, each game once
     */
    fun rank(
        profile: Map<String, Double>,
        candidates: List<Game>,
        excludedIds: Set<Int>,
        limit: Int = 10
    ): List<Recommendation> =
        candidates
            .filter { it.id !in excludedIds }
            .distinctBy { it.id }
            .map { game -> Recommendation(game, score(profile, game), reason(profile, game)) }
            .sortedWith(compareByDescending<Recommendation> { it.score }.thenBy { it.game.name })
            .take(limit)

    /**
     * Computes the score of one game, see rank.
     *
     * @param profile score of each genre
     * @param game the game
     * @return the score
     */
    private fun score(profile: Map<String, Double>, game: Game): Double {
        val rating = (game.rating / 5.0).coerceIn(0.0, 1.0)
        val genres = game.genres.map { it.slug }.toSet()
        return GENRE_WEIGHT * cosine(profile, genres) + RATING_WEIGHT * rating
    }

    /**
     * Cosine similarity between the taste profile and the genres of a game, where each genre of the game
     * counts as 1.
     *
     * @param profile score of each genre
     * @param genres genre slugs of the game
     * @return a value between -1 and 1, or 0 if one side is empty
     */
    internal fun cosine(profile: Map<String, Double>, genres: Set<String>): Double {
        val profileLength = sqrt(profile.values.sumOf { it * it })
        val genreLength = sqrt(genres.size.toDouble())
        if (profileLength == 0.0 || genreLength == 0.0) return 0.0
        val dot = genres.sumOf { profile[it] ?: 0.0 }
        return dot / (profileLength * genreLength)
    }

    /**
     * Writes the line shown under a recommendation.
     *
     * @param profile score of each genre
     * @param game the game
     * @return "Because you like <genre>", or "Popular right now" when no genre of the game is liked
     */
    private fun reason(profile: Map<String, Double>, game: Game): String {
        val best = game.genres
            .filter { (profile[it.slug] ?: 0.0) > 0 }
            .maxByOrNull { profile[it.slug] ?: 0.0 }
        return if (best == null) "Popular right now" else "Because you like ${best.name}"
    }
}
