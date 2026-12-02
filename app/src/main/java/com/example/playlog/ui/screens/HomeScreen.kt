package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.Game
import com.example.playlog.model.Recommendation
import com.example.playlog.recommendation.RecommendationService
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.GameCard
import com.example.playlog.ui.components.GameRow
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.SectionTitle
import com.example.playlog.ui.components.gameSubtitle
import kotlinx.coroutines.CancellationException

/**
 * Home tab: recommendations and popular games. They load apart, so one failing does not hide the other.
 *
 * @param onOpenGame called with the game id when a game is tapped
 */
@Composable
fun HomeScreen(onOpenGame: (Int) -> Unit) {
    var recs by remember { mutableStateOf<List<Recommendation>?>(null) }
    var recsError by remember { mutableStateOf<String?>(null) }
    var recsRetry by remember { mutableIntStateOf(0) }
    var popular by remember { mutableStateOf<List<Game>?>(null) }
    var popularError by remember { mutableStateOf<String?>(null) }
    var popularRetry by remember { mutableIntStateOf(0) }

    LaunchedEffect(recsRetry) {
        recs = null
        recsError = null
        try {
            recs = RecommendationService.recommendationsForCurrentUser()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recsError = e.message ?: "Could not load recommendations"
        }
    }
    LaunchedEffect(popularRetry) {
        popular = null
        popularError = null
        try {
            popular = AppContainer.catalog.popular()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            popularError = e.message ?: "Could not load popular games"
        }
    }

    Scaffold(topBar = { PlayLogTopBar("PlayLog") }) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { SectionTitle("Recommended for you") }
            item {
                val list = recs
                val recsErrorText = recsError
                when {
                    recsErrorText != null -> ErrorBox(recsErrorText, onRetry = { recsRetry++ })
                    list == null -> LoadingBox()
                    list.isEmpty() -> EmptyBox("Add games to your library to get recommendations.")
                    else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(list, key = { it.game.id }) { rec ->
                            GameCard(rec.game, rec.reason, onClick = { onOpenGame(rec.game.id) })
                        }
                    }
                }
            }
            item { SectionTitle("Popular games") }
            val games = popular
            val popularErrorText = popularError
            when {
                popularErrorText != null -> item { ErrorBox(popularErrorText, onRetry = { popularRetry++ }) }
                games == null -> item { LoadingBox() }
                games.isEmpty() -> item { EmptyBox("No games found.") }
                else -> items(games, key = { it.id }) { game ->
                    GameRow(game.name, game.imageUrl, gameSubtitle(game), onClick = { onOpenGame(game.id) })
                }
            }
        }
    }
}
