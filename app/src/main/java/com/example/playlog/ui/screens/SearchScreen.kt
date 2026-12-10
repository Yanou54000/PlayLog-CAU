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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.Game
import com.example.playlog.model.Genres
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.GameRow
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.gameSubtitle
import kotlinx.coroutines.CancellationException

/**
 * Search tab: find a game on Steam, GOG or FreeToGame by its name, or browse the popular games of one genre. The last search
 * is still there when coming back from a game page.
 *
 * @param onOpenGame called with the game id when a game is tapped
 */
@Composable
fun SearchScreen(onOpenGame: (Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<Game>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(submitted, genre, retry) {
        val slug = genre
        if (slug == null && submitted.isBlank()) return@LaunchedEffect
        results = null
        error = null
        try {
            results = if (slug != null) {
                AppContainer.catalog.gamesByGenres(listOf(slug))
            } else {
                AppContainer.catalog.search(submitted)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Search failed"
        }
    }

    /** Runs the search and hides the keyboard. Searching the same text again retries it. */
    fun submit() {
        if (query.isBlank()) return
        keyboard?.hide()
        genre = null
        if (query.trim() == submitted) retry++ else submitted = query.trim()
    }

    /**
     * Shows the popular games of a genre instead of the search results.
     *
     * @param slug slug of the chosen genre
     */
    fun browse(slug: String) {
        keyboard?.hide()
        query = ""
        submitted = ""
        genre = slug
    }

    Scaffold(topBar = { PlayLogTopBar("Search") }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Game name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { submit() }, enabled = query.isNotBlank()) { Text("Search") }
            }
            GenrePicker(
                selected = genre,
                onPick = { browse(it) },
                onClear = { genre = null },
                modifier = Modifier.padding(top = 8.dp)
            )
            val list = results
            val errorText = error
            val selected = genre
            when {
                selected == null && submitted.isBlank() -> EmptyBox("Type a game name, or pick a genre.")
                errorText != null -> ErrorBox(errorText, onRetry = { retry++ })
                list == null -> LoadingBox()
                list.isEmpty() && selected != null -> EmptyBox("No games found for ${Genres.nameOf(selected)}.")
                list.isEmpty() -> EmptyBox("No games found for \"$submitted\".")
                else -> LazyColumn(
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(list, key = { it.id }) { game ->
                        GameRow(game.name, game.imageUrl, gameSubtitle(game), onClick = { onOpenGame(game.id) })
                    }
                }
            }
        }
    }
}

/**
 * Genre button that opens the list of genres, with a Clear button once a genre is chosen.
 *
 * @param selected slug of the chosen genre, or null
 * @param onPick called with the slug of the genre the user picks
 * @param onClear called when Clear is tapped
 * @param modifier modifier of the row
 */
@Composable
private fun GenrePicker(selected: String?, onPick: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton(onClick = { open = true }) {
                Text(if (selected == null) "Browse by genre ▾" else "Genre: ${Genres.nameOf(selected)} ▾")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Genres.ALL.forEach { g ->
                    DropdownMenuItem(text = { Text(g.name) }, onClick = {
                        open = false
                        onPick(g.slug)
                    })
                }
            }
        }
        if (selected != null) TextButton(onClick = onClear) { Text("Clear") }
    }
}
