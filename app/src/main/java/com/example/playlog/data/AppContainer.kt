package com.example.playlog.data

import com.example.playlog.data.firebase.FirebaseAuthRepository
import com.example.playlog.data.firebase.FirebaseFriendRepository
import com.example.playlog.data.firebase.FirebaseLibraryRepository
import com.example.playlog.data.firebase.FirebaseListRepository
import com.example.playlog.data.firebase.FirebaseProfileRepository
import com.example.playlog.data.firebase.FirebaseReviewRepository
import com.example.playlog.data.steam.SteamCatalogRepository

object AppContainer {
    val auth: AuthRepository by lazy { FirebaseAuthRepository() }
    val profiles: ProfileRepository by lazy { FirebaseProfileRepository() }
    val library: LibraryRepository by lazy { FirebaseLibraryRepository() }
    val reviews: ReviewRepository by lazy { FirebaseReviewRepository() }
    val lists: ListRepository by lazy { FirebaseListRepository() }
    val friends: FriendRepository by lazy { FirebaseFriendRepository() }
    val catalog: CatalogRepository by lazy { SteamCatalogRepository() }
}
