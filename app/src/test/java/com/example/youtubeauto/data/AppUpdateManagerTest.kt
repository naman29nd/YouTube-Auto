package com.example.youtubeauto.data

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
}
