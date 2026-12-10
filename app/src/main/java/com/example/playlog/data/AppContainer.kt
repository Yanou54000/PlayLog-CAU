package com.example.playlog.data

import com.example.playlog.data.firebase.FirebaseAuthRepository
import com.example.playlog.data.firebase.FirebaseFriendRepository
import com.example.playlog.data.firebase.FirebaseLibraryRepository
import com.example.playlog.data.firebase.FirebaseListRepository
import com.example.playlog.data.firebase.FirebaseProfileRepository
import com.example.playlog.data.firebase.FirebaseReviewRepository
import com.example.playlog.data.steam.SteamCatalogRepository

object AppContainer {
    var auth: AuthRepository = FirebaseAuthRepository()
    var profiles: ProfileRepository = FirebaseProfileRepository()
    var library: LibraryRepository = FirebaseLibraryRepository()
    var reviews: ReviewRepository = FirebaseReviewRepository()
    var lists: ListRepository = FirebaseListRepository()
    var friends: FriendRepository = FirebaseFriendRepository()
    val catalog: CatalogRepository by lazy { SteamCatalogRepository() }
}
