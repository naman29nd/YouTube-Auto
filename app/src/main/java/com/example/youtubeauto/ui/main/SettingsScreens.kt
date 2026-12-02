package com.example.youtubeauto.ui.main

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.youtubeauto.data.AppUpdateManager
import com.example.youtubeauto.data.SharedPrefManager
import com.example.youtubeauto.data.ShizukuInstaller
import com.example.youtubeauto.data.ShizukuStatus
import com.example.youtubeauto.data.UpdateCheckResult
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius

@Composable
fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    accentColor: Color = AppColors.TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .controlSurface(RoundedCornerShape(AppRadius.chip)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = PrimaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = SecondaryText,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSubPageScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        color = PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PrimaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AmoledBg,
                    titleContentColor = PrimaryText
                )
            )
        },
        containerColor = AmoledBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AmoledBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun AppUpdatesScreen(
    context: Context,
    updateUiState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadOrInstall: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onBack: () -> Unit
) {
    val installedVersionName = remember { AppUpdateManager.getInstalledVersionName(context) }

    SettingsSubPageScaffold(title = "App Updates", onBack = onBack) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YT Auto",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryText
                        )
                        Text(
                            text = "Current version: v$installedVersionName",
                            fontSize = 13.sp,
                            color = SecondaryText,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(YouTubeRed.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "Updates",
                            tint = YouTubeRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onCheckUpdate,
                    enabled = !updateUiState.isChecking && !updateUiState.isDownloading && !updateUiState.isInstalling,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(23.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.ButtonBg,
                        contentColor = AppColors.TextPrimary
                    ),
                    border = BorderStroke(0.5.dp, AppColors.BorderSubtle)
                ) {
                    if (updateUiState.isChecking) {
                        CircularProgressIndicator(
                            color = AppColors.RedPrimary,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking for updates…", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check for updates", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    }
                }

                when (val result = updateUiState.checkResult) {
                    is UpdateCheckResult.UpToDate -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E2414))
                                .padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Up to date",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = result.message,
                                color = Color(0xFFC8E6C9),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    is UpdateCheckResult.Error -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = result.message,
                            color = YouTubeRed,
                            fontSize = 12.sp
                        )
                    }

                    is UpdateCheckResult.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = BorderColor)
                        Spacer(modifier = Modifier.height(16.dp))

                        val sizeLabel = AppUpdateManager.formatBytes(result.fileSizeBytes)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = YouTubeRed.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.5.dp, YouTubeRed.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "UPDATE AVAILABLE",
                                    color = YouTubeRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (sizeLabel.isNotEmpty()) {
                                Surface(
                                    color = Color(0xFF1A1A1A),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(0.5.dp, BorderColor)
                                ) {
                                    Text(
                                        text = sizeLabel,
                                        color = SecondaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = result.releaseTitle,
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v${result.currentVersion}  →  ${result.latestVersion}",
                            color = Color(0xFF4CAF50),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
                        )

                        val changelogItems = remember(result.changelog) {
                            AppUpdateManager.parseChangelogEntries(result.changelog)
                        }

                        if (changelogItems.isNotEmpty()) {
                            Text(
                                text = "What's New",
                                color = PrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF101010))
                                    .border(0.5.dp, BorderColor, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                changelogItems.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(YouTubeRed)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            if (item.title.isNotEmpty()) {
                                                Text(
                                                    text = item.title,
                                                    color = PrimaryText,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (item.description.isNotEmpty()) {
                                                Text(
                                                    text = item.description,
                                                    color = SecondaryText,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp,
                                                    modifier = Modifier.padding(top = if (item.title.isNotEmpty()) 2.dp else 0.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        if (updateUiState.isDownloading) {
                            LinearProgressIndicator(
                                progress = { (updateUiState.downloadProgress / 100f).coerceIn(0f, 1f) },
                                color = YouTubeRed,
                                trackColor = BorderColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Downloading ${result.apkFileName}... ${updateUiState.downloadProgress}%",
                                color = SecondaryText,
                                fontSize = 12.sp
                            )
                        } else if (updateUiState.isInstalling) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    color = YouTubeRed,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Installing update via Shizuku…",
                                    color = PrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            val cachedApk = updateUiState.downloadedApkFile
                            Button(
                                onClick = { onDownloadOrInstall(result) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (cachedApk != null && cachedApk.exists()) "Install downloaded APK" else "Download & update",
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    fontSize = 15.sp
                                )
                            }
                            val shizukuUpdateReady = ShizukuInstaller.getStatus(context) == ShizukuStatus.READY
                            if (shizukuUpdateReady) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Shizuku active — updates automatically keep Android Auto visibility.",
                                    color = Color(0xFF4CAF50),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        if (updateUiState.savedToDownloadsNote) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Also saved to Downloads/YT Auto. If Android Auto hides the app after a standard update, open the Setup tab to re-activate via Shizuku.",
                                color = SecondaryText,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }

                        if (!updateUiState.errorMessage.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = updateUiState.errorMessage,
                                color = YouTubeRed,
                                fontSize = 12.sp
                            )
                        }
                    }

                    null -> Unit
                }
            }
        }
    }
}

