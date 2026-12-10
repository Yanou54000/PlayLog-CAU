package com.example.playlog.data.firebase

import com.example.playlog.model.ActivityItem
import com.example.playlog.model.ActivityType
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
internal val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

/**
 * Gives the id of the logged-in user. Throws if nobody is logged in.
 *
 * @return the user id
 */
internal fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("You are not logged in.")

/**
 * Gives the Firestore document of a user.
 *
 * @param uid id of the user, the logged-in user by default
 * @return the document users/{uid}
 */
internal fun userDoc(uid: String = requireUid()) = db.collection("users").document(uid)

/**
 * Waits for a Firebase task without blocking the thread. Throws the error of the task if it fails.
 *
 * @return the result of the task
 */
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        val e = task.exception
        when {
            e != null -> cont.resumeWithException(e)
            task.isCanceled -> cont.cancel()
            else -> cont.resume(task.result)
        }
    }
}

internal object CurrentUser {
    private var uid: String? = null
    private var name: String? = null

    /**
     * Keeps the username of the logged-in user in memory.
     *
     * @param uid id of the user
     * @param username username of the user
     */
    fun remember(uid: String, username: String) {
        this.uid = uid
        name = username
    }

    /** Forgets the username kept in memory, on log in and log out. */
    fun clear() {
        uid = null
        name = null
    }

    /**
     * Gives the username of the logged-in user. Firestore is only read the first time.
     *
     * @return the username
     */
    suspend fun username(): String {
        val current = requireUid()
        name?.takeIf { uid == current }?.let { return it }
        val username = userDoc(current).get().await().getString("username") ?: ""
        remember(current, username)
        return username
    }
}

/**
 * Saves an action in the activities collection so friends see it in their feed.
 *
 * @param type kind of action
 * @param gameId catalog id of the game (see GameSource)
 * @param gameName name of the game
 * @param detail status, rating or start of the review
 */
internal suspend fun logActivity(type: ActivityType, gameId: Int, gameName: String, detail: String) {
    val item = ActivityItem(
        userId = requireUid(),
        userName = CurrentUser.username(),
        type = type,
        gameId = gameId,
        gameName = gameName,
        detail = detail,
        createdAt = System.currentTimeMillis()
    )
    db.collection("activities").add(Mapping.activityToMap(item)).await()
}
