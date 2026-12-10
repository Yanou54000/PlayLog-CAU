package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.playlog.R
import com.example.playlog.data.AppContainer
import com.example.playlog.model.Game
import com.example.playlog.model.GameList
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.model.ListItem
import com.example.playlog.model.Review
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.EqualChips
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.NetworkImage
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.SectionTitle
import com.example.playlog.ui.components.StarRating
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import kotlinx.coroutines.CancellationException

/**
 * Game page: info, status in the library, stars, review, lists and the reviews of other players.
 * Reviews written by friends come first, with a Friend badge.
 *
 * @param gameId catalog id of the game (see GameSource)
 * @param onBack called when the back arrow is tapped
 */
@Composable
fun GameDetailScreen(gameId: Int, onBack: () -> Unit) {
    var game by remember { mutableStateOf<Game?>(null) }
    var entry by remember { mutableStateOf<LibraryEntry?>(null) }
    var myReview by remember { mutableStateOf<Review?>(null) }
    var reviews by remember { mutableStateOf<List<Review>>(emptyList()) }
    var friendIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reviewText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var showListDialog by remember { mutableStateOf(false) }
    var inLists by remember { mutableStateOf(false) }
    var listsVersion by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(gameId, retry) {
        game = null
        error = null
        try {
            val details = AppContainer.catalog.gameDetails(gameId)
            entry = AppContainer.library.getEntry(gameId)
            myReview = AppContainer.reviews.myReview(gameId)
            reviewText = myReview?.text ?: ""
            reviews = AppContainer.reviews.reviewsForGame(gameId)
            friendIds = AppContainer.friends.getFriends().map { it.uid }.toSet()
            game = details
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load the game"
        }
    }

    LaunchedEffect(gameId, listsVersion) {
        inLists = try {
            AppContainer.lists.getLists().any { list -> list.items.any { it.gameId == gameId } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    Scaffold(topBar = { PlayLogTopBar(game?.name ?: "Game", onBack = onBack) }) { padding ->
        val g = game
        val errorText = error
        when {
            errorText != null -> ErrorBox(errorText, onRetry = { retry++ }, Modifier.padding(padding))
            g == null -> LoadingBox(Modifier.padding(padding))
            else -> Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
                NetworkImage(g.imageUrl, Modifier.fillMaxWidth().height(220.dp))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GameInfo(g, inLists, onHeart = { showListDialog = true })
                    if (g.description.isNotBlank()) {
                        SectionTitle("About")
                        Text(g.description, style = MaterialTheme.typography.bodyMedium)
                    }

                    SectionTitle("My library")
                    StatusSelector(
                        status = entry?.status,
                        onSelect = { status ->
                            val newEntry = entry?.copy(status = status, updatedAt = System.currentTimeMillis())
                                ?: newEntry(g, status)
                            scope.launchWithToast(context) {
                                AppContainer.library.saveEntry(newEntry)
                                entry = newEntry
                                showToast(context, "Marked as ${status.label}")
                            }
                        },
                        onRemove = {
                            scope.launchWithToast(context) {
                                AppContainer.library.removeEntry(g.id)
                                entry = null
                                myReview = null
                                reviewText = ""
                                reviews = AppContainer.reviews.reviewsForGame(g.id)
                                showToast(context, "Removed from library")
                            }
                        }
                    )

                    SectionTitle("My rating")
                    StarRating(entry?.rating ?: 0, size = 36.sp, onRate = { rating ->
                        val newEntry = entry?.copy(rating = rating, updatedAt = System.currentTimeMillis())
                            ?: newEntry(g, GameStatus.COMPLETED).copy(rating = rating)
                        scope.launchWithToast(context) {
                            AppContainer.library.saveEntry(newEntry)
                            entry = newEntry
                            myReview = myReview?.copy(rating = rating)
                            reviews = AppContainer.reviews.reviewsForGame(g.id)
                            showToast(context, "Rated $rating/5")
                        }
                    })

                    SectionTitle("My review")
                    ReviewEditor(
                        text = reviewText,
                        onTextChange = { reviewText = it },
                        hasReview = myReview != null,
                        onSave = {
                            val rating = entry?.rating ?: 0
                            if (rating == 0) {
                                showToast(context, "Rate the game before writing a review")
                            } else {
                                scope.launchWithToast(context) {
                                    AppContainer.reviews.saveReview(g.id, g.name, rating, reviewText.trim())
                                    myReview = AppContainer.reviews.myReview(g.id)
                                    reviews = AppContainer.reviews.reviewsForGame(g.id)
                                    showToast(context, "Review saved")
                                }
                            }
                        },
                        onDelete = {
                            scope.launchWithToast(context) {
                                AppContainer.reviews.deleteReview(g.id)
                                myReview = null
                                reviewText = ""
                                reviews = AppContainer.reviews.reviewsForGame(g.id)
                                showToast(context, "Review deleted")
                            }
                        }
                    )

                    SectionTitle("Community reviews")
                    if (reviews.isEmpty()) EmptyBox("No reviews yet.")
                    reviews.sortedByDescending { it.userId in friendIds }.forEach {
                        ReviewCard(it, isFriend = it.userId in friendIds)
                    }
                }
            }
        }
    }

    val g = game
    if (showListDialog && g != null) {
        AddToListDialog(g, onDismiss = {
            showListDialog = false
            listsVersion++
        })
    }
}

/**
 * Builds a library entry for a game that is not rated yet.
 *
 * @param game the game
 * @param status its status
 * @return the entry
 */
private fun newEntry(game: Game, status: GameStatus) = LibraryEntry(
    gameId = game.id,
    gameName = game.name,
    imageUrl = game.imageUrl,
    genres = game.genres.map { it.slug },
    status = status
)

/**
 * Name of a game with its heart, then its release date, genres, platforms, store and user score.
 *
 * @param game the game
 * @param inLists true when the game is in at least one list of the user, which fills the heart
 * @param onHeart called when the heart is tapped
 */
@Composable
private fun GameInfo(game: Game, inLists: Boolean, onHeart: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(game.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = onHeart) {
            Icon(
                painterResource(if (inLists) R.drawable.ic_heart_filled else R.drawable.ic_heart),
                contentDescription = "Add to a list",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
    game.released?.let { Text("Released: $it", style = MaterialTheme.typography.bodyMedium) }
    if (game.genres.isNotEmpty()) {
        Text("Genres: " + game.genres.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodyMedium)
    }
    if (game.platforms.isNotEmpty()) {
        Text("Platforms: " + game.platforms.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
    }
    Text("Store: ${game.source.label}", style = MaterialTheme.typography.bodyMedium)
    if (game.rating > 0) {
        Text("${game.source.label} user score: %.1f / 5".format(game.rating), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Want to Play, Playing and Completed buttons of the same size, with Remove from library.
 *
 * @param status current status, null when the game is not in the library
 * @param onSelect called with the chosen status
 * @param onRemove called when Remove from library is tapped
 */
@Composable
private fun StatusSelector(
    status: GameStatus?,
    onSelect: (GameStatus) -> Unit,
    onRemove: () -> Unit
) {
    EqualChips(GameStatus.entries.map { it.label }, selected = listOfNotNull(status?.label), onClick = { label ->
        GameStatus.entries.find { it.label == label }?.let(onSelect)
    })
    if (status != null) TextButton(onClick = onRemove) { Text("Remove from library") }
}

/**
 * Text field to write, save or delete the review of the user.
 *
 * @param text text in the field
 * @param onTextChange called on each change of the text
 * @param hasReview true when a review is already saved, which shows Delete
 * @param onSave called when Save is tapped
 * @param onDelete called when Delete is tapped
 */
@Composable
private fun ReviewEditor(
    text: String,
    onTextChange: (String) -> Unit,
    hasReview: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        label = { Text("What did you think?") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        Button(onClick = onSave, enabled = text.isNotBlank()) { Text(if (hasReview) "Update review" else "Save review") }
        if (hasReview) OutlinedButton(onClick = onDelete) { Text("Delete") }
    }
}

/**
 * One review with its author, its stars and its text.
 *
 * @param review the review
 * @param isFriend true when the author is a friend, which adds a Friend badge next to the name
 */
@Composable
private fun ReviewCard(review: Review, isFriend: Boolean) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(review.userName, style = MaterialTheme.typography.titleSmall)
                if (isFriend) FriendBadge()
                StarRating(review.rating, size = 14.sp)
            }
            Text(review.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Small "Friend" box shown next to the name of a friend. */
@Composable
private fun FriendBadge() {
    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Text(
            "Friend",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Dialog with the lists of the user. Tapping a list adds the game to it, or takes it out when it is already
 * there. A field at the bottom creates a new list with the game in it.
 *
 * @param game the game to add
 * @param onDismiss called when the dialog closes
 */
@Composable
private fun AddToListDialog(game: Game, onDismiss: () -> Unit) {
    var lists by remember { mutableStateOf<List<GameList>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var newName by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(retry) {
        lists = null
        error = null
        try {
            lists = AppContainer.lists.getLists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your lists"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to a list") },
        text = {
            val l = lists
            val errorText = error
            when {
                errorText != null -> ErrorBox(errorText, onRetry = { retry++ })
                l == null -> LoadingBox()
                else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (l.isEmpty()) Text("You have no list yet. Create one:")
                    l.forEach { list ->
                        val inside = list.items.any { it.gameId == game.id }
                        TextButton(onClick = {
                            scope.launchWithToast(context) {
                                if (inside) {
                                    AppContainer.lists.removeGame(list.id, game.id)
                                    showToast(context, "Removed from ${list.name}")
                                } else {
                                    AppContainer.lists.addGame(list.id, ListItem(game.id, game.name, game.imageUrl))
                                    showToast(context, "Added to ${list.name}")
                                }
                                onDismiss()
                            }
                        }) { Text(if (inside) "♥ ${list.name}" else list.name) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("New list") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            scope.launchWithToast(context) {
                                val id = AppContainer.lists.createList(newName.trim(), "")
                                AppContainer.lists.addGame(id, ListItem(game.id, game.name, game.imageUrl))
                                showToast(context, "Added to ${newName.trim()}")
                                onDismiss()
                            }
                        }, enabled = newName.isNotBlank()) { Text("Create") }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
