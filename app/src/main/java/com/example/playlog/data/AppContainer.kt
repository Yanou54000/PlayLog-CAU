package com.example.playlog.data

import com.example.playlog.data.firebase.FirebaseAuthRepository
import com.example.playlog.data.firebase.FirebaseLibraryRepository
import com.example.playlog.data.firebase.FirebaseProfileRepository

object AppContainer {
    val auth: AuthRepository by lazy { FirebaseAuthRepository() }
    val profiles: ProfileRepository by lazy { FirebaseProfileRepository() }
    val library: LibraryRepository by lazy { FirebaseLibraryRepository() }
}
