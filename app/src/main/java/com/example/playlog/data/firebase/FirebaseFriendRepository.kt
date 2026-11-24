package com.example.playlog.data.firebase

import com.example.playlog.data.FriendRepository
import com.example.playlog.model.ActivityItem
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.RequestStatus

class FirebaseFriendRepository : FriendRepository {
    private val requests get() = db.collection("friendRequests")

    /**
     * Reads every request the logged-in user sent or received, waiting or accepted.
     *
     * @return the requests
     */
    private suspend fun links(): List<FriendRequest> {
        val uid = requireUid()
        val sent = requests.whereEqualTo("fromUid", uid).get().await().documents
        val received = requests.whereEqualTo("toUid", uid).get().await().documents
        return (sent + received).mapNotNull { doc -> doc.data?.let(Mapping::requestFromMap) }
    }

    override suspend fun getFriends(): List<Friend> {
        val uid = requireUid()
        return links()
            .filter { it.status == RequestStatus.ACCEPTED }
            .map { Mapping.friendOf(it, uid) }
            .distinctBy { it.uid }
            .sortedBy { it.username.lowercase() }
    }

    override suspend fun sendRequest(username: String): FriendRequest {
        val name = username.trim()
        if (name.isEmpty()) throw IllegalArgumentException("Enter a username.")
        val match = db.collection("users").whereEqualTo("usernameLower", name.lowercase())
            .limit(1).get().await().documents.firstOrNull()
            ?: throw IllegalArgumentException("No user named \"$name\".")
        val uid = requireUid()
        if (match.id == uid) throw IllegalArgumentException("You cannot add yourself.")
        val theirName = match.getString("username") ?: name
        val existing = links().find { it.fromUid == match.id || it.toUid == match.id }
        when {
            existing == null -> Unit
            existing.status == RequestStatus.ACCEPTED ->
                throw IllegalArgumentException("$theirName is already your friend.")
            existing.fromUid == uid -> throw IllegalArgumentException("You already sent a request to $theirName.")
            else -> {
                acceptRequest(existing)
                return existing.copy(status = RequestStatus.ACCEPTED)
            }
        }
        val request = FriendRequest(uid, CurrentUser.username(), match.id, theirName)
        requests.document(request.id).set(Mapping.requestToMap(request)).await()
        return request
    }

    override suspend fun incomingRequests(): List<FriendRequest> {
        val uid = requireUid()
        return links().filter { it.status == RequestStatus.PENDING && it.toUid == uid }
            .sortedByDescending { it.createdAt }
    }

    override suspend fun outgoingRequests(): List<FriendRequest> {
        val uid = requireUid()
        return links().filter { it.status == RequestStatus.PENDING && it.fromUid == uid }
            .sortedByDescending { it.createdAt }
    }

    override suspend fun acceptRequest(request: FriendRequest) {
        requests.document(request.id).update("status", RequestStatus.ACCEPTED.name).await()
    }

    override suspend fun deleteRequest(request: FriendRequest) {
        requests.document(request.id).delete().await()
    }

    override suspend fun removeFriend(uid: String) {
        links().filter { it.fromUid == uid || it.toUid == uid }
            .forEach { requests.document(it.id).delete().await() }
    }

    override suspend fun friendActivity(): List<ActivityItem> {
        val ids = getFriends().map { it.uid }.take(30)
        if (ids.isEmpty()) return emptyList()
        return db.collection("activities").whereIn("userId", ids).get().await().documents
            .mapNotNull { doc -> doc.data?.let(Mapping::activityFromMap) }
            .sortedByDescending { it.createdAt }
            .take(30)
    }
}
