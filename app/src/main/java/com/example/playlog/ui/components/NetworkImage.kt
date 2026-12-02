package com.example.playlog.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val imageCache = object : LruCache<String, Bitmap>(20 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
}

/**
 * Downloads an image on a background thread.
 *
 * @param url address of the image
 * @return the image, or null if the download fails
 */
private suspend fun downloadBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            connection.disconnect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

/**
 * Shows an image from the internet, with a grey box while it loads or if it fails. Images stay in a memory
 * cache of about 20 MB.
 *
 * @param url address of the image, or null
 * @param modifier size and shape of the image
 */
@Composable
fun NetworkImage(url: String?, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = url?.let { imageCache.get(it) }, url) {
        if (url == null) {
            value = null
            return@produceState
        }
        value = imageCache.get(url) ?: downloadBitmap(url)?.also { imageCache.put(url, it) }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}
