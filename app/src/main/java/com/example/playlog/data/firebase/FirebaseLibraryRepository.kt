package com.example.playlog.data.firebase

import com.example.playlog.data.LibraryRepository
import com.example.playlog.model.LibraryEntry

class FirebaseLibraryRepository : LibraryRepository {
    /**
     * Gives the library collection of the logged-in user.
     *
     * @return users/{uid}/library
     */
    private fun library() = userDoc().collection("library")

    override suspend fun getLibrary(): List<LibraryEntry> =
        library().get().await().documents
            .mapNotNull { doc -> doc.data?.let(Mapping::entryFromMap) }
            .sortedByDescending { it.updatedAt }

    override suspend fun getEntry(gameId: Int): LibraryEntry? =
        library().document(gameId.toString()).get().await().data?.let(Mapping::entryFromMap)

    override suspend fun saveEntry(entry: LibraryEntry) {
        val previous = getEntry(entry.gameId)
        val saved = entry.copy(updatedAt = System.currentTimeMillis())
        library().document(entry.gameId.toString()).set(Mapping.entryToMap(saved)).await()
        if (saved.rating != 0 && saved.rating != previous?.rating) syncReviewRating(saved)
        Mapping.activityForSave(previous, saved)?.let { (type, detail) ->
            logActivity(type, saved.gameId, saved.gameName, detail)
        }
    }

    /**
     * Copies the library rating into the review of the same game, when there is one.
     *
     * @param entry the saved library entry
     */
    private suspend fun syncReviewRating(entry: LibraryEntry) {
        val review = db.collection("reviews").document("${requireUid()}_${entry.gameId}")
        if (review.get().await().exists()) review.update("rating", entry.rating).await()
    }

    override suspend fun removeEntry(gameId: Int) {
        library().document(gameId.toString()).delete().await()
        val review = db.collection("reviews").document("${requireUid()}_$gameId")
        if (review.get().await().exists()) review.delete().await()
    }
}
