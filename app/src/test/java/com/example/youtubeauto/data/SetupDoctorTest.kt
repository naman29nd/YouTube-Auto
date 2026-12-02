package com.example.youtubeauto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupDoctorTest {
    @Test
    fun acceptsOnlyPlayStoreAndAdbInstallSources() {
        assertTrue(SetupDoctor.isTrustedAaInstaller("com.android.vending"))
        assertTrue(SetupDoctor.isTrustedAaInstaller("com.android.shell"))

        assertFalse(SetupDoctor.isTrustedAaInstaller("com.example.kinginstaller"))
        assertFalse(SetupDoctor.isTrustedAaInstaller("com.google.android.packageinstaller"))
        assertFalse(SetupDoctor.isTrustedAaInstaller("com.android.chrome"))
        assertFalse(SetupDoctor.isTrustedAaInstaller(null))
        assertFalse(SetupDoctor.isTrustedAaInstaller(""))
    }

    @Test
    fun formatsInstallerLabelsAndComputesOverallHealth() {
        assertEquals("Google Play Store", SetupDoctor.formatInstallerLabel("com.android.vending"))
        assertEquals("ADB / USB Installer", SetupDoctor.formatInstallerLabel("com.android.shell"))
        assertEquals(
            "KingInstaller (unverified source)",
            SetupDoctor.formatInstallerLabel("com.example.kinginstaller")
        )

        val ready = SetupDiagnostics(
            installerPackage = "com.android.vending",
            installerLabel = "Google Play Store",
            isTrustedAaSource = true,
            shizukuStatus = ShizukuStatus.READY,
            androidAutoInstalled = true,
            androidAutoVersion = "13.0",
            batteryUnrestricted = true,
            manufacturer = "OnePlus"
        )
        assertEquals(SetupHealth.READY, ready.health)
        assertEquals(0, ready.pendingActionCount)

        val needsFixes = ready.copy(
            isTrustedAaSource = false,
            batteryUnrestricted = false
        )
        assertEquals(SetupHealth.NEEDS_ATTENTION, needsFixes.health)
        assertEquals(2, needsFixes.pendingActionCount)
    }
}
