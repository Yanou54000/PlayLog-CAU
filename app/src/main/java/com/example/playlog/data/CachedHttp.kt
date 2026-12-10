package com.example.playlog.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * GET client shared by the catalog sources. Answers are kept in memory while the app runs, so the same
 * request is only sent once.
 *
 * @param sourceName name of the API, used in error messages
 */
class CachedHttp(private val sourceName: String) {
    private val cache = ConcurrentHashMap<String, String>()

    /**
     * Sends a GET request on a background thread. Throws an IOException if the answer is not HTTP 200.
     *
     * @param url address of the API
     * @param params query parameters, encoded for the URL
     * @return the body of the answer
     */
    suspend fun get(url: String, vararg params: Pair<String, Any>): String = withContext(Dispatchers.IO) {
        val query = params.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v.toString(), "UTF-8") }
        val address = if (query.isEmpty()) url else "$url?$query"
        cache[address]?.let { return@withContext it }
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "PlayLog")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("$sourceName request failed (HTTP $code)")
            connection.inputStream.bufferedReader().use { it.readText() }.also { cache[address] = it }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000
    }
}
