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

data class YouTubeContinuation(
    val apiKey: String,
    val contextJson: String,
    val token: String
)

sealed interface YouTubeSearchResult {
    data class Success(
        val videos: List<YouTubeSearchVideo>,
        val continuation: YouTubeContinuation? = null
    ) : YouTubeSearchResult
    data class Error(val message: String) : YouTubeSearchResult
}

object YouTubeSearchRepository {
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private const val MIN_INITIAL_VIDEOS = 15
    private const val MAX_TRAVERSAL_NODES = 50_000

    private val COMMON_URL_TLDS = setOf(
        "com", "net", "org", "io", "be", "co", "app", "tv", "me", "dev", "in", "uk", "us", "de", "fr", "ca", "au", "gov", "edu"
    )
    private val DOMAIN_LIKE_REGEX = Regex("""^(?:[a-zA-Z0-9-]+\.)+([a-zA-Z]{2,})(?:[/?#:].*)?$""")

    private val SKIP_TRAVERSAL_KEYS = setOf(
        "loggingDirectives",
        "responseContext",
        "topbar",
        "trackingParams",
        "clickTrackingParams",
        "accessibility",
        "navigationEndpoint",
        "serviceEndpoint",
        "menu",
        "thumbnail",
        "badges",
        "header",
        "footer",
        "gridShelfViewModel",
        "reelShelfRenderer"
    )

