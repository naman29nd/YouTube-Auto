package com.example.youtubeauto.ui.main

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import coil.compose.AsyncImage
import com.example.youtubeauto.data.SharedPrefManager
import com.example.youtubeauto.data.PlaybackSyncManager
import com.example.youtubeauto.data.AppUpdateManager
import com.example.youtubeauto.data.UpdateCheckResult
import com.example.youtubeauto.data.DownloadUpdateResult
import com.example.youtubeauto.data.InstallResult
import com.example.youtubeauto.MainActivity
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog

// YouTube Styling - Absolute AMOLED Black Theme
val AmoledBg = Color(0xFF000000)
val CardBg = Color(0xFF000000) // Pure AMOLED Black
val YouTubeRed = Color(0xFFFF0000)
val PrimaryText = Color(0xFFFFFFFF)
val SecondaryText = Color(0xFFAAAAAA)
val BorderColor = Color(0xFF272727)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val checkResult: UpdateCheckResult? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedApkFile: File? = null,
    val savedToDownloadsNote: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sharedPrefManager = remember { SharedPrefManager(context) }
    val playbackState by PlaybackSyncManager.playbackState.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var urlInput by remember { mutableStateOf(sharedPrefManager.streamUrl) }
    var currentTab by remember { mutableStateOf(0) }
    var updateUiState by remember { mutableStateOf(UpdateUiState()) }

    val triggerLogin = MainActivity.triggerLoginFlow.value
    var showAuthSheet by remember { mutableStateOf(false) }
    var hasAcceptedTerms by remember { mutableStateOf(sharedPrefManager.hasAcceptedTerms) }
    var showFullTermsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(triggerLogin) {
        if (triggerLogin) {
            showAuthSheet = true
            MainActivity.triggerLoginFlow.value = false // Reset trigger
        }
    }

    if (!hasAcceptedTerms && !showFullTermsDialog) {
        FirstLaunchConsentDialog(
            onReadTermsClick = { showFullTermsDialog = true },
            onConfirmClick = {
                sharedPrefManager.hasAcceptedTerms = true
                sharedPrefManager.termsAcceptedTimestamp = System.currentTimeMillis()
                hasAcceptedTerms = true
            }
        )
    }

    if (showFullTermsDialog) {
        FullTermsAndConditionsDialog(
            alreadyAccepted = hasAcceptedTerms,
            onDismiss = { showFullTermsDialog = false },
            onConfirmAndAccept = {
                sharedPrefManager.hasAcceptedTerms = true
                sharedPrefManager.termsAcceptedTimestamp = System.currentTimeMillis()
                hasAcceptedTerms = true
                showFullTermsDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // YouTube Play Icon representation
                        Box(
                            modifier = Modifier
                                .size(28.dp, 20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(YouTubeRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Logo",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "YouTube Auto",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryText,
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Remote",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Light,
                            color = SecondaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AmoledBg
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = CardBg,
                tonalElevation = 0.dp,
                modifier = Modifier.border(BorderStroke(0.5.dp, BorderColor))
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.SettingsRemote, contentDescription = "Remote") },
                    label = { Text("Remote", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = YouTubeRed,
                        unselectedIconColor = SecondaryText,
                        unselectedTextColor = SecondaryText
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    label = { Text("Search", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = YouTubeRed,
                        unselectedIconColor = SecondaryText,
                        unselectedTextColor = SecondaryText
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = "Setup") },
                    label = { Text("Setup", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = YouTubeRed,
                        unselectedIconColor = SecondaryText,
                        unselectedTextColor = SecondaryText
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = YouTubeRed,
                        unselectedIconColor = SecondaryText,
                        unselectedTextColor = SecondaryText
                    )
                )
            }
        },
        containerColor = AmoledBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AmoledBg)
        ) {
            when (currentTab) {
                0 -> RemoteControlTab(
                    playbackState = playbackState,
                    context = context,
                    sharedPrefManager = sharedPrefManager,
                    showAuthSheet = showAuthSheet,
                    onAuthSheetChange = { showAuthSheet = it }
                )
                1 -> SearchTab(
                    urlInput = urlInput,
                    onUrlChange = { urlInput = it },
                    sharedPrefManager = sharedPrefManager,
                    context = context,
                    focusManager = focusManager
                )
                2 -> SetupTab()
                3 -> SettingsTab(
                    sharedPrefManager = sharedPrefManager,
                    context = context,
                    updateUiState = updateUiState,
                    onCheckUpdate = {
                        if (!updateUiState.isChecking && !updateUiState.isDownloading) {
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
                    },
                    onDownloadOrInstall = { available ->
                        val cachedApk = updateUiState.downloadedApkFile
                        if (cachedApk != null && cachedApk.exists()) {
                            updateUiState = updateUiState.copy(errorMessage = null)
                            when (val installRes = AppUpdateManager.installApk(context, cachedApk)) {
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
                                        when (val installRes = AppUpdateManager.installApk(context, dl.apkFile)) {
                                            InstallResult.NeedsInstallPermission -> {
                                                Toast.makeText(
                                                    context,
                                                    "Enable 'Allow from this source', then tap Install Update.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            InstallResult.LaunchedInstaller -> Unit
                                            is InstallResult.Error -> {
                                                updateUiState = updateUiState.copy(errorMessage = installRes.message)
                                            }
                                        }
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
                    },
                    onOpenTerms = { showFullTermsDialog = true }
                )
            }
        }
    }
}

@Composable
fun RemoteControlTab(
    playbackState: com.example.youtubeauto.data.PlaybackState,
    context: Context,
    sharedPrefManager: SharedPrefManager,
    showAuthSheet: Boolean,
    onAuthSheetChange: (Boolean) -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Account Sync Card (Only show if not logged in)
        if (!sharedPrefManager.isUserLoggedIn) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign in to YouTube",
                            color = PrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sync your history, subscriptions, and playlists to the car display.",
                            color = SecondaryText,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            onAuthSheetChange(true)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                    ) {
                        Text("SIGN IN", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Dialog for Google Authentication
        if (showAuthSheet) {
            Dialog(
                onDismissRequest = { onAuthSheetChange(false) }
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.9f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
                    color = AmoledBg
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Google Sign In", color = PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onAuthSheetChange(false) }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = PrimaryText)
                            }
                        }

                        // WebAuthentication WebView
                        AndroidView(
                            factory = { ctx ->
                                android.webkit.WebView(ctx).apply {
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                                    }
                                    webViewClient = object : android.webkit.WebViewClient() {
                                        override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            if (url != null && url.contains("m.youtube.com")) {
                                                val cookieManager = android.webkit.CookieManager.getInstance()
                                                val cookies = cookieManager.getCookie(url)
                                                if (!cookies.isNullOrEmpty()) {
                                                    PlaybackSyncManager.sendCommand("COOKIES:$cookies")
                                                    sharedPrefManager.isUserLoggedIn = true
                                                    onAuthSheetChange(false)
                                                    Toast.makeText(ctx, "Sign in synced to car successfully!", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    }
                                    loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https://m.youtube.com/")
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        // Thumbnail & Metadata Card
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
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Cover Image / Thumbnail Preview
                if (playbackState.videoId.isNotEmpty()) {
                    AsyncImage(
                        model = "https://img.youtube.com/vi/${playbackState.videoId}/0.jpg",
                        contentDescription = "Video Thumbnail",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = "No Stream",
                                tint = SecondaryText,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No Video Active",
                                color = SecondaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title & Channel
                Text(
                    text = playbackState.title.ifEmpty { "Waiting for Connection..." },
                    color = PrimaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = playbackState.channel.ifEmpty { "Ensure YT Auto is open on your car screen" },
                    color = SecondaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                // Buffering State Indicator
                if (playbackState.isBuffering) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(
                            color = YouTubeRed,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buffering video...",
                            color = YouTubeRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Playback Timeline Sync Card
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
                    .padding(16.dp)
            ) {
                var localSliderPosition by remember { mutableStateOf(0f) }
                var isDragging by remember { mutableStateOf(false) }

                // Synchronize state value unless the user is actively dragging
                val sliderValue = if (isDragging) localSliderPosition else playbackState.currentTime.toFloat()
                val duration = playbackState.duration.toFloat()

                // Seek Slider bar
                Slider(
                    value = sliderValue.coerceIn(0f, duration.coerceAtLeast(1f)),
                    onValueChange = {
                        isDragging = true
                        localSliderPosition = it
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        PlaybackSyncManager.sendCommand("var v=document.querySelector('video'); if(v){ v.currentTime = $localSliderPosition; }")
                    },
                    valueRange = 0f..duration.coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = YouTubeRed,
                        activeTrackColor = YouTubeRed,
                        inactiveTrackColor = BorderColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Timeline Timestamps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTime(sliderValue),
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatTime(duration),
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Remote Controls Grid Card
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
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Secondary Controls: Back, Rewind 10s, Forward 10s, Refresh
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back Navigation
                    ControlRoundButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = {
                            PlaybackSyncManager.sendCommand("window.history.back();")
                            Toast.makeText(context, "Navigating Back", Toast.LENGTH_SHORT).show()
                        }
                    )

                    // 10s Rewind
                    ControlRoundButton(
                        icon = Icons.Default.Replay10,
                        contentDescription = "Rewind 10s",
                        onClick = {
                            PlaybackSyncManager.sendCommand("var v=document.querySelector('video'); if(v){ v.currentTime = Math.max(0, v.currentTime - 10); }")
                        }
                    )

                    // Primary Play/Pause Toggle
                    ControlRoundButton(
                        icon = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        onClick = {
                            PlaybackSyncManager.sendCommand("var v=document.querySelector('video'); if(v){ v.paused ? v.play() : v.pause(); }")
                        },
                        isHighlight = true
                    )

                    // 10s Forward
                    ControlRoundButton(
                        icon = Icons.Default.Forward10,
                        contentDescription = "Forward 10s",
                        onClick = {
                            PlaybackSyncManager.sendCommand("var v=document.querySelector('video'); if(v){ v.currentTime = Math.min(v.duration || 0, v.currentTime + 10); }")
                        }
                    )

                    // Refresh page
                    ControlRoundButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        onClick = {
                            PlaybackSyncManager.sendCommand("window.location.reload();")
                            Toast.makeText(context, "Refreshing Display", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Playlists controls: Previous, Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Previous Video
                    Button(
                        onClick = {
                            PlaybackSyncManager.sendCommand(PlaybackSyncManager.SKIP_PREVIOUS_JS)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF272727),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PREVIOUS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    // Next Video
                    Button(
                        onClick = {
                            PlaybackSyncManager.sendCommand(PlaybackSyncManager.SKIP_NEXT_JS)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF272727),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    ) {
                        Text("NEXT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.SkipNext, contentDescription = "Next")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Video Quality Settings Card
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
                    .padding(16.dp)
            ) {
                Text(
                    text = "Video Quality (Resolution)",
                    color = PrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val qualityMap = mapOf(
                    "auto" to "Auto",
                    "hd2160" to "2160p (4K)",
                    "hd1440" to "1440p (2K)",
                    "hd1080" to "1080p (HD)",
                    "hd720" to "720p (HD)",
                    "large" to "480p",
                    "medium" to "360p",
                    "small" to "240p",
                    "tiny" to "144p"
                )

                // If available levels are reported, filter to those, else show standard options
                val availableLevels = if (playbackState.qualityLevels.isNotEmpty()) {
                    playbackState.qualityLevels
                } else {
                    listOf("auto", "hd1080", "hd720", "large", "medium", "small", "tiny")
                }

                val scrollStateQuality = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollStateQuality),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableLevels.forEach { value ->
                        val label = qualityMap[value] ?: value
                        val isSelected = playbackState.currentQuality == value || 
                                         (value == "auto" && (playbackState.currentQuality.isEmpty() || playbackState.currentQuality == "auto"))
                        
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val jsCommand = """
                                    (function() {
                                        var q = '$value';
                                        var player = document.querySelector('.html5-video-player');
                                        if (player) {
                                            if (typeof player.setPlaybackQualityRange === 'function') {
                                                player.setPlaybackQualityRange(q);
                                            }
                                            if (typeof player.setPlaybackQuality === 'function') {
                                                player.setPlaybackQuality(q);
                                            }
                                        }
                                        // Dismiss any accidental overlays
                                        var scrim = document.querySelector('.ytm-menu-scrim, .dialog-scrim');
                                        if (scrim) scrim.click();
                                    })();
                                """.trimIndent()
                                PlaybackSyncManager.sendCommand(jsCommand)
                                Toast.makeText(context, "Requesting quality: $label", Toast.LENGTH_SHORT).show()
                            },
                            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = YouTubeRed,
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF272727),
                                labelColor = SecondaryText
                            ),
                            border = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTab(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    sharedPrefManager: SharedPrefManager,
    context: Context,
    focusManager: androidx.compose.ui.focus.FocusManager
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
                Text(
                    text = "Search YouTube",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryText,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = LocalTextStyle.current.copy(color = PrimaryText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = YouTubeRed,
                        unfocusedBorderColor = BorderColor,
                        focusedLabelColor = YouTubeRed,
                        unfocusedLabelColor = SecondaryText,
                        cursorColor = YouTubeRed
                    ),
                    placeholder = { Text("Search videos or paste YouTube link...", color = SecondaryText) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (urlInput.isNotBlank()) {
                                val formatted = formatStreamInput(urlInput)
                                sendUrlToCar(sharedPrefManager, formatted)
                                Toast.makeText(context, "Search sent to car screen!", Toast.LENGTH_SHORT).show()
                                focusManager.clearFocus()
                            }
                        }
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Shortcuts Title
                Text(
                    text = "Shortcuts:",
                    fontSize = 12.sp,
                    color = SecondaryText,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetButton(label = "YouTube Home", url = "https://m.youtube.com", onUrlChange = onUrlChange)
                    PresetButton(label = "Trending", url = "https://m.youtube.com/feed/trending", onUrlChange = onUrlChange)
                    PresetButton(label = "Subscriptions", url = "https://m.youtube.com/feed/subscriptions", onUrlChange = onUrlChange)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            val formatted = formatStreamInput(urlInput)
                            sendUrlToCar(sharedPrefManager, formatted)
                            Toast.makeText(context, "Sent to car screen successfully!", Toast.LENGTH_SHORT).show()
                            focusManager.clearFocus()
                        } else {
                            Toast.makeText(context, "Please enter a search query or URL", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PLAY ON CAR DISPLAY", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun SetupTab() {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "Car Connection Guide",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryText,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "Follow these guidelines to display the app in your car.",
            fontSize = 13.sp,
            color = SecondaryText,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        InstructionStepCard(
            number = 1,
            title = "Unlock Android Auto Developer settings",
            description = "Search for 'Android Auto' in your phone's main settings. Scroll to the bottom and tap 'Version' 10 times consecutively until Developer Options are unlocked."
        )

        Spacer(modifier = Modifier.height(10.dp))

        InstructionStepCard(
            number = 2,
            title = "Enable Unknown Sources",
            description = "Tap the three dots in the top-right corner of Android Auto settings. Go to 'Developer settings', scroll down, and check the box for 'Unknown sources'."
        )

        Spacer(modifier = Modifier.height(10.dp))

        InstructionStepCard(
            number = 3,
            title = "Connect & Sideload",
            description = "To use the app in your car, make sure to install it via KingInstaller to bypass safety blocks. Plug your phone into the car's USB port and select YT Auto."
        )
    }
}

@Composable
fun SettingsTab(
    sharedPrefManager: SharedPrefManager,
    context: Context,
    updateUiState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadOrInstall: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onOpenTerms: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "System Diagnostics",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryText,
            modifier = Modifier.padding(bottom = 16.dp)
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
                    .padding(20.dp)
            ) {
                DiagnosticItem(label = "Synced URL", value = sharedPrefManager.streamUrl)
                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 12.dp))
                DiagnosticItem(label = "Companion Status", value = "Connected & Active")
                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 12.dp))
                DiagnosticItem(label = "Package Identifier", value = context.packageName)

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedButton(
                    onClick = {
                        sendUrlToCar(sharedPrefManager, "https://m.youtube.com")
                        Toast.makeText(context, "Preferences Reset Successfully!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = YouTubeRed),
                    border = BorderStroke(1.dp, BorderColor)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RESET DEFAULT URL PREFERENCES", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Version & Developer Settings Card
        val installedVersionName = remember { AppUpdateManager.getInstalledVersionName(context) }
        val installedVersionCode = remember { AppUpdateManager.getInstalledVersionCode(context) }

        var tapCount by remember { mutableStateOf(0) }
        var isDevMode by remember { mutableStateOf(sharedPrefManager.isDeveloperModeEnabled) }
        var allowPlayback by remember { mutableStateOf(sharedPrefManager.allowPlaybackWhileDriving) }
        var showWarningDialog by remember { mutableStateOf(false) }

        // App Updates Card (GitHub Releases)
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
                            text = "App Updates",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryText
                        )
                        Text(
                            text = "Current version: v$installedVersionName",
                            fontSize = 12.sp,
                            color = SecondaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = "Updates",
                        tint = YouTubeRed
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onCheckUpdate,
                    enabled = !updateUiState.isChecking && !updateUiState.isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF272727),
                        contentColor = PrimaryText
                    )
                ) {
                    if (updateUiState.isChecking) {
                        CircularProgressIndicator(
                            color = YouTubeRed,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CHECKING GITHUB...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CHECK APP UPDATE", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                when (val result = updateUiState.checkResult) {
                    is UpdateCheckResult.UpToDate -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0E2414))
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Up to date",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = result.message,
                                color = Color(0xFFC8E6C9),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    is UpdateCheckResult.Error -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = result.message,
                            color = YouTubeRed,
                            fontSize = 12.sp
                        )
                    }

                    is UpdateCheckResult.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = BorderColor)
                        Spacer(modifier = Modifier.height(14.dp))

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

                        Spacer(modifier = Modifier.height(16.dp))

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
                        } else {
                            val cachedApk = updateUiState.downloadedApkFile
                            Button(
                                onClick = { onDownloadOrInstall(result) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (cachedApk != null && cachedApk.exists()) "INSTALL DOWNLOADED APK" else "DOWNLOAD & UPDATE",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (updateUiState.savedToDownloadsNote) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Also saved to Downloads/YT Auto. If Android Auto hides the app after updating directly, open King Installer and install the saved APK from there.",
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

        Spacer(modifier = Modifier.height(16.dp))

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
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "App Information",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryText,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("App Version", color = SecondaryText, fontSize = 14.sp)
                    Text(
                        text = "Version $installedVersionName (Build $installedVersionCode)",
                        color = PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            if (!isDevMode) {
                                tapCount++
                                if (tapCount >= 10) {
                                    sharedPrefManager.isDeveloperModeEnabled = true
                                    isDevMode = true
                                    Toast.makeText(context, "Developer Mode Unlocked!", Toast.LENGTH_LONG).show()
                                } else if (tapCount >= 5) {
                                    Toast.makeText(context, "You are now ${10 - tapCount} taps away from being a developer.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTerms() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Terms & Conditions", color = SecondaryText, fontSize = 14.sp)
                    Text(
                        text = if (sharedPrefManager.hasAcceptedTerms) "View (Accepted)" else "View Terms",
                        color = YouTubeRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isDevMode) {
                    HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        text = "Developer Options",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = YouTubeRed,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bypass Drive Restriction", color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Allow video playback while driving. Warning: Dangerous & Illegal!", color = SecondaryText, fontSize = 11.sp, lineHeight = 14.sp)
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
                }
            }
        }

        // Warning Dialog for Driving Video Playback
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
                            Toast.makeText(context, "Bypass Enabled!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("PROCEED", color = YouTubeRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { 
                            showWarningDialog = false 
                        }
                    ) {
                        Text("CANCEL", color = PrimaryText)
                    }
                },
                containerColor = AmoledBg,
                textContentColor = PrimaryText
            )
        }
    }
}

@Composable
fun ControlRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isHighlight: Boolean = false
) {
    val size = if (isHighlight) 56.dp else 44.dp
    val iconSize = if (isHighlight) 28.dp else 20.dp
    val containerBg = if (isHighlight) YouTubeRed else Color(0xFF272727)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerBg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun PresetButton(
    label: String,
    url: String,
    onUrlChange: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .clickable { onUrlChange(url) }
            .border(0.5.dp, BorderColor, RoundedCornerShape(8.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF272727)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = PrimaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun InstructionStepCard(
    number: Int,
    title: String,
    description: String
) {
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
            .border(0.5.dp, BorderColor, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(YouTubeRed.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number.toString(),
                        color = YouTubeRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryText,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expand",
                    tint = SecondaryText
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = SecondaryText,
                    modifier = Modifier.padding(top = 10.dp, start = 36.dp)
                )
            }
        }
    }
}

@Composable
fun DiagnosticItem(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = SecondaryText,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = PrimaryText,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

fun formatTime(seconds: Float): String {
    val totalSeconds = seconds.toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format("%d:%02d", minutes, secs)
    }
}

fun sendUrlToCar(sharedPrefManager: SharedPrefManager, url: String) {
    if (sharedPrefManager.streamUrl == url) {
        val quoted = org.json.JSONObject.quote(url)
        PlaybackSyncManager.sendCommand(
            "if (document.fullscreenElement) { document.exitFullscreen(); } window.location.href = $quoted;"
        )
    } else {
        sharedPrefManager.streamUrl = url
    }
}

fun formatStreamInput(input: String): String {
    val trimmed = input.trim()
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return trimmed
    }
    if (trimmed.contains(".") && !trimmed.contains(" ")) {
        return "https://$trimmed"
    }
    val encodedQuery = java.net.URLEncoder.encode(trimmed, "UTF-8")
    return "https://m.youtube.com/results?search_query=$encodedQuery"
}
