package com.example.playlog.data.firebase

import com.example.playlog.data.ProfileRepository
import com.example.playlog.model.UserProfile

class FirebaseProfileRepository : ProfileRepository {
    override suspend fun getProfile(uid: String): UserProfile? {
        return userDoc(uid).get().await().data?.let { Mapping.profileFromMap(uid, it) }
    }

    override suspend fun updateProfile(favoriteGenres: List<String>) {
        userDoc().update(mapOf("favoriteGenres" to favoriteGenres)).await()
    }
}
