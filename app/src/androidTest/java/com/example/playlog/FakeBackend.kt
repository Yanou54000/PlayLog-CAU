package com.example.playlog

import com.example.playlog.data.AppContainer
import com.example.playlog.data.AuthRepository
import com.example.playlog.data.FriendRepository
import com.example.playlog.data.LibraryRepository
import com.example.playlog.data.ListRepository
import com.example.playlog.data.ProfileRepository
import com.example.playlog.data.ReviewRepository
import com.example.playlog.model.ActivityItem
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.GameList
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.RequestStatus
import com.example.playlog.model.Review
import com.example.playlog.model.UserProfile
import org.junit.rules.ExternalResource

/**
 * In-memory replacement of the Firebase repositories, so the UI tests never touch the real accounts or
 * Firestore. The Steam catalog stays real.
 */
class FakeBackend : ExternalResource() {
    private class Account(val uid: String, val username: String, val password: String)

    private val accounts = mutableListOf<Account>()
    private val originals = mutableListOf<Any>()
    private var nextId = 1
    val profiles = mutableMapOf<String, UserProfile>()
    val libraries = mutableMapOf<String, MutableMap<Int, LibraryEntry>>()
    val reviews = mutableListOf<Review>()
    val lists = mutableMapOf<String, MutableList<GameList>>()
    val requests = mutableListOf<FriendRequest>()
    val activity = mutableListOf<ActivityItem>()
    var currentUid: String? = null

    /**
     * Creates an account and its profile.
     *
     * @param username username of the account
     * @param password password of the account
     * @return id of the new user
     */
    fun addUser(username: String, password: String = "secret1"): String {
        val uid = "uid${nextId++}"
        accounts += Account(uid, username, password)
        profiles[uid] = UserProfile(uid, username)
        return uid
    }

    private fun me() = currentUid ?: throw IllegalStateException("You are not logged in.")
    private fun nameOf(uid: String) = profiles.getValue(uid).username
    private fun myLibrary() = libraries.getOrPut(me()) { mutableMapOf() }
    private fun myLists() = lists.getOrPut(me()) { mutableListOf() }
    private fun between(r: FriendRequest, a: String, b: String) =
        (r.fromUid == a && r.toUid == b) || (r.fromUid == b && r.toUid == a)

    private fun editList(listId: String, change: (GameList) -> GameList) {
        val all = myLists()
        val i = all.indexOfFirst { it.id == listId }
        require(i >= 0) { "This list no longer exists." }
        all[i] = change(all[i]).copy(updatedAt = System.currentTimeMillis())
    }

    private fun accept(request: FriendRequest): FriendRequest {
        val accepted = request.copy(status = RequestStatus.ACCEPTED)
        requests.removeAll { it.id == request.id }
        requests += accepted
        return accepted
    }

