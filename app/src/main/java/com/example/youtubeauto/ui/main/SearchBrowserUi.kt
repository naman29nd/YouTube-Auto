package com.example.youtubeauto.ui.main

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.youtubeauto.data.PlaybackSyncManager
import com.example.youtubeauto.data.RemoteConnectionState
import com.example.youtubeauto.data.YouTubeContinuation
import com.example.youtubeauto.data.YouTubeSearchRepository
import com.example.youtubeauto.data.YouTubeSearchResult
import com.example.youtubeauto.data.YouTubeSearchVideo
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius
import com.example.youtubeauto.theme.AppSpacing
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun SearchTab(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    connectionState: RemoteConnectionState,
    context: Context,
    focusManager: androidx.compose.ui.focus.FocusManager
) {
    val coroutineScope = rememberCoroutineScope()
    val delivery by PlaybackSyncManager.remoteDelivery.collectAsState()
    val listState = rememberLazyListState()

    var autoFullscreen by rememberSaveable { mutableStateOf(true) }
    var isSearching by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var videos by remember { mutableStateOf<List<YouTubeSearchVideo>>(emptyList()) }
    var continuation by remember { mutableStateOf<YouTubeContinuation?>(null) }
    var lastLoadedQuery by rememberSaveable { mutableStateOf("") }

    var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var loadMoreJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var searchGeneration by remember { mutableIntStateOf(0) }
    var autoLoadSuppressed by remember { mutableStateOf(false) }

    val browseTopics = remember {
        listOf(
            "Trending" to "trending music videos",
            "Music" to "top music hits",
            "Podcasts" to "popular video podcasts",
            "Comedy" to "stand up comedy",
            "Car Home" to "__CAR_HOME__"
        )
    }

    val isDirectUrl = YouTubeSearchRepository.isDirectUrlInput(urlInput)

    val runPhoneSearch: (String) -> Unit = { queryText ->
        val trimmed = queryText.trim()
        if (trimmed.isEmpty()) {
            Toast.makeText(context, "Enter a search query or YouTube link", Toast.LENGTH_SHORT).show()
        } else {
            focusManager.clearFocus()
            searchJob?.cancel()
            loadMoreJob?.cancel()
            val requestId = ++searchGeneration
            isSearching = true
            isLoadingMore = false
            autoLoadSuppressed = false
            searchError = null
            loadMoreError = null
            continuation = null
            searchJob = coroutineScope.launch {
                val result = YouTubeSearchRepository.searchVideos(trimmed)
                if (requestId != searchGeneration) return@launch
                when (result) {
                    is YouTubeSearchResult.Success -> {
                        videos = result.videos.distinctBy { it.videoId }
                        continuation = result.continuation
                        lastLoadedQuery = trimmed
                        isSearching = false
                    }
                    is YouTubeSearchResult.Error -> {
                        videos = emptyList()
                        continuation = null
                        lastLoadedQuery = trimmed
                        searchError = result.message
                        isSearching = false
                    }
                }
            }
        }
    }

    val triggerLoadMore: () -> Unit = {
        val activeCont = continuation
        if (activeCont != null && !isLoadingMore && !isSearching) {
            val requestId = searchGeneration
            isLoadingMore = true
            loadMoreError = null
            loadMoreJob?.cancel()
            loadMoreJob = coroutineScope.launch {
                val existingIds = videos.mapTo(HashSet()) { it.videoId }
                val more = YouTubeSearchRepository.loadMoreVideos(activeCont, existingIds)
                if (requestId != searchGeneration) return@launch
                when (more) {
                    is YouTubeSearchResult.Success -> {
                        val currentIds = videos.mapTo(HashSet()) { it.videoId }
                        val uniqueNewVideos = more.videos.filter { currentIds.add(it.videoId) }
                        if (uniqueNewVideos.isNotEmpty()) {
                            videos = videos + uniqueNewVideos
                            autoLoadSuppressed = false
                        } else {
                            // Stop auto-paging if YouTube keeps returning empty pages.
                            autoLoadSuppressed = true
                        }
                        continuation = more.continuation
                        isLoadingMore = false
                    }
                    is YouTubeSearchResult.Error -> {
                        loadMoreError = more.message
                        isLoadingMore = false
                    }
                }
            }
        }
    }

    val sendRawToCar: () -> Unit = {
        if (urlInput.isNotBlank()) {
            val formatted = formatStreamInput(urlInput)
            val shouldFullscreen = autoFullscreen && YouTubeSearchRepository.isDirectVideoUrl(formatted)
            PlaybackSyncManager.requestRemotePage(formatted, enterFullscreenOnOpen = shouldFullscreen)
            focusManager.clearFocus()
        } else {
            Toast.makeText(context, "Enter a search query or YouTube link", Toast.LENGTH_SHORT).show()
        }
    }

    val playVideoOnCar: (YouTubeSearchVideo) -> Unit = { video ->
        val watchUrl = "https://m.youtube.com/watch?v=${video.videoId}"
        PlaybackSyncManager.requestRemotePage(watchUrl, enterFullscreenOnOpen = autoFullscreen)
        focusManager.clearFocus()
        Toast.makeText(
            context,
            if (autoFullscreen) "Playing fullscreen on car display…" else "Opening on car display…",
            Toast.LENGTH_SHORT
        ).show()
    }

    // Load initial Trending videos once so back-seat passengers can browse immediately.
    LaunchedEffect(Unit) {
        if (videos.isEmpty() && lastLoadedQuery.isEmpty() && !isSearching) {
            val requestId = ++searchGeneration
            isSearching = true
            val initial = YouTubeSearchRepository.searchVideos("trending music videos")
            if (requestId != searchGeneration) return@LaunchedEffect
            when (initial) {
                is YouTubeSearchResult.Success -> {
                    videos = initial.videos.distinctBy { it.videoId }
                    continuation = initial.continuation
                    lastLoadedQuery = "trending music videos"
                }
                is YouTubeSearchResult.Error -> {
                    searchError = initial.message
                }
            }
            isSearching = false
        }
    }

    // Automatically load the next page of videos when scrolling near the end of the list.
    LaunchedEffect(listState, videos.size, continuation, isSearching, isLoadingMore, loadMoreError, autoLoadSuppressed) {
        if (continuation == null || isSearching || isLoadingMore || loadMoreError != null || autoLoadSuppressed) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd) {
                    triggerLoadMore()
                }
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search_header") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AppColors.BgBlack,
                shape = RoundedCornerShape(AppRadius.card),
                border = BorderStroke(1.dp, PanelRim)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelFill)
                        .padding(AppSpacing.lg)
                ) {
                    Text(
                        text = "Search & Browse",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary
                    )
                    Text(
                        text = "Browse videos right on your phone and tap any video to play on Android Auto.",
                        fontSize = 13.sp,
                        color = AppColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = AppSpacing.standard)
                    )

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppRadius.chip),
                        textStyle = LocalTextStyle.current.copy(color = AppColors.TextPrimary, fontSize = 15.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = AppColors.SurfaceSecondary,
                            unfocusedContainerColor = AppColors.SurfaceSecondary,
                            focusedBorderColor = AppColors.RedPrimary,
                            unfocusedBorderColor = PanelRim,
                            cursorColor = AppColors.RedPrimary
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = AppColors.TextSecondary
                            )
                        },
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = AppColors.TextSecondary
                                    )
                                }
                            }
                        },
                        placeholder = {
                            Text("Search videos or paste YouTube link…", color = AppColors.TextTertiary)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (isDirectUrl) sendRawToCar() else runPhoneSearch(urlInput)
                            }
                        )
                    )

                    Spacer(modifier = Modifier.height(AppSpacing.md))

                    RemoteActionButton(
                        onClick = {
                            if (isDirectUrl) sendRawToCar() else runPhoneSearch(urlInput)
                        },
                        enabled = !isSearching,
                        modifier = Modifier.fillMaxWidth(),
                        primary = true
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                color = AppColors.TextPrimary,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(AppSpacing.sm))
                            Text("Searching YouTube…", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Icon(
                                imageVector = if (isDirectUrl) Icons.Default.PlayArrow else Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(AppSpacing.sm))
                            Text(
                                text = if (isDirectUrl) "Play link on car display" else "Search videos",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (!isDirectUrl && urlInput.isNotBlank()) {
                        TextButton(
                            onClick = sendRawToCar,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Or open search results page on car screen",
                                color = AppColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        browseTopics.forEach { (label, query) ->
                            val isSelected = lastLoadedQuery.equals(query, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .controlSurface(RoundedCornerShape(AppRadius.chip), primary = isSelected)
                                    .clickable {
                                        if (query == "__CAR_HOME__") {
                                            PlaybackSyncManager.requestRemotePage("https://m.youtube.com")
                                            Toast.makeText(context, "Opening YouTube Home on car screen…", Toast.LENGTH_SHORT).show()
                                        } else {
                                            runPhoneSearch(query)
                                        }
                                    }
                                    .padding(horizontal = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = AppColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadius.chip))
                            .background(AppColors.SurfaceSecondary)
                            .clickable { autoFullscreen = !autoFullscreen }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = null,
                                tint = if (autoFullscreen) AppColors.RedPrimary else AppColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open picked video fullscreen on car",
                                color = AppColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Switch(
                            checked = autoFullscreen,
                            onCheckedChange = { autoFullscreen = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppColors.RedPrimary,
                                uncheckedThumbColor = AppColors.TextSecondary,
                                uncheckedTrackColor = AppColors.ButtonBg
                            )
                        )
                    }
                }
            }
        }

        item(key = "delivery_status") {
            RemoteDeliveryCard(connectionState, delivery)
        }

        if (!searchError.isNullOrBlank()) {
            item(key = "search_error") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = AppColors.BgBlack,
                    shape = RoundedCornerShape(AppRadius.card),
                    border = BorderStroke(1.dp, PanelRim)
                ) {
                    Text(
                        text = searchError.orEmpty(),
                        color = AppColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .background(PanelFill)
                            .padding(AppSpacing.standard)
                    )
                }
            }
        }

        if (videos.isNotEmpty()) {
            item(key = "results_title") {
                Text(
                    text = if (lastLoadedQuery == "YouTube Home") "Browse videos" else "Results for \"$lastLoadedQuery\"",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            items(videos, key = { it.videoId }) { video ->
                SearchVideoResultCard(
                    video = video,
                    onClick = { playVideoOnCar(video) }
                )
            }

            item(key = "load_more_footer") {
                SearchResultsFooter(
                    totalVideos = videos.size,
                    hasMore = continuation != null,
                    isLoadingMore = isLoadingMore,
                    loadMoreError = loadMoreError,
                    onLoadMore = triggerLoadMore
                )
            }
        }
    }
}

