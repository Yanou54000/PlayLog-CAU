package com.example.playlog.data.firebase

import com.example.playlog.model.ActivityItem
import com.example.playlog.model.ActivityType
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.GameList
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.RequestStatus
import com.example.playlog.model.Review
import com.example.playlog.model.UserProfile

internal object Mapping {
    private val USERNAME = Regex("^[A-Za-z0-9_]{3,20}$")
    private const val LOGIN_DOMAIN = "playlog.example.com"

    /**
     * Checks a username: 3 to 20 letters, digits or _.
     *
     * @param username the username to check
     * @return an error message, or null if the username is fine
     */
    fun usernameError(username: String): String? = when {
        username.length !in 3..20 -> "Username must be 3 to 20 characters."
        !USERNAME.matches(username) -> "Username can only contain letters, digits and _."
        else -> null
    }

    /**
     * Builds the address Firebase Authentication needs for an account. Users only see their username: this address
     * is never shown and no mail is ever sent to it.
     *
     * @param username the username, case does not matter
     * @return "username@playlog.example.com", in lower case
     */
    fun loginEmail(username: String): String = "${username.trim().lowercase()}@$LOGIN_DOMAIN"

    /**
     * Reads a text field.
     *
     * @param key name of the field
     * @return the text, or null
     */
    private fun Map<String, Any?>.str(key: String) = this[key] as? String

    /**
     * Reads a number field as a Long.
     *
     * @param key name of the field
     * @return the number, or null
     */
    private fun Map<String, Any?>.long(key: String) = (this[key] as? Number)?.toLong()

    /**
     * Reads a number field as an Int. Firestore gives every whole number as a Long.
     *
     * @param key name of the field
     * @return the number, or null
     */
    private fun Map<String, Any?>.int(key: String) = (this[key] as? Number)?.toInt()

    /**
     * Reads a list of texts.
     *
     * @param key name of the field
     * @return the texts, or an empty list
     */
    private fun Map<String, Any?>.strings(key: String) =
        (this[key] as? List<*>)?.filterIsInstance<String>() ?: emptyList()

    /**
     * Turns a profile into the data saved in users/{uid}.
     *
     * @param p the profile
     * @return the Firestore data
     */
    fun profileToMap(p: UserProfile): Map<String, Any?> = mapOf(
        "username" to p.username,
        "usernameLower" to p.username.lowercase(),
        "favoriteGenres" to p.favoriteGenres
    )

    /**
     * Turns the data of users/{uid} into a profile.
     *
     * @param uid id of the user
     * @param m data of the document
     * @return the profile
     */
    fun profileFromMap(uid: String, m: Map<String, Any?>) = UserProfile(
        uid = uid,
        username = m.str("username") ?: "",
        favoriteGenres = m.strings("favoriteGenres")
    )

    /**
     * Turns a library entry into Firestore data.
     *
     * @param e the entry
     * @return the Firestore data
     */
    fun entryToMap(e: LibraryEntry): Map<String, Any?> = mapOf(
        "gameId" to e.gameId,
        "gameName" to e.gameName,
        "imageUrl" to e.imageUrl,
        "genres" to e.genres,
        "status" to e.status.name,
        "rating" to e.rating,
        "updatedAt" to e.updatedAt
    )

    /**
     * Turns Firestore data into a library entry.
     *
     * @param m data of the document
     * @return the entry, or null if the game id is missing
     */
    fun entryFromMap(m: Map<String, Any?>): LibraryEntry? {
        val gameId = m.int("gameId") ?: return null
        return LibraryEntry(
            gameId = gameId,
            gameName = m.str("gameName") ?: "",
            imageUrl = m.str("imageUrl"),
            genres = m.strings("genres"),
            status = GameStatus.entries.find { it.name == m.str("status") } ?: GameStatus.WANT_TO_PLAY,
            rating = m.int("rating") ?: 0,
            updatedAt = m.long("updatedAt") ?: 0L
        )
    }

    /**
     * Turns a review into Firestore data.
     *
     * @param r the review
     * @return the Firestore data
     */
    fun reviewToMap(r: Review): Map<String, Any?> = mapOf(
        "userId" to r.userId,
        "userName" to r.userName,
        "gameId" to r.gameId,
        "gameName" to r.gameName,
        "rating" to r.rating,
        "text" to r.text,
        "createdAt" to r.createdAt
    )

