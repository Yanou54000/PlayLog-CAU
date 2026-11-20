package com.example.playlog.data

import com.example.playlog.data.firebase.FirebaseAuthRepository

object AppContainer {
    val auth: AuthRepository by lazy { FirebaseAuthRepository() }
}
