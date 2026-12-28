package com.example.youtubeauto.data

import java.net.URI

internal fun matchesRemotePage(requested: String, actual: String): Boolean {
    if (requested == actual) return true
    val expected = parseAddress(requested) ?: return false
    val opened = parseAddress(actual) ?: return false
    val expectedVideo = expected.youtubeVideoId()
    if (expectedVideo != null) return expectedVideo == opened.youtubeVideoId()

    val matchingScheme = expected.scheme.equals(opened.scheme, ignoreCase = true) ||
        (expected.scheme.equals("http", ignoreCase = true) && opened.scheme.equals("https", ignoreCase = true))
    return expected.pageHost() == opened.pageHost() &&
        expected.port == opened.port &&
        matchingScheme &&
        (expected.path.ifEmpty { "/" } == opened.path.ifEmpty { "/" }) &&
        expected.query == opened.query
}

private fun parseAddress(url: String): URI? {
    return runCatching { URI(url) }.getOrNull()?.takeIf { it.host != null && it.path != null }
}

private fun URI.pageHost(): String {
    return when (val normalizedHost = host.lowercase()) {
        "m.youtube.com", "www.youtube.com" -> "youtube.com"
        else -> normalizedHost
    }
}

private fun URI.youtubeVideoId(): String? {
    return when (host.lowercase()) {
        "youtu.be" -> path.removePrefix("/").substringBefore('/').ifBlank { null }
        "youtube.com", "www.youtube.com", "m.youtube.com" -> when {
            path == "/watch" -> rawQuery
                ?.split('&')
                ?.firstOrNull { it.startsWith("v=") }
                ?.substringAfter('=')
                ?.ifBlank { null }
            path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/').ifBlank { null }
            path.startsWith("/live/") -> path.removePrefix("/live/").substringBefore('/').ifBlank { null }
            path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/').ifBlank { null }
            else -> null
        }
        else -> null
    }
}
