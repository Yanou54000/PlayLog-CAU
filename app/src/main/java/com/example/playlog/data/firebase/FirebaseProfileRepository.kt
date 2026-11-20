package com.example.playlog.data.firebase

import com.example.playlog.data.ProfileRepository
import com.example.playlog.model.UserProfile

class FirebaseProfileRepository : ProfileRepository {
    override suspend fun getProfile(uid: String): UserProfile? {
        val doc = userDoc(uid).get().await()
        val email = if (uid == auth.currentUser?.uid) auth.currentUser?.email.orEmpty() else ""
        return doc.data?.let { Mapping.profileFromMap(uid, it).copy(email = email) }
    }

    override suspend fun updateProfile(bio: String, favoriteGenres: List<String>) {
        userDoc().update(mapOf("bio" to bio.trim(), "favoriteGenres" to favoriteGenres)).await()
    }
}
