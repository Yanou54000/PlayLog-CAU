package com.example.playlog.data

import com.example.playlog.model.ActivityItem
import com.example.playlog.model.Friend
import com.example.playlog.model.Game
import com.example.playlog.model.GameList
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.Review
import com.example.playlog.model.UserProfile

interface AuthRepository {
    val currentUserId: String?
    suspend fun signUp(email: String, password: String, username: String)
    suspend fun logIn(email: String, password: String)
    fun logOut()
}

interface ProfileRepository {
    suspend fun getProfile(uid: String): UserProfile?
    suspend fun updateProfile(bio: String, favoriteGenres: List<String>)
}

interface LibraryRepository {
    suspend fun getLibrary(): List<LibraryEntry>
    suspend fun getEntry(gameId: Int): LibraryEntry?
    suspend fun saveEntry(entry: LibraryEntry)
    suspend fun removeEntry(gameId: Int)
}

interface ReviewRepository {
    suspend fun reviewsForGame(gameId: Int): List<Review>
    suspend fun reviewsByUser(uid: String): List<Review>
    suspend fun myReview(gameId: Int): Review?
    suspend fun saveReview(gameId: Int, gameName: String, rating: Int, text: String)
    suspend fun deleteReview(gameId: Int)
}

interface ListRepository {
    suspend fun getLists(): List<GameList>
    suspend fun getList(listId: String): GameList?
    suspend fun createList(name: String, description: String): String
    suspend fun updateList(listId: String, name: String, description: String)
    suspend fun deleteList(listId: String)
    suspend fun addGame(listId: String, item: ListItem)
    suspend fun removeGame(listId: String, gameId: Int)
}

interface FriendRepository {
    suspend fun getFriends(): List<Friend>
    suspend fun addFriend(username: String): Friend
    suspend fun removeFriend(uid: String)
    suspend fun friendActivity(): List<ActivityItem>
}

interface CatalogRepository {
    suspend fun popular(page: Int = 1): List<Game>
    suspend fun search(query: String, page: Int = 1): List<Game>
    suspend fun gameDetails(id: Int): Game
    suspend fun gamesByGenres(genreSlugs: List<String>, pageSize: Int = 40): List<Game>
}
