package com.example.playlog

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.playlog.model.ActivityItem
import com.example.playlog.model.ActivityType
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.Review
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * One test per user journey, run through the real screens. Accounts, library, reviews, lists and friends
 * live in FakeBackend; games come from the real Steam API, so the emulator needs internet.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UserJourneysTest {
    private val backend = FakeBackend()
    private val me = backend.addUser("player_one")
    private val alex = backend.addUser("alex")
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(backend).around(compose)

    init {
        backend.addUser("luc")
        backend.currentUid = me
        backend.libraries[me] = mutableMapOf(
            STARDEW to LibraryEntry(STARDEW, "Stardew Valley", null, listOf("rpg", "simulation"), GameStatus.COMPLETED, 5)
        )
        backend.profiles[alex] = backend.profiles.getValue(alex).copy(favoriteGenres = listOf("rpg"))
        backend.reviews += Review(alex, "alex", STARDEW, "Stardew Valley", 4, "Cozy farm life")
        backend.activity += ActivityItem(alex, "alex", ActivityType.STATUS, STARDEW, "Stardew Valley", "COMPLETED", 0)
        backend.requests += FriendRequest(alex, "alex", me, "player_one")
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitForBackend(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) { compose.runOnUiThread(condition) }

    private fun selectable(label: String) = compose.onNode(hasText(label) and isSelectable())

    private fun tab(label: String) = selectable(label).performClick()

    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction())

    private fun button(text: String): SemanticsNodeInteraction =
        compose.onNode(hasText(text) and hasClickAction() and !hasSetTextAction() and !isSelectable())

    private fun back() = compose.onNodeWithContentDescription("Back").performClick()

    private fun openGame(name: String) {
        tab("Search")
        field("Game name").performTextInput(name)
        field("Game name").performImeAction()
        val result = hasText(name) and hasClickAction() and !hasSetTextAction()
        waitFor(result)
        compose.onAllNodes(result)[0].performClick()
        waitForText("My library")
    }

    @Test
    fun signUpLogOutAndLogIn() {
        tab("Profile")
        waitForText("player_one")
        button("Log out").performScrollTo().performClick()
        waitForText("Your game diary")

        button("No account? Sign up").performClick()
        field("Username").performTextInput("new_player")
        field("Password").performTextInput("secret1")
        button("Sign up").performClick()
        waitForText("Recommended for you")
        tab("Profile")
        waitForText("new_player")
        button("Log out").performScrollTo().performClick()

        field("Username").performTextInput("new_player")
        field("Password").performTextInput("wrong1")
        button("Log in").performClick()
        waitForText("Wrong username or password")
        field("Password").performTextClearance()
        field("Password").performTextInput("secret1")
        button("Log in").performClick()
        waitForText("Recommended for you")
    }

    @Test
    fun searchGameAndOpenItsPage() {
        openGame("Portal 2")
        compose.onNodeWithText("Released:", substring = true).assertExists()
        compose.onNodeWithText("Genres:", substring = true).assertExists()
        compose.onNodeWithText("About").assertExists()
    }

    @Test
    fun browseByGenre() {
        tab("Search")
        button("Browse by genre ▾").performClick()
        button("RPG").performClick()
        waitForText("Genre: RPG ▾")
        waitFor(hasText("RPG", substring = true) and hasClickAction() and !hasText("Genre:", substring = true))
    }

    @Test
    fun addGameToLibraryAndChangeStatus() {
        openGame("Portal 2")
        selectable("Want to Play").performScrollTo().performClick()
        waitForText("Remove from library")
        selectable("Playing").performScrollTo().performClick()
        waitForBackend { backend.libraries.getValue(me)[PORTAL_2]?.status == GameStatus.PLAYING }
        back()

        tab("Library")
        waitForText("2 games")
        selectable("Playing").performClick()
        waitForText("1 game")
        compose.onNodeWithText("Portal 2").assertExists()
        selectable("Playing").performClick()
        selectable("Want to Play").performClick()
        waitForText("No games with this status.")
    }

    @Test
    fun rateAndReviewGame() {
        openGame("Portal 2")
        compose.onAllNodesWithText("☆")[3].performScrollTo().performClick()
        waitForBackend { backend.libraries.getValue(me)[PORTAL_2]?.rating == 4 }
        field("What did you think?").performScrollTo().performTextInput("Great puzzles")
        button("Save review").performScrollTo().performClick()
        waitForText("Update review")
        waitFor(hasText("Great puzzles") and !hasSetTextAction())
        assertEquals(4, compose.runOnUiThread { backend.reviews.single { it.userId == me }.rating })
    }

    @Test
    fun createListAndAddGame() {
        tab("Library")
        button("Create a list").performClick()
        field("Name").performTextInput("Co-op night")
        field("Description").performTextInput("Games for Friday")
        button("Save").performClick()
        waitForText("0 games")
        back()

        openGame("Portal 2")
        compose.onNodeWithContentDescription("Add to a list").performScrollTo().performClick()
        button("Co-op night").performClick()
        waitForBackend { backend.lists.getValue(me).single().items.any { it.gameId == PORTAL_2 } }
        back()

        tab("Library")
        button("My lists").performClick()
        waitForText("Co-op night")
        button("Co-op night").performClick()
        waitForText("Portal 2")
        compose.onNodeWithText("Games for Friday").assertExists()
    }

    @Test
    fun addFriendsAndOpenTheirProfile() {
        tab("Friends")
        waitForText("alex wants to be your friend")
        button("Accept").performClick()
        waitForText("Friends (1)")

        field("Username").performTextInput("luc")
        button("Send").performClick()
        waitForText("Waiting for luc")

        button("alex").performClick()
        waitForText("Recent activity")
        compose.onNodeWithText("1 review written").assertExists()
        compose.onNodeWithText("RPG").assertExists()
        compose.onNodeWithText("alex completed Stardew Valley").assertExists()
    }

    @Test
    fun homeShowsRecommendations() {
        waitForText("Recommended for you")
        waitFor(hasText("Because you like", substring = true))
        waitFor(hasText("Popular games"))
    }

    @Test
    fun editProfileGenres() {
        tab("Profile")
        waitForText("player_one")
        compose.onNodeWithText("Games").assertExists()
        compose.onNodeWithText("Reviews").assertExists()
        selectable("Strategy").performScrollTo().performClick()
        button("Save").performScrollTo().performClick()
        waitForBackend { "strategy" in backend.profiles.getValue(me).favoriteGenres }
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val STARDEW = 413150
        const val PORTAL_2 = 620
    }
}