    override fun before() {
        originals.addAll(listOf(AppContainer.auth, AppContainer.profiles, AppContainer.library, AppContainer.reviews,
            AppContainer.lists, AppContainer.friends))
        AppContainer.auth = object : AuthRepository {
            override val currentUserId get() = currentUid

            override suspend fun signUp(username: String, password: String) {
                if (accounts.any { it.username.equals(username, ignoreCase = true) }) {
                    throw IllegalStateException("This username is already taken")
                }
                currentUid = addUser(username, password)
            }

            override suspend fun logIn(username: String, password: String) {
                currentUid = accounts.find { it.username.equals(username, ignoreCase = true) && it.password == password }
                    ?.uid ?: throw IllegalStateException("Wrong username or password")
            }

            override fun logOut() {
                currentUid = null
            }
        }
        AppContainer.profiles = object : ProfileRepository {
            override suspend fun getProfile(uid: String) = profiles[uid]

            override suspend fun updateProfile(favoriteGenres: List<String>) {
                profiles[me()] = profiles.getValue(me()).copy(favoriteGenres = favoriteGenres)
            }
        }
        AppContainer.library = object : LibraryRepository {
            override suspend fun getLibrary() = myLibrary().values.sortedByDescending { it.updatedAt }

            override suspend fun getEntry(gameId: Int) = myLibrary()[gameId]

            override suspend fun saveEntry(entry: LibraryEntry) {
                myLibrary()[entry.gameId] = entry
            }

            override suspend fun removeEntry(gameId: Int) {
                myLibrary().remove(gameId)
                reviews.removeAll { it.userId == me() && it.gameId == gameId }
            }
        }
        AppContainer.reviews = object : ReviewRepository {
            override suspend fun reviewsForGame(gameId: Int) =
                reviews.filter { it.gameId == gameId }.sortedByDescending { it.createdAt }

            override suspend fun reviewsByUser(uid: String) =
                reviews.filter { it.userId == uid }.sortedByDescending { it.createdAt }

            override suspend fun myReview(gameId: Int) = reviews.find { it.userId == me() && it.gameId == gameId }

            override suspend fun saveReview(gameId: Int, gameName: String, rating: Int, text: String) {
                require(text.isNotBlank() && rating in 1..5) { "Invalid review" }
                deleteReview(gameId)
                reviews += Review(me(), nameOf(me()), gameId, gameName, rating, text)
            }

            override suspend fun deleteReview(gameId: Int) {
                reviews.removeAll { it.userId == me() && it.gameId == gameId }
            }
        }
        AppContainer.lists = object : ListRepository {
            override suspend fun getLists() = myLists().sortedByDescending { it.updatedAt }

            override suspend fun getList(listId: String) = lists.values.flatten().find { it.id == listId }

            override suspend fun createList(name: String, description: String): String {
                require(name.isNotBlank()) { "The list needs a name" }
                val id = "list${nextId++}"
                myLists() += GameList(id, name, description)
                return id
            }

            override suspend fun updateList(listId: String, name: String, description: String) =
                editList(listId) { it.copy(name = name, description = description) }

            override suspend fun deleteList(listId: String) {
                myLists().removeAll { it.id == listId }
            }

            override suspend fun addGame(listId: String, item: ListItem) = editList(listId) { list ->
                if (list.items.any { it.gameId == item.gameId }) list else list.copy(items = list.items + item)
            }

            override suspend fun removeGame(listId: String, gameId: Int) =
                editList(listId) { list -> list.copy(items = list.items.filter { it.gameId != gameId }) }
        }
        AppContainer.friends = object : FriendRepository {
            override suspend fun getFriends() = requests
                .filter { it.status == RequestStatus.ACCEPTED && (it.fromUid == me() || it.toUid == me()) }
                .map { if (it.fromUid == me()) Friend(it.toUid, it.toName) else Friend(it.fromUid, it.fromName) }
                .sortedBy { it.username.lowercase() }

            override suspend fun sendRequest(username: String): FriendRequest {
                val uid = profiles.values.find { it.username.equals(username, ignoreCase = true) }?.uid
                    ?: throw IllegalStateException("Nobody is called $username")
                if (uid == me()) throw IllegalStateException("You cannot add yourself")
                val existing = requests.find { between(it, me(), uid) }
                return when {
                    existing == null -> FriendRequest(me(), nameOf(me()), uid, nameOf(uid)).also { requests += it }
                    existing.status == RequestStatus.ACCEPTED -> throw IllegalStateException("You are already friends")
                    existing.fromUid == uid -> accept(existing)
                    else -> throw IllegalStateException("Your request is still waiting")
                }
            }

            override suspend fun incomingRequests() =
                requests.filter { it.status == RequestStatus.PENDING && it.toUid == me() }

            override suspend fun outgoingRequests() =
                requests.filter { it.status == RequestStatus.PENDING && it.fromUid == me() }

            override suspend fun acceptRequest(request: FriendRequest) {
                accept(request)
            }

            override suspend fun deleteRequest(request: FriendRequest) {
                requests.removeAll { it.id == request.id }
            }

            override suspend fun removeFriend(uid: String) {
                requests.removeAll { between(it, me(), uid) }
            }

            override suspend fun activityOf(uid: String) =
                activity.filter { it.userId == uid }.sortedByDescending { it.createdAt }
        }
    }

    override fun after() {
        AppContainer.auth = originals[0] as AuthRepository
        AppContainer.profiles = originals[1] as ProfileRepository
        AppContainer.library = originals[2] as LibraryRepository
        AppContainer.reviews = originals[3] as ReviewRepository
        AppContainer.lists = originals[4] as ListRepository
        AppContainer.friends = originals[5] as FriendRepository
    }
}
