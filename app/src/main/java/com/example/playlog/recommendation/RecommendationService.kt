package com.example.playlog.recommendation

import com.example.playlog.data.AppContainer
import com.example.playlog.model.Recommendation

object RecommendationService {
    private const val LIMIT = 10

    /**
     * Builds the recommendations of the home screen. It reads the library and the favourite genres, asks
     * the catalog for games of the 3 best liked genres (popular games for a new user), then ranks them with
     * Recommender.
     *
     * @return up to 10 games, or an empty list if nobody is logged in
     */
    suspend fun recommendationsForCurrentUser(): List<Recommendation> {
        val uid = AppContainer.auth.currentUserId ?: return emptyList()
        val entries = AppContainer.library.getLibrary()
        val profile = AppContainer.profiles.getProfile(uid)

        val taste = Recommender.tasteProfile(entries, profile?.favoriteGenres.orEmpty())
        val top = Recommender.topGenres(taste)
        val owned = entries.map { it.gameId }.toSet()

        var candidates = if (top.isEmpty()) {
            AppContainer.catalog.popular()
        } else {
            AppContainer.catalog.gamesByGenres(top)
        }
        if (top.isNotEmpty() && candidates.count { it.id !in owned } < LIMIT) {
            candidates = candidates + AppContainer.catalog.popular()
        }
        return Recommender.rank(taste, candidates, owned, LIMIT)
    }
}
