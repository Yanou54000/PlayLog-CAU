package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.GameStatus
import com.example.playlog.model.LibraryEntry
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.EqualChips
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.GameRow
import com.example.playlog.ui.components.ListDialog
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import com.example.playlog.ui.components.starsText
import kotlinx.coroutines.CancellationException

/**
 * Library tab, with a filter on the status and, at the bottom, buttons to see the lists or create one.
 *
 * @param onOpenGame called with the game id when a game is tapped
 * @param onOpenLists called when My lists is tapped, and after a new list is created
 */
@Composable
fun LibraryScreen(onOpenGame: (Int) -> Unit, onOpenLists: () -> Unit) {
    var entries by remember { mutableStateOf<List<LibraryEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf<GameStatus?>(null) }
    var creating by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(retry) {
        entries = null
        error = null
        try {
            entries = AppContainer.library.getLibrary().sortedByDescending { it.updatedAt }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your library"
        }
    }

    Scaffold(topBar = { PlayLogTopBar("My library") }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            val all = entries
            EqualChips(
                labels = GameStatus.entries.map { it.label },
                selected = listOfNotNull(filter?.label),
                onClick = { label ->
                    val status = GameStatus.entries.first { it.label == label }
                    filter = if (filter == status) null else status
                }
            )
            val shown = all?.filter { filter == null || it.status == filter }
            if (shown != null) {
                Text(
                    if (shown.size == 1) "1 game" else "${shown.size} games",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            val errorText = error
            Box(Modifier.weight(1f)) {
            when {
                errorText != null -> ErrorBox(errorText, onRetry = { retry++ })
                shown == null -> LoadingBox()
                shown.isEmpty() -> EmptyBox(
                    if (filter == null) "Your library is empty. Find a game in Search." else "No games with this status."
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(shown, key = { it.gameId }) { entry ->
                        val stars = if (entry.rating > 0) "  ${starsText(entry.rating)}" else ""
                        GameRow(
                            entry.gameName,
                            entry.imageUrl,
                            entry.status.label + stars,
                            onClick = { onOpenGame(entry.gameId) }
                        )
                    }
                }
            }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            ) {
                OutlinedButton(onClick = onOpenLists, modifier = Modifier.weight(1f)) { Text("My lists") }
                Button(onClick = { creating = true }, modifier = Modifier.weight(1f)) { Text("Create a list") }
            }
        }
    }

    if (creating) {
        ListDialog("New list", "", "", onDismiss = { creating = false }) { name, description ->
            scope.launchWithToast(context) {
                AppContainer.lists.createList(name, description)
                creating = false
                showToast(context, "List \"$name\" created")
                onOpenLists()
            }
        }
    }
}