@Composable
fun AppInfoScreen(
    context: Context,
    developerModeEnabled: Boolean,
    onUnlockDeveloperMode: () -> Unit,
    onBack: () -> Unit
) {
    val installedVersionName = remember { AppUpdateManager.getInstalledVersionName(context) }
    val installedVersionCode = remember { AppUpdateManager.getInstalledVersionCode(context) }
    var tapCount by remember { mutableStateOf(0) }

    val features = remember {
        listOf(
            Triple(Icons.Default.Tv, "YouTube on Your Car Screen", "Watch videos, browse your home feed, and search directly on Android Auto."),
            Triple(Icons.Default.Videocam, "Reverse Camera Memory", "Your video and timer stay right where you left off after reversing — no annoying homepage reloads."),
            Triple(Icons.Default.TouchApp, "Double-Tap Seek Gestures", "Double-tap the left or right side of the car screen to jump back or ahead 10 seconds, or double-tap the center to pause."),
            Triple(Icons.Default.DirectionsCar, "Steering Wheel & Cluster Sync", "Use your steering wheel buttons to skip or pause, and see the playing title on your dashboard cluster."),
            Triple(Icons.Default.SettingsRemote, "Phone Remote & Search", "Control playback, scrub the timeline, change video quality, or send searches straight from your phone."),
            Triple(Icons.Default.SystemUpdate, "Built-In App Updater", "Check for new versions and release notes anytime inside the app.")
        )
    }

    SettingsSubPageScaffold(title = "App Information", onBack = onBack) {
        // Identity & Version Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp, 32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(YouTubeRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "YT Auto",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "YT Auto",
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "YouTube for Android Auto",
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                    }
                }

                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!developerModeEnabled) {
                                tapCount++
                                if (tapCount >= 10) {
                                    onUnlockDeveloperMode()
                                    Toast.makeText(context, "Developer Options unlocked in Settings!", Toast.LENGTH_LONG).show()
                                } else if (tapCount >= 5) {
                                    Toast.makeText(context, "${10 - tapCount} taps away from Developer Options.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Developer Options already enabled.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("App Version", color = SecondaryText, fontSize = 14.sp)
                    Text(
                        text = "v$installedVersionName (Build $installedVersionCode)",
                        color = PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Current Features",
            color = PrimaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                features.forEachIndexed { index, (icon, title, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(YouTubeRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = YouTubeRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = PrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = desc,
                                color = SecondaryText,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                    if (index < features.lastIndex) {
                        HorizontalDivider(color = BorderColor.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
fun TermsScreen(
    sharedPrefManager: SharedPrefManager,
    onBack: () -> Unit
) {
    var accepted by remember { mutableStateOf(sharedPrefManager.hasAcceptedTerms) }

    SettingsSubPageScaffold(title = "Terms & Conditions", onBack = onBack) {
        if (accepted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E2414))
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Accepted",
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "You have accepted these Terms & Conditions.",
                    color = Color(0xFFC8E6C9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YT_AUTO_TERMS_SECTIONS.forEach { section ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0D0D0D))
                        .border(0.5.dp, BorderColor, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "${section.number}. ${section.title}",
                        color = PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = section.body,
                        color = SecondaryText,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (!accepted) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    sharedPrefManager.hasAcceptedTerms = true
                    sharedPrefManager.termsAcceptedTimestamp = System.currentTimeMillis()
                    accepted = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
            ) {
                Text("I AGREE & CONFIRM", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun DeveloperOptionsScreen(
    context: Context,
    sharedPrefManager: SharedPrefManager,
    onBack: () -> Unit
) {
    var allowPlayback by remember { mutableStateOf(sharedPrefManager.allowPlaybackWhileDriving) }
    var showWarningDialog by remember { mutableStateOf(false) }

    SettingsSubPageScaffold(title = "Developer Options", onBack = onBack) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Bypass Drive Restriction",
                            color = PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Allow video playback while the car is moving. Intended for passengers or stationary testing only.",
                            color = SecondaryText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = allowPlayback,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showWarningDialog = true
                            } else {
                                sharedPrefManager.allowPlaybackWhileDriving = false
                                allowPlayback = false
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = YouTubeRed,
                            uncheckedThumbColor = SecondaryText,
                            uncheckedTrackColor = BorderColor
                        )
                    )
                }

                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 18.dp))

                OutlinedButton(
                    onClick = {
                        sendUrlToCar(sharedPrefManager, "https://m.youtube.com")
                        Toast.makeText(context, "Car screen reset to YouTube Home.", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(AppRadius.pill),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = AppColors.ButtonBg,
                        contentColor = AppColors.TextPrimary
                    ),
                    border = BorderStroke(0.5.dp, AppColors.BorderSubtle)
                ) {
                    Text("Reset car screen to Home", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                }
            }
        }

        if (showWarningDialog) {
            AlertDialog(
                onDismissRequest = { showWarningDialog = false },
                title = { Text("Enable Driving Video Playback?", fontWeight = FontWeight.Bold, color = PrimaryText) },
                text = {
                    Text(
                        "WARNING:\nWatching videos while driving is extremely dangerous and illegal in many regions. It can lead to severe accidents, injury, or death. " +
                            "This feature is intended strictly for passengers or stationary testing.\n\n" +
                            "By proceeding, you assume all liability for any consequences, accidents, or law violations.\n\n" +
                            "Do you wish to proceed?",
                        color = SecondaryText,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            sharedPrefManager.allowPlaybackWhileDriving = true
                            allowPlayback = true
                            showWarningDialog = false
                            Toast.makeText(context, "Bypass Enabled", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("PROCEED", color = YouTubeRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showWarningDialog = false }) {
                        Text("CANCEL", color = PrimaryText)
                    }
                },
                containerColor = AmoledBg,
                textContentColor = PrimaryText
            )
        }
    }
}
