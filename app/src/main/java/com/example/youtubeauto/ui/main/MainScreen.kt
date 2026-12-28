package com.example.youtubeauto.ui.main

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.navigation3.runtime.NavKey
import com.example.youtubeauto.AppInfoRoute
import com.example.youtubeauto.AppUpdatesRoute
import com.example.youtubeauto.DeveloperOptionsRoute
import com.example.youtubeauto.MainActivity
import com.example.youtubeauto.TermsRoute
import com.example.youtubeauto.data.AppUpdateManager
import com.example.youtubeauto.data.PlaybackState
import com.example.youtubeauto.data.PlaybackSyncManager
import com.example.youtubeauto.data.RemoteConnectionState
import com.example.youtubeauto.data.RemoteDelivery
import com.example.youtubeauto.data.RemoteDeliveryStatus
import com.example.youtubeauto.data.SharedPrefManager
import com.example.youtubeauto.data.UpdateCheckResult
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius
import com.example.youtubeauto.theme.AppSpacing
import java.io.File
import java.util.Locale

// Shared theme aliases pointing to centralized design tokens
val AmoledBg = AppColors.BgBlack
val CardBg = AppColors.CardPrimary
val YouTubeRed = AppColors.RedPrimary
val PrimaryText = AppColors.TextPrimary
val SecondaryText = AppColors.TextSecondary
val BorderColor = AppColors.BorderSubtle

