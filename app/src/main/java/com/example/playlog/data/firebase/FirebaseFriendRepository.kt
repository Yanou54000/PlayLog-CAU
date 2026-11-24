package com.example.playlog.data.firebase

import com.example.playlog.data.FriendRepository
import com.example.playlog.model.ActivityItem
import com.example.playlog.model.Friend

class FirebaseFriendRepository : FriendRepository {
    /**
     * Gives the friends collection of the logged-in user.
     *
     * @return users/{uid}/friends
     */
    private fun friends() = userDoc().collection("friends")

    override suspend fun getFriends(): List<Friend> =
        friends().get().await().documents
            .mapNotNull { doc -> doc.data?.let { Mapping.friendFromMap(doc.id, it) } }
            .sortedBy { it.username.lowercase() }

    override suspend fun addFriend(username: String): Friend {
        val name = username.trim()
        if (name.isEmpty()) throw IllegalArgumentException("Enter a username.")
        val match = db.collection("users").whereEqualTo("usernameLower", name.lowercase())
            .limit(1).get().await().documents.firstOrNull()
            ?: throw IllegalArgumentException("No user named \"$name\".")
        if (match.id == requireUid()) throw IllegalArgumentException("You cannot add yourself.")
        val friend = Friend(match.id, match.getString("username") ?: name)
        friends().document(friend.uid)
            .set(mapOf("username" to friend.username, "addedAt" to System.currentTimeMillis())).await()
        return friend
    }

    override suspend fun removeFriend(uid: String) {
        friends().document(uid).delete().await()
    }

    override suspend fun friendActivity(): List<ActivityItem> {
        val ids = friends().get().await().documents.map { it.id }.take(30)
        if (ids.isEmpty()) return emptyList()
        return db.collection("activities").whereIn("userId", ids).get().await().documents
            .mapNotNull { doc -> doc.data?.let(Mapping::activityFromMap) }
            .sortedByDescending { it.createdAt }
            .take(30)
    }
}
