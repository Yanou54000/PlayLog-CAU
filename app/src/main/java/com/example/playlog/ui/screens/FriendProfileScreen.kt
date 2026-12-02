package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.ActivityItem
import com.example.playlog.model.ActivityType
import com.example.playlog.model.GameStatus
import com.example.playlog.model.Genres
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.SectionTitle
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException

/**
 * Profile of a friend: their favourite genres, how many reviews they wrote, and what they did lately.
 * Tapping an action opens the game.
 *
 * @param uid id of the friend
 * @param username name of the friend, shown in the top bar
 * @param onBack called when the back arrow is tapped, and after the friend is removed
 * @param onOpenGame called with the game id when an action is tapped
 */
@Composable
fun FriendProfileScreen(uid: String, username: String, onBack: () -> Unit, onOpenGame: (Int) -> Unit) {
    var activity by remember { mutableStateOf<List<ActivityItem>?>(null) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var reviewCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uid, retry) {
        activity = null
        error = null
        try {
            genres = AppContainer.profiles.getProfile(uid)?.favoriteGenres.orEmpty().map(Genres::nameOf)
            reviewCount = AppContainer.reviews.reviewsByUser(uid).size
            activity = AppContainer.friends.activityOf(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load this profile"
        }
    }

    Scaffold(topBar = { PlayLogTopBar(username, onBack = onBack) }) { padding ->
        val list = activity
        val errorText = error
        when {
            errorText != null -> ErrorBox(errorText, onRetry = { retry++ }, Modifier.padding(padding))
            list == null -> LoadingBox(Modifier.padding(padding))
            else -> LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        if (reviewCount == 1) "1 review written" else "$reviewCount reviews written",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item { SectionTitle("Favourite genres") }
                item {
                    Text(
                        genres.ifEmpty { listOf("None yet") }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                item { SectionTitle("Recent activity") }
                if (list.isEmpty()) item { EmptyBox("$username has not done anything yet.") }
                items(list) { ActivityRow(it, onClick = { onOpenGame(it.gameId) }) }
                item {
                    OutlinedButton(onClick = {
                        scope.launchWithToast(context) {
                            AppContainer.friends.removeFriend(uid)
                            showToast(context, "Removed $username")
                            onBack()
                        }
                    }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) { Text("Remove friend") }
                }
            }
        }
    }
}

private val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.ENGLISH)

/**
 * Turns an activity into a sentence, for example "Luc completed Hades" or "Luc rated Hades 4/5".
 *
 * @param item the activity
 * @return the sentence
 */
private fun describe(item: ActivityItem): String {
    val who = item.userName
    val game = item.gameName
    return when (item.type) {
        ActivityType.STATUS -> {
            val status = GameStatus.entries.find {
                it.name.equals(item.detail, ignoreCase = true) || it.label.equals(item.detail, ignoreCase = true)
            }
            when (status) {
                GameStatus.COMPLETED -> "$who completed $game"
                GameStatus.PLAYING -> "$who is playing $game"
                GameStatus.WANT_TO_PLAY -> "$who wants to play $game"
                null -> "$who updated $game: ${item.detail}"
            }
        }
        ActivityType.RATING -> "$who rated $game ${item.detail}/5"
        ActivityType.REVIEW -> "$who reviewed $game: \"${item.detail}\""
    }
}

/**
 * One line of the activity feed.
 *
 * @param item the activity
 * @param onClick called when the line is tapped
 */
@Composable
private fun ActivityRow(item: ActivityItem, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(describe(item), style = MaterialTheme.typography.bodyLarge)
            Text(
                dateFormat.format(Date(item.createdAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
