package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import com.example.playlog.ui.components.ListDialog
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import kotlinx.coroutines.CancellationException

/**
 * Lists of the user: create, edit and delete them.
 *
 * @param onBack called when the back arrow is tapped
 * @param onOpenList called with the list id when a list is tapped
 */
@Composable
fun ListsScreen(onBack: () -> Unit, onOpenList: (String) -> Unit) {
    var lists by remember { mutableStateOf<List<GameList>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GameList?>(null) }
    var deleting by remember { mutableStateOf<GameList?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(retry) {
        lists = null
        error = null
        try {
            lists = AppContainer.lists.getLists().sortedByDescending { it.updatedAt }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your lists"
        }
    }

    Scaffold(topBar = {
        PlayLogTopBar("My lists", onBack = onBack, actions = {
            TextButton(onClick = { creating = true }) { Text("New list") }
        })
    }) { padding ->
        val l = lists
        val errorText = error
        when {
            errorText != null -> ErrorBox(errorText, onRetry = { retry++ }, Modifier.padding(padding))
            l == null -> LoadingBox(Modifier.padding(padding))
            l.isEmpty() -> EmptyBox("No lists yet. Tap \"New list\" to create one.", Modifier.padding(padding))
            else -> LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(l, key = { it.id }) { list ->
                    ListCard(
                        list,
                        onOpen = { onOpenList(list.id) },
                        onEdit = { editing = list },
                        onDelete = { deleting = list }
                    )
                }
            }
        }
    }

    if (creating) {
        ListDialog("New list", "", "", onDismiss = { creating = false }) { name, description ->
            scope.launchWithToast(context) {
                AppContainer.lists.createList(name, description)
                creating = false
                showToast(context, "List created")
                retry++
            }
        }
    }
    editing?.let { list ->
        ListDialog("Edit list", list.name, list.description, onDismiss = { editing = null }) { name, description ->
            scope.launchWithToast(context) {
                AppContainer.lists.updateList(list.id, name, description)
                editing = null
                showToast(context, "List saved")
                retry++
            }
        }
    }
    deleting?.let { list ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${list.name}\"?") },
            text = { Text("The list is removed. The games stay in your library.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launchWithToast(context) {
                        AppContainer.lists.deleteList(list.id)
                        deleting = null
                        showToast(context, "List deleted")
                        retry++
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

/**
 * One list with Edit and Delete buttons.
 *
 * @param list the list
 * @param onOpen called when the card is tapped
 * @param onEdit called when Edit is tapped
 * @param onDelete called when Delete is tapped
 */
@Composable
private fun ListCard(list: GameList, onOpen: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp)) {
            Text(list.name, style = MaterialTheme.typography.titleMedium)
            if (list.description.isNotBlank()) Text(list.description, style = MaterialTheme.typography.bodyMedium)
            Text(if (list.items.size == 1) "1 game" else "${list.items.size} games", style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