    /**
     * Turns Firestore data into a review.
     *
     * @param m data of the document
     * @return the review, or null if the author or the game is missing
     */
    fun reviewFromMap(m: Map<String, Any?>): Review? {
        val userId = m.str("userId") ?: return null
        val gameId = m.int("gameId") ?: return null
        return Review(
            userId = userId,
            userName = m.str("userName") ?: "",
            gameId = gameId,
            gameName = m.str("gameName") ?: "",
            rating = m.int("rating") ?: 0,
            text = m.str("text") ?: "",
            createdAt = m.long("createdAt") ?: 0L
        )
    }

    /**
     * Turns a game of a list into Firestore data.
     *
     * @param i the game of the list
     * @return the Firestore data
     */
    fun itemToMap(i: ListItem): Map<String, Any?> =
        mapOf("gameId" to i.gameId, "gameName" to i.gameName, "imageUrl" to i.imageUrl)

    /**
     * Turns Firestore data into a list. Broken games are skipped.
     *
     * @param id id of the document
     * @param m data of the document
     * @return the list
     */
    fun listFromMap(id: String, m: Map<String, Any?>) = GameList(
        id = id,
        name = m.str("name") ?: "",
        description = m.str("description") ?: "",
        items = (m["items"] as? List<*>).orEmpty().mapNotNull { raw ->
            @Suppress("UNCHECKED_CAST")
            val item = raw as? Map<String, Any?> ?: return@mapNotNull null
            val gameId = item.int("gameId") ?: return@mapNotNull null
            ListItem(gameId, item.str("gameName") ?: "", item.str("imageUrl"))
        },
        updatedAt = m.long("updatedAt") ?: 0L
    )

    /**
     * Turns a friend request into the data saved in friendRequests/{fromUid}_{toUid}.
     *
     * @param r the request
     * @return the Firestore data
     */
    fun requestToMap(r: FriendRequest): Map<String, Any?> = mapOf(
        "fromUid" to r.fromUid,
        "fromName" to r.fromName,
        "toUid" to r.toUid,
        "toName" to r.toName,
        "status" to r.status.name,
        "createdAt" to r.createdAt
    )

    /**
     * Turns Firestore data into a friend request.
     *
     * @param m data of the document
     * @return the request, or null if a user or the status is missing
     */
    fun requestFromMap(m: Map<String, Any?>): FriendRequest? {
        val status = RequestStatus.entries.find { it.name == m.str("status") } ?: return null
        return FriendRequest(
            fromUid = m.str("fromUid") ?: return null,
            fromName = m.str("fromName") ?: "",
            toUid = m.str("toUid") ?: return null,
            toName = m.str("toName") ?: "",
            status = status,
            createdAt = m.long("createdAt") ?: 0L
        )
    }

    /**
     * Gives the other user of an accepted request, seen from the logged-in user.
     *
     * @param r the accepted request
     * @param uid id of the logged-in user
     * @return the friend
     */
    fun friendOf(r: FriendRequest, uid: String): Friend =
        if (r.fromUid == uid) Friend(r.toUid, r.toName) else Friend(r.fromUid, r.fromName)

    /**
     * Turns an activity into Firestore data.
     *
     * @param a the activity
     * @return the Firestore data
     */
    fun activityToMap(a: ActivityItem): Map<String, Any?> = mapOf(
        "userId" to a.userId,
        "userName" to a.userName,
        "type" to a.type.name,
        "gameId" to a.gameId,
        "gameName" to a.gameName,
        "detail" to a.detail,
        "createdAt" to a.createdAt
    )

    /**
     * Turns Firestore data into an activity.
     *
     * @param m data of the document
     * @return the activity, or null if its type, author or game is missing
     */
    fun activityFromMap(m: Map<String, Any?>): ActivityItem? {
        val type = ActivityType.entries.find { it.name == m.str("type") } ?: return null
        return ActivityItem(
            userId = m.str("userId") ?: return null,
            userName = m.str("userName") ?: "",
            type = type,
            gameId = m.int("gameId") ?: return null,
            gameName = m.str("gameName") ?: "",
            detail = m.str("detail") ?: "",
            createdAt = m.long("createdAt") ?: 0L
        )
    }

    /**
     * Picks what to show friends after a library save. A new rating wins over a new status.
     *
     * @param previous the entry before the save, null for a new game
     * @param entry the entry that was saved
     * @return the kind of activity and its detail, or null if nothing changed
     */
    fun activityForSave(previous: LibraryEntry?, entry: LibraryEntry): Pair<ActivityType, String>? = when {
        entry.rating > 0 && entry.rating != previous?.rating -> ActivityType.RATING to entry.rating.toString()
        entry.status != previous?.status -> ActivityType.STATUS to entry.status.label
        else -> null
    }
}
