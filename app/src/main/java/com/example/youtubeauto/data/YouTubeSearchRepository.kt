package com.example.youtubeauto.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class YouTubeSearchVideo(
    val videoId: String,
    val title: String,
    val channel: String,
    val channelAvatarUrl: String,
    val durationText: String,
    val viewAndAgeText: String,
    val thumbnailUrl: String,
    val isLive: Boolean = false
)

sealed interface YouTubeSearchResult {
    data class Success(val videos: List<YouTubeSearchVideo>) : YouTubeSearchResult
    data class Error(val message: String) : YouTubeSearchResult
}

object YouTubeSearchRepository {
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, http://g.co/chrome) Chrome/120.0.0.0 Mobile Safari/537.36"

    fun isDirectUrlInput(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            (trimmed.contains(".") && !trimmed.contains(" "))
    }

    fun isDirectVideoUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("/watch") ||
            lower.contains("youtu.be/") ||
            lower.contains("/shorts/") ||
            lower.contains("/live/")
    }

    suspend fun searchVideos(query: String): YouTubeSearchResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext YouTubeSearchResult.Success(emptyList())
        }
        val targetUrl = if (trimmed.equals("YouTube Home", ignoreCase = true)) {
            "https://m.youtube.com"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "https://m.youtube.com/results?search_query=$encoded"
        }
        fetchAndParse(targetUrl)
    }

    private fun fetchAndParse(targetUrl: String): YouTubeSearchResult {
        return try {
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return YouTubeSearchResult.Error("YouTube returned HTTP $code.")
                }
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                val videos = parseSearchResultsFromHtml(html)
                if (videos.isEmpty()) {
                    YouTubeSearchResult.Error("No playable videos found. Try another search or open directly on the car screen.")
                } else {
                    YouTubeSearchResult.Success(videos)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            YouTubeSearchResult.Error("Could not load YouTube results: ${e.message ?: "Network error"}")
        }
    }

    internal fun parseSearchResultsFromHtml(html: String): List<YouTubeSearchVideo> {
        val initialData = extractYtInitialData(html) ?: return emptyList()
        return extractVideosFromJson(initialData)
    }

    internal fun extractYtInitialData(html: String): JSONObject? {
        val regex = Regex("""(?:var\s+|window\[["'])ytInitialData(?:["']\])?\s*=\s*""")
        for (match in regex.findAll(html)) {
            var pos = match.range.last + 1
            while (pos < html.length && html[pos].isWhitespace()) pos++
            if (pos >= html.length) continue
            try {
                when (html[pos]) {
                    '\'' -> {
                        val decoded = decodeJsSingleQuoted(html, pos)
                        if (!decoded.isNullOrBlank()) return JSONObject(decoded)
                    }
                    '{' -> {
                        val block = extractBalancedJson(html, pos)
                        if (!block.isNullOrBlank()) return JSONObject(block)
                    }
                }
            } catch (_: Exception) {
                // Keep scanning subsequent script blocks if one fails.
            }
        }
        return null
    }

    internal fun decodeJsSingleQuoted(src: String, quoteIdx: Int): String? {
        val out = StringBuilder(minOf(src.length - quoteIdx, 65_536))
        var i = quoteIdx + 1
        while (i < src.length) {
            val ch = src[i++]
            if (ch == '\'') return out.toString()
            if (ch != '\\') {
                out.append(ch)
                continue
            }
            if (i >= src.length) return null
            when (val esc = src[i++]) {
                'x' -> {
                    if (i + 2 > src.length) return null
                    out.append(src.substring(i, i + 2).toInt(16).toChar())
                    i += 2
                }
                'u' -> {
                    if (i < src.length && src[i] == '{') {
                        val end = src.indexOf('}', i + 1)
                        if (end == -1) return null
                        out.appendCodePoint(src.substring(i + 1, end).toInt(16))
                        i = end + 1
                    } else {
                        if (i + 4 > src.length) return null
                        out.append(src.substring(i, i + 4).toInt(16).toChar())
                        i += 4
                    }
                }
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                '0' -> out.append('\u0000')
                else -> out.append(esc)
            }
        }
        return null
    }

    private fun extractBalancedJson(src: String, startIdx: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until src.length) {
            val ch = src[i]
            if (inString) {
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inString = false
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return src.substring(startIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun extractVideosFromJson(root: JSONObject): List<YouTubeSearchVideo> {
        val results = mutableListOf<YouTubeSearchVideo>()
        val seenIds = HashSet<String>()
        val queue = ArrayDeque<Any>()
        queue.addLast(root.optJSONObject("contents") ?: root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 12_000 && results.size < 25) {
            visited++
            when (val current = queue.removeFirst()) {
                is JSONObject -> {
                    val renderer = current.optJSONObject("videoWithContextRenderer")
                        ?: current.optJSONObject("videoRenderer")
                        ?: current.optJSONObject("compactVideoRenderer")
                    if (renderer != null) {
                        parseVideoRenderer(renderer)?.let { video ->
                            if (seenIds.add(video.videoId)) {
                                results.add(video)
                            }
                        }
                    }
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key == "videoWithContextRenderer" || key == "videoRenderer" || key == "compactVideoRenderer") {
                            continue
                        }
                        val child = current.opt(key)
                        if (child is JSONObject || child is JSONArray) {
                            queue.addLast(child)
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) {
                        val child = current.opt(i)
                        if (child is JSONObject || child is JSONArray) {
                            queue.addLast(child)
                        }
                    }
                }
            }
        }
        return results
    }

    private fun parseVideoRenderer(renderer: JSONObject): YouTubeSearchVideo? {
        val videoId = renderer.optString("videoId", "").trim()
        if (videoId.length != 11) return null

        val title = readText(renderer.optJSONObject("headline"))
            .ifBlank { readText(renderer.optJSONObject("title")) }
        if (title.isBlank()) return null

        val channel = readText(renderer.optJSONObject("shortBylineText"))
            .ifBlank { readText(renderer.optJSONObject("longBylineText")) }
            .ifBlank { readText(renderer.optJSONObject("ownerText")) }

        val duration = readText(renderer.optJSONObject("lengthText"))
        val badgeText = readLiveBadge(renderer.optJSONArray("badges"))
        val isLive = duration.isBlank() && badgeText.equals("LIVE", ignoreCase = true)

        val views = readText(renderer.optJSONObject("shortViewCountText"))
            .ifBlank { readText(renderer.optJSONObject("viewCountText")) }
        val published = readText(renderer.optJSONObject("publishedTimeText"))
        val viewAndAge = listOf(views, published).filter { it.isNotBlank() }.joinToString(" · ")

        val thumb = pickBestThumbnail(renderer.optJSONObject("thumbnail"))
            .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

        val channelThumb = pickBestThumbnail(renderer.optJSONObject("channelThumbnail"))
            .ifBlank {
                pickBestThumbnail(
                    renderer.optJSONObject("channelThumbnailSupportedRenderers")
                        ?.optJSONObject("channelThumbnailWithLinkRenderer")
                        ?.optJSONObject("thumbnail")
                )
            }

        return YouTubeSearchVideo(
            videoId = videoId,
            title = title,
            channel = channel,
            channelAvatarUrl = channelThumb,
            durationText = if (isLive) "LIVE" else duration,
            viewAndAgeText = viewAndAge,
            thumbnailUrl = thumb,
            isLive = isLive
        )
    }

    private fun readText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText", "").trim()
        if (simple.isNotEmpty()) return simple
        val content = obj.optString("content", "").trim()
        if (content.isNotEmpty()) return content
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
            }
        }.replace(Regex("\\s+"), " ").trim()
    }

    private fun readLiveBadge(badges: JSONArray?): String {
        if (badges == null) return ""
        for (i in 0 until badges.length()) {
            val renderer = badges.optJSONObject(i)?.optJSONObject("metadataBadgeRenderer") ?: continue
            val label = renderer.optString("label", "")
            val style = renderer.optString("style", "")
            if (label.equals("LIVE", ignoreCase = true) || style.contains("LIVE", ignoreCase = true)) {
                return "LIVE"
            }
        }
        return ""
    }

    private fun pickBestThumbnail(container: JSONObject?): String {
        val arr = container?.optJSONArray("thumbnails") ?: return ""
        var bestUrl = ""
        for (i in 0 until arr.length()) {
            val raw = arr.optJSONObject(i)?.optString("url", "").orEmpty().trim()
            if (raw.isNotEmpty()) {
                bestUrl = normalizeHttpsUrl(raw)
            }
        }
        return bestUrl
    }

    private fun normalizeHttpsUrl(raw: String): String {
        return when {
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("http://") -> "https://${raw.removePrefix("http://")}"
            else -> raw
        }
    }
}
