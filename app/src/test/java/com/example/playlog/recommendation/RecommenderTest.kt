package com.example.playlog.recommendation

import com.example.playlog.model.Game
import com.example.playlog.model.GameStatus
import com.example.playlog.model.Genre
import com.example.playlog.model.LibraryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommenderTest {
    private val action = Genre("action", "Action")
    private val puzzle = Genre("puzzle", "Puzzle")
    private val rpg = Genre("role-playing-games-rpg", "RPG")
    private val indie = Genre("indie", "Indie")

    private fun entry(
        id: Int,
        genres: List<String>,
        status: GameStatus = GameStatus.COMPLETED,
        rating: Int = 0
    ) = LibraryEntry(id, "Game $id", null, genres, status, rating, updatedAt = 0L)

    private fun game(id: Int, genres: List<Genre>, rating: Double = 4.0, name: String = "Game $id") =
        Game(id, name, null, null, rating, genres)

    private val eps = 1e-9

    @Test
    fun rating_weight_is_rating_minus_three() {
        val expected = mapOf(1 to -2.0, 2 to -1.0, 3 to 0.0, 4 to 1.0, 5 to 2.0)
        for ((stars, weight) in expected) {
            val profile = Recommender.tasteProfile(listOf(entry(1, listOf("action"), rating = stars)), emptyList())
            assertEquals("rating $stars", weight, profile.getValue("action"), eps)
        }
    }

    @Test
    fun rating_overrides_status() {
        val profile = Recommender.tasteProfile(
            listOf(entry(1, listOf("action"), GameStatus.WANT_TO_PLAY, rating = 1)),
            emptyList()
        )
        assertEquals(-2.0, profile.getValue("action"), eps)
    }

    @Test
    fun unrated_entries_use_status_weight() {
        val completed = Recommender.tasteProfile(listOf(entry(1, listOf("action"), GameStatus.COMPLETED)), emptyList())
        val playing = Recommender.tasteProfile(listOf(entry(1, listOf("action"), GameStatus.PLAYING)), emptyList())
        val want = Recommender.tasteProfile(listOf(entry(1, listOf("action"), GameStatus.WANT_TO_PLAY)), emptyList())
        assertEquals(1.0, completed.getValue("action"), eps)
        assertEquals(1.0, playing.getValue("action"), eps)
        assertEquals(0.5, want.getValue("action"), eps)
    }

    @Test
    fun weights_apply_to_every_genre_and_sum_per_slug() {
        val profile = Recommender.tasteProfile(
            listOf(
                entry(1, listOf("action", "rpg"), rating = 5),
                entry(2, listOf("action"), GameStatus.PLAYING),
                entry(3, listOf("rpg"), rating = 2)
            ),
            emptyList()
        )
        assertEquals(3.0, profile.getValue("action"), eps)
        assertEquals(1.0, profile.getValue("rpg"), eps)
    }

    @Test
    fun favourite_genres_add_one_and_a_half() {
        val profile = Recommender.tasteProfile(
            listOf(entry(1, listOf("action"), rating = 4)),
            listOf("action", "puzzle")
        )
        assertEquals(2.5, profile.getValue("action"), eps)
        assertEquals(1.5, profile.getValue("puzzle"), eps)
    }

    @Test
    fun empty_input_gives_empty_profile() {
        assertTrue(Recommender.tasteProfile(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun top_genres_are_sorted_and_limited() {
        val profile = mapOf("a" to 1.0, "b" to 3.0, "c" to 2.0, "d" to 0.5)
        assertEquals(listOf("b", "c", "a"), Recommender.topGenres(profile))
        assertEquals(listOf("b"), Recommender.topGenres(profile, count = 1))
    }

    @Test
    fun top_genres_drop_zero_and_negative_scores() {
        val profile = mapOf("liked" to 1.0, "neutral" to 0.0, "disliked" to -2.0)
        assertEquals(listOf("liked"), Recommender.topGenres(profile))
        assertTrue(Recommender.topGenres(mapOf("x" to -1.0)).isEmpty())
    }

    @Test
    fun top_genres_ties_are_broken_by_slug() {
        val profile = mapOf("zeta" to 1.0, "alpha" to 1.0, "mid" to 1.0, "beta" to 1.0)
        assertEquals(listOf("alpha", "beta", "mid"), Recommender.topGenres(profile))
    }

    @Test
    fun score_combines_cosine_and_rating() {
        val profile = mapOf("action" to 2.0)
        val result = Recommender.rank(profile, listOf(game(1, listOf(action), rating = 4.0)), emptySet())
        assertEquals(0.8 * 1.0 + 0.2 * (4.0 / 5.0), result.single().score, eps)
    }

    @Test
    fun cosine_value_on_a_partial_match() {
        val cos = Recommender.cosine(mapOf("action" to 3.0, "puzzle" to 4.0), setOf("action", "rpg"))
        assertEquals(3.0 / (5.0 * Math.sqrt(2.0)), cos, eps)
    }

    @Test
    fun cosine_is_zero_when_a_vector_is_zero() {
        assertEquals(0.0, Recommender.cosine(emptyMap(), setOf("action")), eps)
        assertEquals(0.0, Recommender.cosine(mapOf("action" to 0.0), setOf("action")), eps)
        assertEquals(0.0, Recommender.cosine(mapOf("action" to 2.0), emptySet()), eps)
    }

    @Test
    fun empty_profile_ranks_by_steam_rating_only() {
        val candidates = listOf(
            game(1, listOf(action), rating = 3.0),
            game(2, listOf(puzzle), rating = 4.5),
            game(3, emptyList(), rating = 4.0)
        )
        val result = Recommender.rank(emptyMap(), candidates, emptySet())
        assertEquals(listOf(2, 3, 1), result.map { it.game.id })
        assertEquals(0.2 * 4.5 / 5.0, result.first().score, eps)
    }

    @Test
    fun steam_rating_is_clamped_to_zero_one() {
        val result = Recommender.rank(
            emptyMap(),
            listOf(game(1, emptyList(), rating = 7.0), game(2, emptyList(), rating = -1.0)),
            emptySet()
        )
        assertEquals(0.2, result[0].score, eps)
        assertEquals(0.0, result[1].score, eps)
    }

    @Test
    fun liked_genre_beats_better_rated_unrelated_game() {
        val profile = mapOf("action" to 2.0)
        val result = Recommender.rank(
            profile,
            listOf(game(1, listOf(puzzle), rating = 5.0), game(2, listOf(action), rating = 3.0)),
            emptySet()
        )
        assertEquals(listOf(2, 1), result.map { it.game.id })
    }

    @Test
    fun disliked_genre_pushes_a_game_below_an_equivalent_liked_one() {
        val profile = Recommender.tasteProfile(
            listOf(entry(10, listOf("action"), rating = 5), entry(11, listOf("puzzle"), rating = 1)),
            emptyList()
        )
        val result = Recommender.rank(
            profile,
            listOf(
                game(1, listOf(action, puzzle), rating = 4.0, name = "A"),
                game(2, listOf(action, indie), rating = 4.0, name = "B")
            ),
            emptySet()
        )
        assertEquals(listOf(2, 1), result.map { it.game.id })
        assertTrue(result[1].score < result[0].score)
    }

    @Test
    fun only_disliked_genres_score_below_rating_alone() {
        val profile = mapOf("puzzle" to -2.0)
        val result = Recommender.rank(profile, listOf(game(1, listOf(puzzle), rating = 5.0)), emptySet())
        assertTrue(result.single().score < 0.2)
    }

    @Test
    fun library_games_are_excluded() {
        val candidates = listOf(game(1, listOf(action)), game(2, listOf(action)), game(3, listOf(action)))
        val result = Recommender.rank(mapOf("action" to 1.0), candidates, excludedIds = setOf(1, 3))
        assertEquals(listOf(2), result.map { it.game.id })
    }

    @Test
    fun duplicate_candidates_are_kept_once() {
        val candidates = listOf(game(1, listOf(action)), game(1, listOf(action)), game(2, listOf(puzzle)))
        val result = Recommender.rank(mapOf("action" to 1.0), candidates, emptySet())
        assertEquals(listOf(1, 2), result.map { it.game.id })
    }

    @Test
    fun result_is_limited() {
        val candidates = (1..25).map { game(it, listOf(action), rating = it / 5.0) }
        assertEquals(10, Recommender.rank(mapOf("action" to 1.0), candidates, emptySet()).size)
        val three = Recommender.rank(mapOf("action" to 1.0), candidates, emptySet(), limit = 3)
        assertEquals(listOf(25, 24, 23), three.map { it.game.id })
    }

    @Test
    fun equal_scores_are_ordered_by_name() {
        val candidates = listOf(
            game(1, listOf(action), name = "Zelda"),
            game(2, listOf(action), name = "Celeste"),
            game(3, listOf(action), name = "Hades")
        )
        val result = Recommender.rank(mapOf("action" to 1.0), candidates, emptySet())
        assertEquals(listOf("Celeste", "Hades", "Zelda"), result.map { it.game.name })
    }

    @Test
    fun empty_candidates_give_empty_result() {
        assertTrue(Recommender.rank(mapOf("action" to 1.0), emptyList(), emptySet()).isEmpty())
    }

    @Test
    fun reason_names_the_best_liked_genre_of_the_game() {
        val profile = mapOf("action" to 1.0, "role-playing-games-rpg" to 3.0, "puzzle" to 5.0)
        val result = Recommender.rank(profile, listOf(game(1, listOf(action, rpg))), emptySet())
        assertEquals("Because you like RPG", result.single().reason)
    }

    @Test
    fun reason_is_popular_when_no_genre_is_liked() {
        val profile = mapOf("puzzle" to -2.0, "action" to 0.0)
        val disliked = Recommender.rank(profile, listOf(game(1, listOf(puzzle, action))), emptySet())
        assertEquals("Popular right now", disliked.single().reason)
        val coldStart = Recommender.rank(emptyMap(), listOf(game(2, listOf(action))), emptySet())
        assertEquals("Popular right now", coldStart.single().reason)
    }
}
