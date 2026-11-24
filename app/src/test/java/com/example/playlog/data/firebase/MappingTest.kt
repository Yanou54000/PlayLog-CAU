package com.example.playlog.data.firebase

import com.example.playlog.model.ActivityType
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.RequestStatus
import com.example.playlog.model.Review
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MappingTest {
    private val entry = LibraryEntry(3498, "GTA V", null, listOf("action"), GameStatus.PLAYING, 0, 10L)

    @Test
    fun usernameRules() {
        assertNull(Mapping.usernameError("yanis_42"))
        assertNotNull(Mapping.usernameError("ab"))
        assertNotNull(Mapping.usernameError("a".repeat(21)))
        assertNotNull(Mapping.usernameError("bad name"))
        assertNotNull(Mapping.usernameError("élodie"))
    }

    @Test
    fun entryRoundTripWithFirestoreLongs() {
        val stored = Mapping.entryToMap(entry).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals("PLAYING", stored["status"])
        assertEquals(entry, Mapping.entryFromMap(stored))
    }

    @Test
    fun reviewRoundTrip() {
        val review = Review("u1", "yanis", 1, "Hades", 5, "Great", 42L)
        assertEquals(review, Mapping.reviewFromMap(Mapping.reviewToMap(review)))
    }

    @Test
    fun listItemsReadFromArrayOfMaps() {
        val list = Mapping.listFromMap(
            "l1",
            mapOf("name" to "Faves", "items" to listOf(mapOf("gameId" to 7L, "gameName" to "Celeste"), "junk"))
        )
        assertEquals(1, list.items.size)
        assertEquals(7, list.items[0].gameId)
    }

    @Test
    fun activityForSave() {
        assertEquals(ActivityType.STATUS to "Playing", Mapping.activityForSave(null, entry))
        assertNull(Mapping.activityForSave(entry, entry))
        val rated = entry.copy(rating = 4)
        assertEquals(ActivityType.RATING to "4", Mapping.activityForSave(entry, rated))
        val completed = entry.copy(status = GameStatus.COMPLETED)
        assertEquals(ActivityType.STATUS to "Completed", Mapping.activityForSave(entry, completed))
    }

    @Test
    fun friendRequestRoundTrip() {
        val request = FriendRequest("u1", "yanis", "u2", "luc", RequestStatus.ACCEPTED, 42L)
        val stored = Mapping.requestToMap(request)
        assertEquals("ACCEPTED", stored["status"])
        assertEquals(request, Mapping.requestFromMap(stored))
        assertEquals("u1_u2", request.id)
    }

    @Test
    fun friendRequestWithoutStatusIsSkipped() {
        assertNull(Mapping.requestFromMap(mapOf("fromUid" to "u1", "toUid" to "u2")))
    }

    @Test
    fun friendIsTheOtherUser() {
        val request = FriendRequest("u1", "yanis", "u2", "luc", RequestStatus.ACCEPTED)
        assertEquals(Friend("u2", "luc"), Mapping.friendOf(request, "u1"))
        assertEquals(Friend("u1", "yanis"), Mapping.friendOf(request, "u2"))
    }

    @Test
    fun loginEmailIgnoresCaseAndSpaces() {
        assertEquals("yanis_2@playlog.example.com", Mapping.loginEmail(" Yanis_2 "))
    }
}
