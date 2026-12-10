package com.example.playlog.model

data class Genre(val slug: String, val name: String)

data class Game(
    val id: Int,
    val name: String,
    val imageUrl: String?,
    val released: String?,
    val rating: Double,
    val genres: List<Genre>,
    val platforms: List<String> = emptyList(),
    val description: String = ""
) {
    /** Store the game comes from, read from its id. */
    val source: GameSource get() = GameSource.of(id)
}

/**
 * Store a game of the catalog comes from. All stores share one Int id, so ids are split in ranges:
 * Steam app ids stay as they are (they are far below a billion), GOG product ids are all above a billion,
 * and FreeToGame ids are stored negative.
 */
enum class GameSource(val label: String) {
    STEAM("Steam"),
    GOG("GOG"),
    FREE_TO_GAME("FreeToGame");

    companion object {
        /** Smallest GOG product id. */
        const val GOG_FIRST_ID = 1_000_000_000

        /**
         * Finds the store of a game.
         *
         * @param id id of the game in the catalog
         * @return the store
         */
        fun of(id: Int): GameSource = when {
            id < 0 -> FREE_TO_GAME
            id >= GOG_FIRST_ID -> GOG
            else -> STEAM
        }
    }
}

enum class GameStatus(val label: String) {
    WANT_TO_PLAY("Want to Play"),
    PLAYING("Playing"),
    COMPLETED("Completed")
}

data class LibraryEntry(
    val gameId: Int,
    val gameName: String,
    val imageUrl: String?,
    val genres: List<String>,
    val status: GameStatus,
    val rating: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class Review(
    val userId: String,
    val userName: String,
    val gameId: Int,
    val gameName: String,
    val rating: Int,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ListItem(val gameId: Int, val gameName: String, val imageUrl: String?)

data class GameList(
    val id: String,
    val name: String,
    val description: String,
    val items: List<ListItem> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class UserProfile(
    val uid: String,
    val username: String,
    val favoriteGenres: List<String> = emptyList()
)

data class Friend(val uid: String, val username: String)

enum class RequestStatus { PENDING, ACCEPTED }

data class FriendRequest(
    val fromUid: String,
    val fromName: String,
    val toUid: String,
    val toName: String,
    val status: RequestStatus = RequestStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
) {
    val id: String get() = "${fromUid}_$toUid"
}

enum class ActivityType { STATUS, RATING, REVIEW }

data class ActivityItem(
    val userId: String,
    val userName: String,
    val type: ActivityType,
    val gameId: Int,
    val gameName: String,
    val detail: String,
    val createdAt: Long
)

data class Recommendation(val game: Game, val score: Double, val reason: String)

object Genres {
    val ALL = listOf(
        Genre("action", "Action"),
        Genre("adventure", "Adventure"),
        Genre("rpg", "RPG"),
        Genre("strategy", "Strategy"),
        Genre("simulation", "Simulation"),
        Genre("indie", "Indie"),
        Genre("casual", "Casual"),
        Genre("racing", "Racing"),
        Genre("sports", "Sports"),
        Genre("massively-multiplayer", "Massively Multiplayer"),
        Genre("free-to-play", "Free To Play")
    )

    /**
     * Finds the name of a genre.
     *
     * @param slug slug of the genre
     * @return the name, or the slug if the genre is unknown
     */
    fun nameOf(slug: String): String = ALL.find { it.slug == slug }?.name ?: slug
}