@Composable
private fun SearchResultsFooter(
    totalVideos: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: String?,
    onLoadMore: () -> Unit
) {
    when {
        isLoadingMore -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    color = AppColors.RedPrimary,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Loading more videos…",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        loadMoreError != null -> {
            RemoteActionButton(
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                primary = false
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Couldn’t load more · Tap to retry", fontSize = 13.sp)
            }
        }
        hasMore -> {
            RemoteActionButton(
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                primary = false
            ) {
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Load more videos", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Showing $totalVideos videos",
                    color = AppColors.TextTertiary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SearchVideoResultCard(
    video: YouTubeSearchVideo,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelFill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(AppColors.SurfaceSecondary)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                if (video.durationText.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        color = if (video.isLive) AppColors.RedPrimary else Color.Black.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = video.durationText,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(AppRadius.chip))
                        .background(AppColors.SurfaceSecondary)
                        .border(0.8.dp, AppColors.BorderSubtle, RoundedCornerShape(AppRadius.chip)),
                    contentAlignment = Alignment.Center
                ) {
                    val initial = video.channel.firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
                    Text(
                        text = initial,
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (video.channelAvatarUrl.isNotEmpty()) {
                        AsyncImage(
                            model = video.channelAvatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = listOf(video.channel, video.viewAndAgeText)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .controlSurface(RoundedCornerShape(18.dp), primary = true),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play on car display",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
