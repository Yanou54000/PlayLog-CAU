package com.example.playlog.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.playlog.ui.theme.Gold

/**
 * Five stars.
 *
 * @param rating number of stars, 0 when not rated
 * @param modifier modifier of the row
 * @param size size of a star
 * @param onRate called with the tapped star (1 to 5); null makes the stars read only
 */
@Composable
fun StarRating(
    rating: Int,
    modifier: Modifier = Modifier,
    size: TextUnit = 28.sp,
    onRate: ((Int) -> Unit)? = null
) {
    Row(modifier) {
        for (star in 1..5) {
            val starModifier = if (onRate != null) {
                Modifier.clickable { onRate(star) }.padding(horizontal = 2.dp)
            } else {
                Modifier
            }
            Text(
                text = if (star <= rating) "★" else "☆",
                fontSize = size,
                color = Gold,
                modifier = starModifier
            )
        }
    }
}

/**
 * Writes a rating as text, for example "★★★☆☆".
 *
 * @param rating number of stars, 0 to 5
 * @return five characters
 */
fun starsText(rating: Int): String = "★".repeat(rating) + "☆".repeat(5 - rating)
