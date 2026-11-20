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

internal fun requireUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("You are not logged in.")

internal fun userDoc(uid: String = requireUid()) = db.collection("users").document(uid)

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

    fun remember(uid: String, username: String) {
        this.uid = uid
        name = username
    }

    fun clear() {
        uid = null
        name = null
    }

    suspend fun username(): String {
        val current = requireUid()
        name?.takeIf { uid == current }?.let { return it }
        val username = userDoc(current).get().await().getString("username") ?: ""
        remember(current, username)
        return username
    }
}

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
