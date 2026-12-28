package com.example.youtubeauto.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemotePageAddressTest {
    @Test
    fun recognizesVideoAfterYouTubeRewritesTheSharedLink() {
        assertTrue(matchesRemotePage(
            "https://youtu.be/abc123?t=42",
            "https://m.youtube.com/watch?v=abc123"
        ))
    }

    @Test
    fun recognizesSearchAfterTheMobileHostChanges() {
        assertTrue(matchesRemotePage(
            "https://m.youtube.com/results?search_query=car+review",
            "https://www.youtube.com/results?search_query=car+review"
        ))
    }

    @Test
    fun rejectsUnrelatedPagesAndDifferentVideos() {
        val requested = "https://youtu.be/abc123"
        assertFalse(matchesRemotePage(requested, "https://www.youtube.com/watch?v=another"))
        assertFalse(matchesRemotePage(requested, "https://consent.youtube.com/"))
        assertFalse(matchesRemotePage(requested, "https://example.com/watch?v=abc123"))
        assertFalse(matchesRemotePage(
            "https://m.youtube.com/watch?v=&foo=1",
            "https://www.youtube.com/watch?v=&bar=2"
        ))
    }

    @Test
    fun recognizesLiveAndEmbedVideoUrls() {
        assertTrue(matchesRemotePage(
            "https://m.youtube.com/live/xyz98765432",
            "https://www.youtube.com/watch?v=xyz98765432"
        ))
        assertTrue(matchesRemotePage(
            "https://www.youtube.com/embed/xyz98765432",
            "https://youtu.be/xyz98765432"
        ))
    }
}
