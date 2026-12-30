package com.example.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Strongly typed cover artwork source displayed inside the floating neon tag.
 */
sealed interface CoverArtwork {
    data object Default : CoverArtwork

    data class RemoteUrl(val url: String) : CoverArtwork

    data class EmbeddedBytes(val bytes: ByteArray) : CoverArtwork {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is EmbeddedBytes) return false
            return bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int = bytes.contentHashCode()
    }
}

data class ParsedTrackInfo(
    val artist: String?,
    val songTitle: String,
    val searchQuery: String,
)

/**
 * Resolves live artist/album cover art from free iTunes Search API using ICY metadata
 * emitted by the Retrô Sigma radio stream, with an optional Shoutcast/Icecast fallback poll.
 */
class ArtworkRepository {

    private val urlCache = LinkedHashMap<String, String?>(32, 0.75f, true)
    private val maxCacheEntries = 64

    fun parseTrackTitle(rawTitle: String?): ParsedTrackInfo? {
        val cleaned = rawTitle
            ?.replace(Regex("\\[[^\\]]*]"), " ")
            ?.replace(Regex("\\((official|oficial|audio|áudio|video|vídeo|clip|clipe|live|ao vivo|lyric|hd|hq|4k|remaster|remastered)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.trim('-', '–', '—', '|', '•')
            ?: return null

        if (cleaned.length < 3) return null

        val lower = cleaned.lowercase()
        val isGenericStationTag = lower == "retrosigma" ||
            lower == "retro sigma" ||
            lower == "retrô sigma" ||
            lower == "web radio" ||
            lower == "web rádio" ||
            lower == "ao vivo" ||
            lower.startsWith("retrô sigma - ao vivo") ||
            lower.startsWith("retro sigma - ao vivo") ||
            lower == "unknown" ||
            lower == "stream"
        if (isGenericStationTag) return null

        // Remove trailing station suffixes if present
        val withoutStation = cleaned
            .replace(Regex("\\s*[-–—|•]\\s*(web\\s*r[aá]dio\\s*)?retr[oô]\\s*sigma\\s*$", RegexOption.IGNORE_CASE), "")
            .trim()

        val separatorMatch = Regex("\\s[-–—]\\s").find(withoutStation)
        return if (separatorMatch != null) {
            val left = withoutStation.substring(0, separatorMatch.range.first).trim()
            val right = withoutStation.substring(separatorMatch.range.last + 1).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                ParsedTrackInfo(
                    artist = left,
                    songTitle = right,
                    searchQuery = "$left $right",
                )
            } else {
                ParsedTrackInfo(
                    artist = null,
                    songTitle = withoutStation,
                    searchQuery = withoutStation,
                )
            }
        } else {
            ParsedTrackInfo(
                artist = null,
                songTitle = withoutStation,
                searchQuery = withoutStation,
            )
        }
    }

    suspend fun fetchCoverUrl(parsed: ParsedTrackInfo): String? = withContext(Dispatchers.IO) {
        val cacheKey = parsed.searchQuery.lowercase()
        synchronized(urlCache) {
            if (urlCache.containsKey(cacheKey)) {
                return@withContext urlCache[cacheKey]
            }
        }

        // 1. Try exact Artist + Song match for the most accurate album cover
        val exactMatch = queryItunesArtwork(parsed.searchQuery, entity = "song")

        // 2. If not found and we have an artist name, fall back to a popular track by that artist
        val resolved = exactMatch ?: parsed.artist?.let { artist ->
            if (artist.length >= 2) {
                queryItunesArtwork(artist, entity = "song")
            } else {
                null
            }
        }

        synchronized(urlCache) {
            if (urlCache.size >= maxCacheEntries) {
                val eldestKey = urlCache.entries.firstOrNull()?.key
                if (eldestKey != null) urlCache.remove(eldestKey)
            }
            urlCache[cacheKey] = resolved
        }

        resolved
    }

    /**
     * Checks Shoutcast/Icecast stats JSON on the stream host as a fallback when inline ICY
     * metadata is absent or delayed. Safely returns null if unavailable.
     */
    suspend fun fetchServerNowPlayingTitle(streamUrl: String): String? = withContext(Dispatchers.IO) {
        val baseUrl = streamUrl.substringBeforeLast('/')
        // Shoutcast v2 stats JSON
        fetchJsonField("$baseUrl/stats?json=1", "songtitle")
            ?.takeIf { it.isNotBlank() }
            ?: fetchShoutcast7Html("$baseUrl/7.html")
                ?.takeIf { it.isNotBlank() }
            ?: fetchIcecastStatusJson("$baseUrl/status-json.xsl")
                ?.takeIf { it.isNotBlank() }
    }

    private fun queryItunesArtwork(query: String, entity: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
            val endpoint = "https://itunes.apple.com/search?term=$encoded&media=music&entity=$entity&limit=1"
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RetroSigmaWebRadio/1.0")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val results = json.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.optJSONObject(0) ?: return null
            val rawUrl = first.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: return null
            // Upgrade 100x100 thumbnail to crisp 600x600 square cover art
            rawUrl
                .replace("100x100bb", "600x600bb")
                .replace("100x100", "600x600")
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchJsonField(urlStr: String, field: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RetroSigmaWebRadio/1.0")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString(field).trim().ifEmpty { null }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchShoutcast7Html(urlStr: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val stripped = body.substringAfter("<body>", "").substringBefore("</body>", "")
            val parts = stripped.split(",")
            if (parts.size >= 7) {
                parts.drop(6).joinToString(",").trim().ifEmpty { null }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchIcecastStatusJson(urlStr: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RetroSigmaWebRadio/1.0")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val icestats = JSONObject(body).optJSONObject("icestats") ?: return null
            val sourceObj = icestats.optJSONObject("source")
            if (sourceObj != null) {
                return sourceObj.optString("title").trim().ifEmpty { null }
            }
            val sourceArr = icestats.optJSONArray("source") ?: return null
            for (i in 0 until sourceArr.length()) {
                val title = sourceArr.optJSONObject(i)?.optString("title")?.trim()
                if (!title.isNullOrEmpty()) return title
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun isImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        val path = lower.substringBefore('?')
        return path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".png") ||
            path.endsWith(".webp")
    }
}
