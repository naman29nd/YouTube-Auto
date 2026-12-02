package com.example.youtubeauto

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.youtubeauto.data.*
import com.example.youtubeauto.ui.main.*
import kotlinx.coroutines.launch

@Composable
fun MainNavigation() {
    val backStack = rememberNavBackStack(Main)
    val context = LocalContext.current
    val sharedPrefManager = remember { SharedPrefManager(context) }
    var developerModeEnabled by remember { mutableStateOf(sharedPrefManager.isDeveloperModeEnabled) }
    val coroutineScope = rememberCoroutineScope()
    var updateUiState by remember { mutableStateOf(UpdateUiState()) }

    val launchStandardInstaller: (java.io.File) -> Unit = { apkFile ->
        when (val installRes = AppUpdateManager.installApk(context, apkFile)) {
            InstallResult.NeedsInstallPermission -> {
                Toast.makeText(
                    context,
                    "Allow 'Install unknown apps' for YT Auto, then tap Install again.",
                    Toast.LENGTH_LONG
                ).show()
            }
            InstallResult.LaunchedInstaller -> Unit
            is InstallResult.Error -> {
                updateUiState = updateUiState.copy(errorMessage = installRes.message)
            }
        }
    }

    val installUpdateApk: (java.io.File) -> Unit = { apkFile ->
        if (ShizukuInstaller.getStatus(context) == ShizukuStatus.READY) {
            updateUiState = updateUiState.copy(isInstalling = true, errorMessage = null)
            Toast.makeText(
                context,
                "Installing via Shizuku with Google Play compatibility…",
                Toast.LENGTH_SHORT
            ).show()
            coroutineScope.launch {
                when (val shizukuRes = ShizukuInstaller.installApkWithPlayStoreSource(context, apkFile)) {
                    ShizukuInstallResult.Success -> {
                        updateUiState = updateUiState.copy(isInstalling = false)
                        Toast.makeText(context, "Update installed with Play Store source!", Toast.LENGTH_LONG).show()
                    }
                    ShizukuInstallResult.NotReady, ShizukuInstallResult.PermissionRequired -> {
                        updateUiState = updateUiState.copy(isInstalling = false)
                        launchStandardInstaller(apkFile)
                    }
                    is ShizukuInstallResult.Error -> {
                        updateUiState = updateUiState.copy(isInstalling = false)
                        Toast.makeText(
                            context,
                            "Shizuku install fallback (${shizukuRes.message})",
                            Toast.LENGTH_SHORT
                        ).show()
                        launchStandardInstaller(apkFile)
                    }
                }
            }
        } else {
            launchStandardInstaller(apkFile)
        }
    }

    val handleCheckUpdate: () -> Unit = {
        if (!updateUiState.isChecking && !updateUiState.isDownloading && !updateUiState.isInstalling) {
            updateUiState = updateUiState.copy(
                isChecking = true,
                errorMessage = null,
                downloadedApkFile = null,
                savedToDownloadsNote = false
            )
            coroutineScope.launch {
                val result = AppUpdateManager.checkForUpdate(context)
                updateUiState = updateUiState.copy(
                    isChecking = false,
                    checkResult = result
                )
            }
        }
    }

    val handleDownloadOrInstall: (UpdateCheckResult.UpdateAvailable) -> Unit = { available ->
        val cachedApk = updateUiState.downloadedApkFile
        if (updateUiState.isInstalling) {
            // Installation already in flight.
        } else if (cachedApk != null && cachedApk.exists()) {
            updateUiState = updateUiState.copy(errorMessage = null)
            installUpdateApk(cachedApk)
        } else if (!updateUiState.isDownloading) {
            updateUiState = updateUiState.copy(
                isDownloading = true,
                downloadProgress = 0,
                errorMessage = null
            )
            coroutineScope.launch {
                when (val dl = AppUpdateManager.downloadUpdate(
                    context = context,
                    downloadUrl = available.downloadUrl,
                    apkFileName = available.apkFileName,
                    onProgress = { pct ->
                        updateUiState = updateUiState.copy(downloadProgress = pct)
                    }
                )) {
                    is DownloadUpdateResult.Success -> {
                        updateUiState = updateUiState.copy(
                            isDownloading = false,
                            downloadedApkFile = dl.apkFile,
                            savedToDownloadsNote = dl.savedToDownloads
                        )
                        installUpdateApk(dl.apkFile)
                    }
                    is DownloadUpdateResult.Error -> {
                        updateUiState = updateUiState.copy(
                            isDownloading = false,
                            errorMessage = dl.message
                        )
                    }
                }
            }
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Main> {
                MainScreen(
                    onItemClick = { navKey -> backStack.add(navKey) },
                    developerModeEnabled = developerModeEnabled,
                    modifier = Modifier
                )
            }
            entry<AppUpdatesRoute> {
                AppUpdatesScreen(
                    context = context,
                    updateUiState = updateUiState,
                    onCheckUpdate = handleCheckUpdate,
                    onDownloadOrInstall = handleDownloadOrInstall,
                    onBack = { backStack.removeLastOrNull() }
                )
            }
            entry<AppInfoRoute> {
                AppInfoScreen(
                    context = context,
                    developerModeEnabled = developerModeEnabled,
                    onUnlockDeveloperMode = {
                        sharedPrefManager.isDeveloperModeEnabled = true
                        developerModeEnabled = true
                    },
                    onBack = { backStack.removeLastOrNull() }
                )
            }
            entry<TermsRoute> {
                TermsScreen(
                    sharedPrefManager = sharedPrefManager,
                    onBack = { backStack.removeLastOrNull() }
                )
            }
            entry<DeveloperOptionsRoute> {
                DeveloperOptionsScreen(
                    context = context,
                    sharedPrefManager = sharedPrefManager,
                    onBack = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
