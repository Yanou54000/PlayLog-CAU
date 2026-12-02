package com.example.playlog.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playlog.model.Game

/**
 * Writes the info line of a game, for example "2020 · Action, RPG · ★ 4.6". Missing parts are skipped.
 *
 * @param game the game
 * @return the line
 */
fun gameSubtitle(game: Game): String {
    val year = game.released?.take(4)
    val genres = game.genres.joinToString(", ") { it.name }
    val rating = if (game.rating > 0) "★ %.1f".format(game.rating) else null
    return listOfNotNull(year, genres.ifBlank { null }, rating).joinToString(" · ")
}

/**
 * Row with the cover, the title and a subtitle of a game.
 *
 * @param title name of the game
 * @param imageUrl address of the cover, or null
 * @param subtitle line under the title
 * @param onClick called when the row is tapped
 * @param modifier modifier of the row
 * @param trailing optional content on the right, like a Remove button
 */
@Composable
fun GameRow(
    title: String,
    imageUrl: String?,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NetworkImage(imageUrl, Modifier.size(width = 96.dp, height = 64.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/**
 * Card used in the horizontal rows of the home screen.
 *
 * @param game the game
 * @param caption line under the name
 * @param onClick called when the card is tapped
 * @param modifier modifier of the card
 */
@Composable
fun GameCard(game: Game, caption: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.width(180.dp)) {
        NetworkImage(game.imageUrl, Modifier.fillMaxWidth().size(height = 110.dp, width = 180.dp))
        Column(Modifier.padding(8.dp)) {
            Text(game.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
