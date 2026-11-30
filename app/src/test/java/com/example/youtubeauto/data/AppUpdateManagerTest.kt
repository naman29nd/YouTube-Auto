package com.example.youtubeauto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `isNewerVersion handles semantic tags and prefixes`() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.1", "1.0"))
        assertTrue(AppUpdateManager.isNewerVersion("1.0.1", "1.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0-beta1", "1.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.10", "1.2"))

        assertFalse(AppUpdateManager.isNewerVersion("v1.0", "1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v0.9", "1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("1.1", "1.2"))
    }

    @Test
    fun `parseChangelogEntries strips markdown syntax cleanly`() {
        val raw = """
            ### What's New in YT Auto v1.2
            - **Faster browsing:** Home and search taps now respond right away.
            - **Bug fixes:** General `stability` and [speed](https://example.com) improvements.
            - Simple plain bullet item
        """.trimIndent()

        val items = AppUpdateManager.parseChangelogEntries(raw)
        assertEquals(3, items.size)
        assertEquals("Faster browsing", items[0].title)
        assertEquals("Home and search taps now respond right away.", items[0].description)
        assertEquals("Bug fixes", items[1].title)
        assertEquals("General stability and speed improvements.", items[1].description)
        assertEquals("", items[2].title)
        assertEquals("Simple plain bullet item", items[2].description)
    }
}
