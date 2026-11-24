package com.example.playlog.data.firebase

import com.example.playlog.data.AuthRepository
import com.example.playlog.model.UserProfile
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

class FirebaseAuthRepository : AuthRepository {
    override val currentUserId: String? get() = auth.currentUser?.uid

    override suspend fun signUp(username: String, password: String) {
        val name = username.trim()
        Mapping.usernameError(name)?.let { throw IllegalArgumentException(it) }
        if (password.length < 6) throw IllegalArgumentException("Password must be at least 6 characters.")
        val user = readable { auth.createUserWithEmailAndPassword(Mapping.loginEmail(name), password).await() }.user
            ?: throw IllegalStateException("Sign up failed.")
        try {
            val reserved = db.collection("usernames").document(name.lowercase())
            if (reserved.get().await().exists()) throw IllegalArgumentException("Username \"$name\" is already taken.")
            db.batch()
                .set(reserved, mapOf("uid" to user.uid))
                .set(userDoc(user.uid), Mapping.profileToMap(UserProfile(user.uid, name)))
                .commit().await()
            CurrentUser.remember(user.uid, name)
        } catch (e: Exception) {
            runCatching { user.delete().await() }
            auth.signOut()
            throw e
        }
    }

    override suspend fun logIn(username: String, password: String) {
        if (username.isBlank() || password.isEmpty()) throw IllegalArgumentException("Enter your username and password.")
        readable { auth.signInWithEmailAndPassword(Mapping.loginEmail(username), password).await() }
        CurrentUser.clear()
    }

    override fun logOut() {
        auth.signOut()
        CurrentUser.clear()
    }

    /**
     * Runs a Firebase Auth call and turns its errors into messages a user can understand.
     *
     * @param block the call to run
     * @return the result of the call
     */
    private suspend fun <T> readable(block: suspend () -> T): T = try {
        block()
    } catch (e: FirebaseAuthWeakPasswordException) {
        throw IllegalArgumentException("Password must be at least 6 characters.", e)
    } catch (e: FirebaseAuthUserCollisionException) {
        throw IllegalArgumentException("This username is already taken.", e)
    } catch (e: FirebaseAuthInvalidUserException) {
        throw IllegalArgumentException("No account with this username.", e)
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        throw IllegalArgumentException("Wrong username or password.", e)
    } catch (e: FirebaseNetworkException) {
        throw IllegalStateException("No network connection.", e)
    }
}
