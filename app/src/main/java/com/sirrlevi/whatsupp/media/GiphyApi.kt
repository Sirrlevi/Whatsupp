package com.sirrlevi.whatsupp.media

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class GiphySection(
    val searchPath: String,
    val trendingPath: String,
    val preferenceKey: String
) {
    GIFS("gifs/search", "gifs/trending", "gif_api_key"),
    STICKERS("stickers/search", "stickers/trending", "sticker_api_key")
}

internal data class GiphyMediaItem(
    val id: String,
    val title: String,
    val mediaUrl: String,
    val previewUrl: String,
    val aspectRatio: Float,
    val analyticsOnLoad: String?,
    val analyticsOnClick: String?,
    val analyticsOnSend: String?
)

internal object GiphyApi {
    private const val PREFS = "whatsupp-giphy"
    private const val BASE_URL = "https://api.giphy.com/v1/"
    private const val RESULT_LIMIT = 36
    private const val MAX_DOWNLOAD_BYTES = 24L * 1024L * 1024L
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    private data class CachedResult(val createdAt: Long, val items: List<GiphyMediaItem>)
    private val cache = ConcurrentHashMap<String, CachedResult>()

    fun readKey(context: Context, section: GiphySection): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(section.preferenceKey, "").orEmpty().trim()

    fun saveKey(context: Context, section: GiphySection, key: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = key.trim()
        if (value.isBlank()) prefs.edit().remove(section.preferenceKey).apply()
        else prefs.edit().putString(section.preferenceKey, value).apply()
        cache.clear()
    }

    suspend fun fetch(
        context: Context,
        section: GiphySection,
        query: String,
        offset: Int = 0
    ): List<GiphyMediaItem> = withContext(Dispatchers.IO) {
        val apiKey = readKey(context, section)
        if (apiKey.isBlank()) throw IllegalStateException("Add a GIPHY API key for this tab first.")
        val exactQuery = query.take(50)
        val cacheKey = "${section.name}|$apiKey|$exactQuery|$offset"
        val now = System.currentTimeMillis()
        cache[cacheKey]?.takeIf { now - it.createdAt < CACHE_TTL_MS }?.let { return@withContext it.items }

        val path = if (exactQuery.isBlank()) section.trendingPath else section.searchPath
        val params = buildString {
            append("api_key=").append(encode(apiKey))
            append("&limit=").append(RESULT_LIMIT)
            append("&offset=").append(offset.coerceAtLeast(0))
            append("&rating=pg-13")
            if (exactQuery.isNotBlank()) append("&q=").append(encode(exactQuery))
        }
        val connection = (URL(BASE_URL + path + "?" + params).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Whatsupp-Android")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val payload = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(payload).optJSONObject("meta")?.optString("msg")
                }.getOrNull().orEmpty()
                throw IOException(message.ifBlank { "GIPHY request failed (HTTP $code)." })
            }
            val array = JSONObject(payload).optJSONArray("data") ?: return@withContext emptyList()
            val parsed = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val images = item.optJSONObject("images") ?: continue
                    val rendition = images.optJSONObject("fixed_width")
                        ?: images.optJSONObject("fixed_width_small")
                        ?: images.optJSONObject("original")
                        ?: continue
                    val mediaUrl = rendition.optString("url").takeIf { it.startsWith("https://") } ?: continue
                    val still = images.optJSONObject("fixed_width_still")
                        ?: images.optJSONObject("fixed_width_small_still")
                    val previewUrl = still?.optString("url")?.takeIf { it.startsWith("https://") } ?: mediaUrl
                    val width = rendition.optString("width").toFloatOrNull() ?: 1f
                    val height = rendition.optString("height").toFloatOrNull() ?: 1f
                    val analytics = item.optJSONObject("analytics")
                    add(
                        GiphyMediaItem(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = item.optString("title"),
                            mediaUrl = mediaUrl,
                            previewUrl = previewUrl,
                            aspectRatio = (width / height).takeIf { it.isFinite() && it > 0f } ?: 1f,
                            analyticsOnLoad = analytics?.optJSONObject("onload")?.optString("url")?.takeIf { it.startsWith("https://") },
                            analyticsOnClick = analytics?.optJSONObject("onclick")?.optString("url")?.takeIf { it.startsWith("https://") },
                            analyticsOnSend = analytics?.optJSONObject("onsent")?.optString("url")?.takeIf { it.startsWith("https://") }
                        )
                    )
                }
            }
            cache[cacheKey] = CachedResult(now, parsed)
            parsed
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(context: Context, item: GiphyMediaItem): File = withContext(Dispatchers.IO) {
        val url = URL(item.mediaUrl)
        val host = url.host.lowercase()
        if (!host.endsWith(".giphy.com") && host != "giphy.com") {
            throw IOException("GIPHY returned an unexpected media host.")
        }
        val extension = url.path.substringAfterLast('.', "gif").lowercase().let {
            if (it in setOf("gif", "webp", "png")) it else "gif"
        }
        val directory = File(context.filesDir, "giphy_media").apply { mkdirs() }
        val safeId = item.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        val destination = File(directory, "$safeId.$extension")
        if (destination.isFile && destination.length() > 0L) return@withContext destination

        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "Whatsupp-Android")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("Could not download this GIPHY media.")
            if (connection.contentLengthLong > MAX_DOWNLOAD_BYTES) throw IOException("This media is too large to save.")
            val temporary = File(directory, "$safeId.part")
            try {
                connection.inputStream.use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_DOWNLOAD_BYTES) throw IOException("This media is too large to save.")
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = true)
                    temporary.delete()
                }
            } catch (error: Exception) {
                temporary.delete()
                throw error
            }
            destination
        } finally {
            connection.disconnect()
        }
    }

    suspend fun track(context: Context, trackingUrl: String?) = withContext(Dispatchers.IO) {
        if (trackingUrl.isNullOrBlank()) return@withContext
        runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val customerId = prefs.getString("customer_id", null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString("customer_id", it).apply()
            }
            val uri = Uri.parse(trackingUrl).buildUpon()
                .appendQueryParameter("customer_id", customerId)
                .appendQueryParameter("ts", System.currentTimeMillis().toString())
                .build()
            val connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            try { connection.responseCode } finally { connection.disconnect() }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
