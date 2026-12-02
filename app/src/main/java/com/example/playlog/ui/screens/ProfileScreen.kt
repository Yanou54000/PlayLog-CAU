package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.Genres
import com.example.playlog.model.UserProfile
import com.example.playlog.ui.components.EqualChips
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.SectionTitle
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import kotlinx.coroutines.CancellationException

/**
 * Profile tab: counters, favourite genres and Log out.
 *
 * @param onLoggedOut called once the user is logged out
 */
@Composable
fun ProfileScreen(onLoggedOut: () -> Unit) {
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var libraryCount by remember { mutableIntStateOf(0) }
    var reviewCount by remember { mutableIntStateOf(0) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(retry) {
        profile = null
        error = null
        try {
            val uid = AppContainer.auth.currentUserId ?: throw IllegalStateException("You are not logged in")
            val p = AppContainer.profiles.getProfile(uid) ?: throw IllegalStateException("Profile not found")
            libraryCount = AppContainer.library.getLibrary().size
            reviewCount = AppContainer.reviews.reviewsByUser(uid).size
            genres = p.favoriteGenres.filter { slug -> Genres.ALL.any { it.slug == slug } }
            profile = p
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your profile"
        }
    }

    val logOut = {
        AppContainer.auth.logOut()
        onLoggedOut()
    }

    Scaffold(topBar = { PlayLogTopBar("Profile") }) { padding ->
        val p = profile
        val errorText = error
        when {
            errorText != null -> Column(Modifier.padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                ErrorBox(errorText, onRetry = { retry++ })
                OutlinedButton(onClick = logOut) { Text("Log out") }
            }
            p == null -> LoadingBox(Modifier.padding(padding))
            else -> Column(
                Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(p.username, style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Counter("Games", libraryCount, Modifier.weight(1f))
                    Counter("Reviews", reviewCount, Modifier.weight(1f))
                }
                SectionTitle("Favourite genres")
                EqualChips(
                    labels = Genres.ALL.map { it.name },
                    selected = Genres.ALL.filter { it.slug in genres }.map { it.name },
                    onClick = { name ->
                        val slug = Genres.ALL.first { it.name == name }.slug
                        genres = if (slug in genres) genres - slug else genres + slug
                    },
                    columns = 2
                )
                Button(onClick = {
                    scope.launchWithToast(context) {
                        AppContainer.profiles.updateProfile(genres)
                        showToast(context, "Profile saved")
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
                OutlinedButton(onClick = logOut, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Text("Log out")
                }
            }
        }
    }
}

/**
 * A number with its label, like the number of games.
 *
 * @param label text under the number
 * @param value the number
 * @param modifier modifier of the counter
 */
@Composable
private fun Counter(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
