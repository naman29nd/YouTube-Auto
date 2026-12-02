package com.example.youtubeauto.data

import android.content.Context
import android.os.Build
import android.os.PowerManager

enum class SetupHealth {
    READY,
    NEEDS_ATTENTION
}

data class SetupDiagnostics(
    val installerPackage: String?,
    val installerLabel: String,
    val isTrustedAaSource: Boolean,
    val shizukuStatus: ShizukuStatus,
    val androidAutoInstalled: Boolean,
    val androidAutoVersion: String?,
    val batteryUnrestricted: Boolean,
    val manufacturer: String
) {
    val health: SetupHealth
        get() = if (isTrustedAaSource && androidAutoInstalled && batteryUnrestricted) {
            SetupHealth.READY
        } else {
            SetupHealth.NEEDS_ATTENTION
        }

    val pendingActionCount: Int
        get() = listOf(!isTrustedAaSource, !androidAutoInstalled, !batteryUnrestricted).count { it }
}

object SetupDoctor {
    const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"

    fun isTrustedAaInstaller(installerPackage: String?): Boolean {
        return installerPackage == ShizukuInstaller.PLAY_STORE_PACKAGE ||
            installerPackage == "com.android.shell"
    }

    fun formatInstallerLabel(installerPackage: String?): String {
        return when (installerPackage) {
            ShizukuInstaller.PLAY_STORE_PACKAGE -> "Google Play Store"
            "com.android.shell" -> "ADB / USB Installer"
            "com.example.kinginstaller" -> "KingInstaller (unverified source)"
            "com.google.android.packageinstaller", "com.android.packageinstaller" -> "Standard APK Installer"
            "com.android.chrome" -> "Chrome"
            null, "" -> "Unknown installer"
            else -> installerPackage
        }
    }

    fun getInstallingPackageName(context: Context): String? {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun inspectDevice(context: Context): SetupDiagnostics {
        val installerPkg = getInstallingPackageName(context)
        val aaInfo = try {
            context.packageManager.getPackageInfo(ANDROID_AUTO_PACKAGE, 0)
        } catch (_: Exception) {
            null
        }
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && powerManager != null) {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }

        return SetupDiagnostics(
            installerPackage = installerPkg,
            installerLabel = formatInstallerLabel(installerPkg),
            isTrustedAaSource = isTrustedAaInstaller(installerPkg),
            shizukuStatus = ShizukuInstaller.getStatus(context),
            androidAutoInstalled = aaInfo != null,
            androidAutoVersion = aaInfo?.versionName,
            batteryUnrestricted = batteryUnrestricted,
            manufacturer = Build.MANUFACTURER.orEmpty()
        )
    }
}
