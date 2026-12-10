package com.example.playlog.data.firebase

import com.example.playlog.data.ReviewRepository
import com.example.playlog.model.ActivityType
import com.example.playlog.model.Review
import com.google.firebase.firestore.QuerySnapshot

class FirebaseReviewRepository : ReviewRepository {
    private val reviews get() = db.collection("reviews")

    /**
     * Builds the id of a review. One user has one review per game.
     *
     * @param gameId catalog id of the game (see GameSource)
     * @return "{uid}_{gameId}"
     */
    private fun docId(gameId: Int) = "${requireUid()}_$gameId"

    /**
     * Turns the documents of a query into reviews.
     *
     * @return the reviews, newest first
     */
    private fun QuerySnapshot.toReviews() =
        documents.mapNotNull { doc -> doc.data?.let(Mapping::reviewFromMap) }
            .sortedByDescending { it.createdAt }

    override suspend fun reviewsForGame(gameId: Int): List<Review> =
        reviews.whereEqualTo("gameId", gameId).get().await().toReviews()

    override suspend fun reviewsByUser(uid: String): List<Review> =
        reviews.whereEqualTo("userId", uid).get().await().toReviews()

    override suspend fun myReview(gameId: Int): Review? =
        reviews.document(docId(gameId)).get().await().data?.let(Mapping::reviewFromMap)

    override suspend fun saveReview(gameId: Int, gameName: String, rating: Int, text: String) {
        val body = text.trim()
        if (body.isEmpty()) throw IllegalArgumentException("The review cannot be empty.")
        if (rating !in 1..5) throw IllegalArgumentException("Pick a rating from 1 to 5 stars.")
        val review = Review(requireUid(), CurrentUser.username(), gameId, gameName, rating, body)
        reviews.document(docId(gameId)).set(Mapping.reviewToMap(review)).await()
        logActivity(ActivityType.REVIEW, gameId, gameName, body.take(80))
    }

    override suspend fun deleteReview(gameId: Int) {
        reviews.document(docId(gameId)).delete().await()
    }
}
