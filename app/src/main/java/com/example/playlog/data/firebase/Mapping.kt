package com.example.playlog.data.firebase

import com.example.playlog.model.ActivityItem
import com.example.playlog.model.ActivityType
import com.example.playlog.model.Friend
import com.example.playlog.model.GameList
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.Review
import com.example.playlog.model.UserProfile

internal object Mapping {
    private val USERNAME = Regex("^[A-Za-z0-9_]{3,20}$")

    fun usernameError(username: String): String? = when {
        username.length !in 3..20 -> "Username must be 3 to 20 characters."
        !USERNAME.matches(username) -> "Username can only contain letters, digits and _."
        else -> null
    }

    private fun Map<String, Any?>.str(key: String) = this[key] as? String
    private fun Map<String, Any?>.long(key: String) = (this[key] as? Number)?.toLong()
    private fun Map<String, Any?>.int(key: String) = (this[key] as? Number)?.toInt()
    private fun Map<String, Any?>.strings(key: String) =
        (this[key] as? List<*>)?.filterIsInstance<String>() ?: emptyList()

    fun profileToMap(p: UserProfile): Map<String, Any?> = mapOf(
        "username" to p.username,
        "usernameLower" to p.username.lowercase(),
        "bio" to p.bio,
        "favoriteGenres" to p.favoriteGenres
    )

    fun profileFromMap(uid: String, m: Map<String, Any?>) = UserProfile(
        uid = uid,
        username = m.str("username") ?: "",
        email = m.str("email") ?: "",
        bio = m.str("bio") ?: "",
        favoriteGenres = m.strings("favoriteGenres")
    )

    fun entryToMap(e: LibraryEntry): Map<String, Any?> = mapOf(
        "gameId" to e.gameId,
        "gameName" to e.gameName,
        "imageUrl" to e.imageUrl,
        "genres" to e.genres,
        "status" to e.status.name,
        "rating" to e.rating,
        "updatedAt" to e.updatedAt
    )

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

    fun reviewToMap(r: Review): Map<String, Any?> = mapOf(
        "userId" to r.userId,
        "userName" to r.userName,
        "gameId" to r.gameId,
        "gameName" to r.gameName,
        "rating" to r.rating,
        "text" to r.text,
        "createdAt" to r.createdAt
    )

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

    fun itemToMap(i: ListItem): Map<String, Any?> =
        mapOf("gameId" to i.gameId, "gameName" to i.gameName, "imageUrl" to i.imageUrl)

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

    fun friendFromMap(uid: String, m: Map<String, Any?>) = Friend(uid, m.str("username") ?: "")

    fun activityToMap(a: ActivityItem): Map<String, Any?> = mapOf(
        "userId" to a.userId,
        "userName" to a.userName,
        "type" to a.type.name,
        "gameId" to a.gameId,
        "gameName" to a.gameName,
        "detail" to a.detail,
        "createdAt" to a.createdAt
    )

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

    fun activityForSave(previous: LibraryEntry?, entry: LibraryEntry): Pair<ActivityType, String>? = when {
        entry.rating > 0 && entry.rating != previous?.rating -> ActivityType.RATING to entry.rating.toString()
        entry.status != previous?.status -> ActivityType.STATUS to entry.status.label
        else -> null
    }
}