data class UpdateUiState(
    val isChecking: Boolean = false,
    val checkResult: UpdateCheckResult? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val isInstalling: Boolean = false,
    val downloadedApkFile: File? = null,
    val savedToDownloadsNote: Boolean = false,
    val errorMessage: String? = null
)

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null,
    developerModeEnabled: Boolean = false
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sharedPrefManager = remember { SharedPrefManager(context) }
    val playbackState by PlaybackSyncManager.playbackState.collectAsState()
    val connectionState by PlaybackSyncManager.connectionState.collectAsState()
    val selectedQualityPreference by PlaybackSyncManager.selectedQualityPreference.collectAsState()

    var urlInput by rememberSaveable { mutableStateOf("") }
    val pager = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    val currentTab = pager.currentPage
    val selectPage: (Int) -> Unit = { page ->
        scope.launch { pager.animateScrollToPage(page) }
    }

    val triggerLogin = MainActivity.triggerLoginFlow.value
    var showAuthSheet by remember { mutableStateOf(false) }
    var isUserLoggedIn by remember { mutableStateOf(sharedPrefManager.isUserLoggedIn) }
    var hasAcceptedTerms by remember { mutableStateOf(sharedPrefManager.hasAcceptedTerms) }
    var showFullTermsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(triggerLogin) {
        if (triggerLogin) {
            showAuthSheet = true
            MainActivity.triggerLoginFlow.value = false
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

    if (showAuthSheet) {
        var authWebView by remember { mutableStateOf<android.webkit.WebView?>(null) }
        var authHandled by remember { mutableStateOf(false) }

        DisposableEffect(Unit) {
            onDispose {
                authWebView?.apply {
                    stopLoading()
                    loadUrl("about:blank")
                    destroy()
                }
                authWebView = null
            }
        }

        Dialog(onDismissRequest = { showAuthSheet = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(AppRadius.card)),
                shape = RoundedCornerShape(AppRadius.card),
                color = AppColors.BgBlack
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.standard),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Google Sign In",
                            color = AppColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { showAuthSheet = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = AppColors.TextPrimary)
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            android.webkit.WebView(ctx).apply {
                                authWebView = this
                                val cookieManager = android.webkit.CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                                }
                                webViewClient = object : android.webkit.WebViewClient() {
                                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (authHandled || url.isNullOrBlank()) return
                                        val host = runCatching { android.net.Uri.parse(url).host?.lowercase() }.getOrNull() ?: return
                                        val isYouTubeHost = host == "m.youtube.com" || host == "www.youtube.com" || host == "youtube.com"
                                        if (!isYouTubeHost) return

                                        val ytCookies = cookieManager.getCookie("https://m.youtube.com").orEmpty()
                                        val hasAuthCookie = listOf("SAPISID=", "__Secure-3PAPISID=", "SID=", "__Secure-1PSID=")
                                            .any { ytCookies.contains(it) }
                                        if (hasAuthCookie) {
                                            authHandled = true
                                            cookieManager.flush()
                                            sharedPrefManager.isUserLoggedIn = true
                                            isUserLoggedIn = true
                                            val carConnected = PlaybackSyncManager.connectionState.value.hasRemoteControls &&
                                                PlaybackSyncManager.onCommandTriggered != null
                                            if (carConnected) {
                                                PlaybackSyncManager.sendCommand(PlaybackSyncManager.SYNC_LOGIN_RELOAD)
                                            }
                                            showAuthSheet = false
                                            val msg = if (carConnected) {
                                                "Signed in and synced to car!"
                                            } else {
                                                "Signed in! Will load automatically when car connects."
                                            }
                                            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                                loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    val headerSubtitle = when (currentTab) {
        0 -> "Remote"
        1 -> "Search"
        2 -> "Setup"
        else -> "Settings"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AppColors.BgBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            RemoteHeader(
                connectionState = connectionState,
                subtitle = headerSubtitle
            )
        },
        bottomBar = {
            BottomNavigationBar(
                currentTab = currentTab,
                onSelectTab = selectPage
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            verticalAlignment = Alignment.Top
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(Modifier.widthIn(max = RemoteContentWidth).fillMaxWidth()) {
                    when (page) {
                        0 -> RemoteControlTab(
                            playbackState = playbackState,
                            connectionState = connectionState,
                            selectedQualityPreference = selectedQualityPreference,
                            context = context,
                            isUserLoggedIn = isUserLoggedIn,
                            onOpenAuth = { showAuthSheet = true },
                            onOpenSearch = { selectPage(1) },
                            onOpenSetup = { selectPage(2) }
                        )
                        1 -> SearchTab(
                            urlInput = urlInput,
                            onUrlChange = { urlInput = it },
                            connectionState = connectionState,
                            context = context,
                            focusManager = focusManager
                        )
                        2 -> SetupTab(context = context)
                        3 -> SettingsTab(
                            context = context,
                            developerModeEnabled = developerModeEnabled,
                            onNavigate = onItemClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteControlTab(
    playbackState: PlaybackState,
    connectionState: RemoteConnectionState,
    selectedQualityPreference: String,
    context: Context,
    isUserLoggedIn: Boolean,
    onOpenAuth: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSetup: () -> Unit
) {
    val isConnected = connectionState.hasRemoteControls
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 12.dp, end = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Main Cohesive Media Controller Card (Thumbnail + Metadata + Seek Bar + Controls + Prev/Next)
        val carFullscreen by PlaybackSyncManager.carFullscreen.collectAsState()
        NowPlayingCard(
            playbackState = playbackState,
            connectionState = connectionState,
            carFullscreen = carFullscreen,
            onToggleCarFullscreen = { PlaybackSyncManager.requestCarFullscreen(!carFullscreen) },
            onPlayPause = {
                PlaybackSyncManager.sendCommand("${ACTIVE_VIDEO_JS}if(v){ v.paused ? v.play() : v.pause(); }")
            },
            onRewind10 = {
                PlaybackSyncManager.sendCommand("${ACTIVE_VIDEO_JS}if(v){ v.currentTime = Math.max(0, v.currentTime - 10); }")
            },
            onForward10 = {
                PlaybackSyncManager.sendCommand("${ACTIVE_VIDEO_JS}if(v){ var nt = v.currentTime + 10; if (isFinite(v.duration) && v.duration > 0 && nt > v.duration) { nt = v.duration; } v.currentTime = nt; }")
            },
            onPrevious = {
                PlaybackSyncManager.sendCommand(PlaybackSyncManager.SKIP_PREVIOUS_JS)
            },
            onNext = {
                PlaybackSyncManager.sendCommand(PlaybackSyncManager.SKIP_NEXT_JS)
            },
            onSeekTo = { targetSeconds ->
                PlaybackSyncManager.sendCommand("${ACTIVE_VIDEO_JS}if(v){ v.currentTime = $targetSeconds; }")
            },
            onNavigateBack = {
                PlaybackSyncManager.sendCommand("window.history.back();")
                Toast.makeText(context, "Navigating back", Toast.LENGTH_SHORT).show()
            },
            onReloadCarScreen = {
                PlaybackSyncManager.sendCommand("window.location.reload();")
                Toast.makeText(context, "Reloading car display", Toast.LENGTH_SHORT).show()
            },
            onOpenSetup = onOpenSetup,
            onOpenSearch = onOpenSearch
        )

        // Video Quality Card
        VideoQualitySelector(
            availableLevels = playbackState.qualityLevels,
            selectedPreference = selectedQualityPreference,
            activeStreamingQuality = playbackState.currentQuality,
            enabled = isConnected && playbackState.videoId.isNotEmpty(),
            onSelectQuality = { qualityKey, displayLabel ->
                PlaybackSyncManager.updateSelectedQualityPreference(qualityKey)
                val quotedQuality = org.json.JSONObject.quote(qualityKey)
                val jsCommand = """
                    (function() {
                        var q = $quotedQuality;
                        var player = document.querySelector('.html5-video-player');
                        if (player) {
                            if (typeof player.setPlaybackQualityRange === 'function') {
                                player.setPlaybackQualityRange(q);
                            }
                            if (typeof player.setPlaybackQuality === 'function') {
                                player.setPlaybackQuality(q);
                            }
                        }
                        var scrim = document.querySelector('.ytm-menu-scrim, .dialog-scrim');
                        if (scrim) scrim.click();
                    })();
                """.trimIndent()
                PlaybackSyncManager.sendCommand(jsCommand)
                Toast.makeText(context, "Requested quality: $displayLabel", Toast.LENGTH_SHORT).show()
            }
        )

        // Optional compact Sign-in banner when user hasn't linked Google account yet
        if (!isUserLoggedIn) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AppColors.CardPrimary,
                shape = RoundedCornerShape(AppRadius.card),
                border = BorderStroke(1.dp, AppColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.standard, vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign in to YouTube",
                            color = AppColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Sync subscriptions and watch history to your car.",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(AppSpacing.md))
                    Button(
                        onClick = onOpenAuth,
                        shape = RoundedCornerShape(AppRadius.pill),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.RedPrimary,
                            contentColor = AppColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Sign in", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RemoteDeliveryCard(connectionState: RemoteConnectionState, delivery: RemoteDelivery?) {
    val status = delivery?.status
    val isFailure = status == RemoteDeliveryStatus.LOAD_FAILED ||
        status == RemoteDeliveryStatus.CONNECTION_LOST || status == RemoteDeliveryStatus.TIMED_OUT
    val title = when (status) {
        RemoteDeliveryStatus.WAITING_FOR_DISPLAY -> "Waiting for car display"
        RemoteDeliveryStatus.LOADING -> "Opening on car display…"
        RemoteDeliveryStatus.OPENED -> "Opened on car display"
        RemoteDeliveryStatus.LOAD_FAILED -> "Car display couldn’t load the page"
        RemoteDeliveryStatus.CONNECTION_LOST -> "Car display disconnected"
        RemoteDeliveryStatus.TIMED_OUT -> "Car display didn’t confirm the page"
        null -> when (connectionState) {
            RemoteConnectionState.DISCONNECTED -> "Car display disconnected"
            RemoteConnectionState.CONNECTING -> "Car app open · starting display"
            RemoteConnectionState.CONNECTED -> "Car display ready"
            RemoteConnectionState.DISPLAY_PAUSED -> "Car display temporarily unavailable"
        }
    }
    val detail = when {
        status == RemoteDeliveryStatus.WAITING_FOR_DISPLAY -> "Your latest request will send automatically when the display is ready."
        status == RemoteDeliveryStatus.CONNECTION_LOST -> "Reconnect your car display and retry."
        status == null && connectionState == RemoteConnectionState.DISCONNECTED ->
            "Open YouTube Auto on the car display. You can send a search or link in the meantime."
        else -> null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Row(
            modifier = Modifier.background(PanelFill).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status == RemoteDeliveryStatus.LOADING) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                val (icon, tint) = when {
                    isFailure -> Icons.Default.ErrorOutline to AppColors.StatusError
                    status == RemoteDeliveryStatus.OPENED -> Icons.Default.CheckCircle to AppColors.StatusConnected
                    else -> Icons.Default.DirectionsCar to AppColors.TextSecondary
                }
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }

            Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(title, color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (detail != null) {
                    Text(detail, color = AppColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }

            if (isFailure) {
                TextButton(onClick = { PlaybackSyncManager.requestRemotePage(delivery.request.url) }) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
fun SettingsTab(
    context: Context,
    developerModeEnabled: Boolean,
    onNavigate: (NavKey) -> Unit
) {
    val installedVersionName = remember { AppUpdateManager.getInstalledVersionName(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, bottom = 20.dp)
    ) {
        Text(
            text = "App settings",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.TextPrimary,
            modifier = Modifier.padding(bottom = AppSpacing.md)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = AppColors.BgBlack,
            shape = RoundedCornerShape(AppRadius.card),
            border = BorderStroke(1.dp, PanelRim)
        ) {
            Column(modifier = Modifier.fillMaxWidth().background(PanelFill)) {
                SettingsMenuRow(
                    icon = Icons.Default.SystemUpdate,
                    title = "App updates",
                    subtitle = "Version $installedVersionName · Check for updates",
                    onClick = { onNavigate(AppUpdatesRoute) }
                )
                HorizontalDivider(color = AppColors.BorderSubtle)
                SettingsMenuRow(
                    icon = Icons.Default.Info,
                    title = "App information",
                    subtitle = "Version details and latest features",
                    onClick = { onNavigate(AppInfoRoute) }
                )
                HorizontalDivider(color = AppColors.BorderSubtle)
                SettingsMenuRow(
                    icon = Icons.Default.Gavel,
                    title = "Terms & conditions",
                    subtitle = "Safety rules and legal policy",
                    onClick = { onNavigate(TermsRoute) }
                )
            }
        }

        if (developerModeEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AppColors.BgBlack,
                shape = RoundedCornerShape(AppRadius.card),
                border = BorderStroke(1.dp, PanelRim)
            ) {
                Box(modifier = Modifier.background(PanelFill)) {
                    SettingsMenuRow(
                        icon = Icons.Default.Build,
                        title = "Developer options",
                        subtitle = "Driving bypass and advanced controls",
                        onClick = { onNavigate(DeveloperOptionsRoute) }
                    )
                }
            }
        }
    }
}

private const val ACTIVE_VIDEO_JS =
    "var vs=document.querySelectorAll('video'),v=null;for(var i=0;i<vs.length;i++){var c=vs[i];if(c.src&&(c.currentTime>0||!c.paused||c.className.indexOf('html5-main-video')!==-1)){v=c;break;}}if(!v&&vs.length){v=vs[0];}"

fun formatTime(seconds: Float): String {
    val totalSeconds = seconds.toInt().coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    }
}

fun sendUrlToCar(sharedPrefManager: SharedPrefManager, url: String) {
    if (PlaybackSyncManager.connectionState.value != RemoteConnectionState.CONNECTED) {
        sharedPrefManager.streamUrl = url
    }
    PlaybackSyncManager.requestRemotePage(url)
}

fun formatStreamInput(input: String): String {
    val trimmed = input.trim()
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return trimmed
    }
    if (com.example.youtubeauto.data.YouTubeSearchRepository.isDirectUrlInput(trimmed)) {
        return "https://$trimmed"
    }
    val encodedQuery = java.net.URLEncoder.encode(trimmed, "UTF-8")
    return "https://m.youtube.com/results?search_query=$encodedQuery"
}