    fun isDirectUrlInput(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.contains(" ")) return false
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return true
        }
        val match = DOMAIN_LIKE_REGEX.matchEntire(trimmed) ?: return false
        val tld = match.groupValues[1].lowercase()
        return tld in COMMON_URL_TLDS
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
        val firstPage = fetchAndParse(targetUrl)
        if (firstPage !is YouTubeSearchResult.Success) {
            return@withContext firstPage
        }
        val seenIds = firstPage.videos.mapTo(HashSet()) { it.videoId }
        val (videos, nextCont) = topUpPages(
            initialVideos = firstPage.videos,
            initialContinuation = firstPage.continuation,
            seenIds = seenIds,
            minResults = MIN_INITIAL_VIDEOS,
            maxExtraPages = 2
        )
        if (videos.isEmpty()) {
            YouTubeSearchResult.Error("No playable full-length videos found. Try another search or open directly on the car screen.")
        } else {
            YouTubeSearchResult.Success(videos, nextCont)
        }
    }

    suspend fun loadMoreVideos(
        continuation: YouTubeContinuation,
        existingIds: Set<String>
    ): YouTubeSearchResult = withContext(Dispatchers.IO) {
        val seenIds = existingIds.toHashSet()
        val firstBatch = fetchContinuationPage(continuation, seenIds)
        if (firstBatch !is YouTubeSearchResult.Success) {
            return@withContext firstBatch
        }
        val (videos, nextCont) = topUpPages(
            initialVideos = firstBatch.videos,
            initialContinuation = firstBatch.continuation,
            seenIds = seenIds,
            minResults = 1,
            maxExtraPages = 2
        )
        YouTubeSearchResult.Success(videos, nextCont)
    }

    private fun topUpPages(
        initialVideos: List<YouTubeSearchVideo>,
        initialContinuation: YouTubeContinuation?,
        seenIds: MutableSet<String>,
        minResults: Int,
        maxExtraPages: Int
    ): Pair<List<YouTubeSearchVideo>, YouTubeContinuation?> {
        if (initialVideos.size >= minResults || initialContinuation == null) {
            return initialVideos to initialContinuation
        }
        val combined = initialVideos.toMutableList()
        var nextContinuation: YouTubeContinuation? = initialContinuation
        var extraPages = 0
        while (combined.size < minResults && nextContinuation != null && extraPages < maxExtraPages) {
            extraPages++
            val nextPage = fetchContinuationPage(nextContinuation, seenIds)
            if (nextPage !is YouTubeSearchResult.Success) break
            combined.addAll(nextPage.videos)
            nextContinuation = nextPage.continuation
        }
        return combined to nextContinuation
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
                val initialData = extractYtInitialData(html)
                    ?: return YouTubeSearchResult.Error("Could not read YouTube search results.")
                val seenIds = HashSet<String>()
                val parsed = extractPageFromJson(initialData, seenIds)
                val continuation = buildContinuation(html, parsed.continuationToken)
                if (parsed.videos.isEmpty() && continuation == null) {
                    YouTubeSearchResult.Error("No playable videos found. Try another search or open directly on the car screen.")
                } else {
                    YouTubeSearchResult.Success(parsed.videos, continuation)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            YouTubeSearchResult.Error("Could not load YouTube results: ${e.message ?: "Network error"}")
        }
    }

    private fun fetchContinuationPage(
        continuation: YouTubeContinuation,
        seenIds: MutableSet<String>
    ): YouTubeSearchResult {
        return try {
            val payload = JSONObject().apply {
                put("context", JSONObject(continuation.contextJson))
                put("continuation", continuation.token)
            }.toString()
            val conn = (URL("https://m.youtube.com/youtubei/v1/search?key=${continuation.apiKey}").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            try {
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return YouTubeSearchResult.Error("YouTube returned HTTP $code while loading more.")
                }
                val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
                val parsed = extractPageFromJson(JSONObject(jsonText), seenIds)
                val next = parsed.continuationToken
                    ?.takeIf { it.isNotBlank() && it != continuation.token }
                    ?.let { continuation.copy(token = it) }
                YouTubeSearchResult.Success(parsed.videos, next)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            YouTubeSearchResult.Error("Could not load more videos: ${e.message ?: "Network error"}")
        }
    }

    internal data class ParsedPage(
        val videos: List<YouTubeSearchVideo>,
        val continuationToken: String?
    )

    internal fun parseSearchResultsFromHtml(html: String): List<YouTubeSearchVideo> {
        val initialData = extractYtInitialData(html) ?: return emptyList()
        return extractPageFromJson(initialData, HashSet()).videos
    }

    internal fun extractContinuationTokenFromHtml(html: String): String? {
        val initialData = extractYtInitialData(html) ?: return null
        return extractPageFromJson(initialData, HashSet()).continuationToken
    }

    private fun buildContinuation(html: String, token: String?): YouTubeContinuation? {
        val cleanToken = token?.trim().orEmpty()
        if (cleanToken.isEmpty()) return null
        val apiKey = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""")
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
        if (apiKey.isEmpty()) return null
        val contextMatch = Regex(""""INNERTUBE_CONTEXT"\s*:\s*\{""").find(html) ?: return null
        val contextJson = extractBalancedJson(html, contextMatch.range.last) ?: return null
        return YouTubeContinuation(apiKey = apiKey, contextJson = contextJson, token = cleanToken)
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

    internal fun extractPageFromJson(
        root: JSONObject,
        seenIds: MutableSet<String>
    ): ParsedPage {
        val results = mutableListOf<YouTubeSearchVideo>()
        var continuationToken: String? = null
        val stack = ArrayDeque<Any>()
        val startNode: Any = root.optJSONObject("contents")
            ?: root.optJSONArray("onResponseReceivedCommands")
            ?: root
        stack.addFirst(startNode)
        var visited = 0

        while (stack.isNotEmpty() && visited < MAX_TRAVERSAL_NODES) {
            visited++
            when (val current = stack.removeFirst()) {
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
                        continue
                    }

                    if (continuationToken == null) {
                        val contItem = current.optJSONObject("continuationItemRenderer")
                        val token = contItem
                            ?.optJSONObject("continuationEndpoint")
                            ?.optJSONObject("continuationCommand")
                            ?.optString("token", "")
                            ?.trim()
                            .orEmpty()
                            .ifEmpty {
                                current.optJSONObject("nextContinuationData")
                                    ?.optString("continuation", "")
                                    ?.trim()
                                    .orEmpty()
                            }
                        if (token.isNotEmpty()) {
                            continuationToken = token
                        }
                    }

                    val children = ArrayList<Any>()
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key in SKIP_TRAVERSAL_KEYS ||
                            key == "continuationItemRenderer" ||
                            key == "nextContinuationData"
                        ) {
                            continue
                        }
                        val child = current.opt(key)
                        if (child is JSONObject || child is JSONArray) {
                            children.add(child)
                        }
                    }
                    for (i in children.size - 1 downTo 0) {
                        stack.addFirst(children[i])
                    }
                }
                is JSONArray -> {
                    for (i in current.length() - 1 downTo 0) {
                        val child = current.opt(i)
                        if (child is JSONObject || child is JSONArray) {
                            stack.addFirst(child)
                        }
                    }
                }
            }
        }
        return ParsedPage(results, continuationToken)
    }

    private fun parseVideoRenderer(renderer: JSONObject): YouTubeSearchVideo? {
        if (isShortsRenderer(renderer)) return null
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

    private fun isShortsRenderer(renderer: JSONObject): Boolean {
        val nav = renderer.optJSONObject("navigationEndpoint")
        if (nav?.has("reelWatchEndpoint") == true) return true
        val cmdUrl = nav?.optJSONObject("commandMetadata")
            ?.optJSONObject("webCommandMetadata")
            ?.optString("url", "")
            .orEmpty()
        if (cmdUrl.contains("/shorts/", ignoreCase = true)) return true

        val overlays = renderer.optJSONArray("thumbnailOverlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val style = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayTimeStatusRenderer")
                    ?.optString("style", "")
                    .orEmpty()
                if (style.equals("SHORTS", ignoreCase = true)) return true
            }
        }
        return false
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
