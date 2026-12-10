package com.example.playlog.data

import com.example.playlog.model.ActivityItem
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.Game
import com.example.playlog.model.GameList
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.Review
import com.example.playlog.model.UserProfile

interface AuthRepository {
    val currentUserId: String?

    /**
     * Creates a Firebase account and the profile that goes with it. Throws with a readable message if the form is
     * invalid or the username is taken.
     *
     * @param username 3 to 20 letters, digits or _, unique across the app; it is also what the user logs in with
     * @param password password, at least 6 characters
     */
    suspend fun signUp(username: String, password: String)

    /**
     * Logs a user in. Throws with a readable message if the username or the password is wrong.
     *
     * @param username username of the account, case does not matter
     * @param password password of the account
     */
    suspend fun logIn(username: String, password: String)

    /** Logs the current user out. */
    fun logOut()
}

interface ProfileRepository {
    /**
     * Reads the profile of a user.
     *
     * @param uid id of the user
     * @return the profile, or null if this user has none
     */
    suspend fun getProfile(uid: String): UserProfile?

    /**
     * Saves the favourite genres of the logged-in user.
     *
     * @param favoriteGenres genre slugs, for example "rpg"
     */
    suspend fun updateProfile(favoriteGenres: List<String>)
}

interface LibraryRepository {
    /**
     * Reads the library of the logged-in user.
     *
     * @return every saved game, last changed first
     */
    suspend fun getLibrary(): List<LibraryEntry>

    /**
     * Reads one game of the library.
     *
     * @param gameId catalog id of the game (see GameSource)
     * @return the entry, or null if the game is not in the library
     */
    suspend fun getEntry(gameId: Int): LibraryEntry?

    /**
     * Adds a game to the library or updates its status and rating. Friends see the change in their feed.
     *
     * @param entry the game with its status and rating
     */
    suspend fun saveEntry(entry: LibraryEntry)

    /**
     * Removes a game from the library, and the review of it if there is one.
     *
     * @param gameId catalog id of the game (see GameSource)
     */
    suspend fun removeEntry(gameId: Int)
}

interface ReviewRepository {
    /**
     * Reads every review written about a game.
     *
     * @param gameId catalog id of the game (see GameSource)
     * @return the reviews, newest first
     */
    suspend fun reviewsForGame(gameId: Int): List<Review>

    /**
     * Reads every review written by one user.
     *
     * @param uid id of the author
     * @return the reviews, newest first
     */
    suspend fun reviewsByUser(uid: String): List<Review>

    /**
     * Reads the review the logged-in user wrote about a game.
     *
     * @param gameId catalog id of the game (see GameSource)
     * @return the review, or null if there is none
     */
    suspend fun myReview(gameId: Int): Review?

    /**
     * Writes or replaces the review of the logged-in user. Friends see it in their feed. Throws if the text
     * is empty or the rating is not 1 to 5.
     *
     * @param gameId catalog id of the game (see GameSource)
     * @param gameName name of the game, kept so the review can be shown without calling Steam
     * @param rating number of stars, 1 to 5
     * @param text text of the review
     */
    suspend fun saveReview(gameId: Int, gameName: String, rating: Int, text: String)

    /**
     * Deletes the review the logged-in user wrote about a game.
     *
     * @param gameId catalog id of the game (see GameSource)
     */
    suspend fun deleteReview(gameId: Int)
}

interface ListRepository {
    /**
     * Reads the lists of the logged-in user.
     *
     * @return the lists, last changed first
     */
    suspend fun getLists(): List<GameList>

    /**
     * Reads one list.
     *
     * @param listId id of the list
     * @return the list, or null if it was deleted
     */
    suspend fun getList(listId: String): GameList?

    /**
     * Creates an empty list. Throws if the name is empty.
     *
     * @param name name of the list
     * @param description description, can be empty
     * @return id of the new list
     */
    suspend fun createList(name: String, description: String): String

    /**
     * Renames a list and changes its description.
     *
     * @param listId id of the list
     * @param name new name
     * @param description new description
     */
    suspend fun updateList(listId: String, name: String, description: String)

    /**
     * Deletes a list.
     *
     * @param listId id of the list
     */
    suspend fun deleteList(listId: String)

    /**
     * Adds a game to a list. Nothing happens if the game is already in it.
     *
     * @param listId id of the list
     * @param item the game to add
     */
    suspend fun addGame(listId: String, item: ListItem)

    /**
     * Removes a game from a list.
     *
     * @param listId id of the list
     * @param gameId catalog id of the game (see GameSource)
     */
    suspend fun removeGame(listId: String, gameId: Int)
}

interface FriendRepository {
    /**
     * Reads the friends of the logged-in user: everyone whose request was accepted, in either direction.
     *
     * @return the friends, sorted by username
     */
    suspend fun getFriends(): List<Friend>

    /**
     * Sends a friend request from the exact username, case does not matter. If that person already sent
     * you a request, it is accepted instead. Throws if nobody has this username, if it is your own, if you
     * are already friends or if your request is still waiting.
     *
     * @param username username to look for
     * @return the request, with the ACCEPTED status when it made you friends at once
     */
    suspend fun sendRequest(username: String): FriendRequest

    /**
     * Reads the friend requests other users sent to the logged-in user and that are still waiting.
     *
     * @return the requests, newest first
     */
    suspend fun incomingRequests(): List<FriendRequest>

    /**
     * Reads the friend requests the logged-in user sent and that are still waiting.
     *
     * @return the requests, newest first
     */
    suspend fun outgoingRequests(): List<FriendRequest>

    /**
     * Accepts a request received by the logged-in user. Both users are friends afterwards.
     *
     * @param request the request to accept
     */
    suspend fun acceptRequest(request: FriendRequest)

    /**
     * Deletes a waiting request: declines it when it was received, cancels it when it was sent.
     *
     * @param request the request to delete
     */
    suspend fun deleteRequest(request: FriendRequest)

    /**
     * Removes a friend, for both users.
     *
     * @param uid id of the friend
     */
    suspend fun removeFriend(uid: String)

    /**
     * Reads what one user did lately: statuses, ratings and reviews.
     *
     * @param uid id of the user
     * @return the 30 latest actions, newest first
     */
    suspend fun activityOf(uid: String): List<ActivityItem>
}

interface CatalogRepository {
    /**
     * Reads the games played most right now: the top of Steam over the last two weeks, the trending games
     * of GOG and the most popular games of FreeToGame.
     *
     * @param page page number, starting at 1, 20 games per page
     * @return the games of this page
     */
    suspend fun popular(page: Int = 1): List<Game>

    /**
     * Searches the stores by game name.
     *
     * @param query text typed by the user
     * @param page page number, starting at 1; Steam and FreeToGame only answer page 1
     * @return the matching games
     */
    suspend fun search(query: String, page: Int = 1): List<Game>

    /**
     * Reads everything about one game: description, genres, platforms and rating. Throws if the store of the
     * game does not know it.
     *
     * @param id catalog id of the game (see GameSource)
     * @return the game
     */
    suspend fun gameDetails(id: Int): Game

    /**
     * Reads popular games of some genres, each game only once.
     *
     * @param genreSlugs genre slugs, for example "rpg"
     * @param pageSize maximum number of games
     * @return the games
     */
    suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int = 40): List<Game>
}
