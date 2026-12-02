package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.GameList
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.GameRow
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import kotlinx.coroutines.CancellationException

/**
 * Games of one list, each with a Remove button.
 *
 * @param listId id of the list
 * @param onBack called when the back arrow is tapped
 * @param onOpenGame called with the game id when a game is tapped
 */
@Composable
fun ListDetailScreen(listId: String, onBack: () -> Unit, onOpenGame: (Int) -> Unit) {
    var list by remember { mutableStateOf<GameList?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(listId, retry) {
        list = null
        error = null
        try {
            list = AppContainer.lists.getList(listId) ?: throw IllegalStateException("This list no longer exists")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load the list"
        }
    }

    Scaffold(topBar = { PlayLogTopBar(list?.name ?: "List", onBack = onBack) }) { padding ->
        val l = list
        val errorText = error
        when {
            errorText != null -> ErrorBox(errorText, onRetry = { retry++ }, Modifier.padding(padding))
            l == null -> LoadingBox(Modifier.padding(padding))
            else -> LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (l.description.isNotBlank()) {
                    item { Text(l.description, style = MaterialTheme.typography.bodyLarge) }
                }
                if (l.items.isEmpty()) {
                    item { EmptyBox("No games yet. Add one from a game's page.") }
                }
                items(l.items, key = { it.gameId }) { item ->
                    GameRow(item.gameName, item.imageUrl, "", onClick = { onOpenGame(item.gameId) }) {
                        TextButton(onClick = {
                            scope.launchWithToast(context) {
                                AppContainer.lists.removeGame(l.id, item.gameId)
                                list = l.copy(items = l.items.filter { it.gameId != item.gameId })
                                showToast(context, "Removed from list")
                            }
                        }) { Text("Remove") }
                    }
                }
            }
        }
    }
}
