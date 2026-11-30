package com.example.youtubeauto.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.youtubeauto.data.PlaybackState
import com.example.youtubeauto.data.RemoteConnectionState
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius
import com.example.youtubeauto.theme.AppSpacing

/**
 * Top application bar featuring YouTube Auto branding on the left and
 * live Android Auto remote connection status on the right.
 */
@Composable
fun RemoteHeader(
    connectionState: RemoteConnectionState,
    subtitle: String = "Remote",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(AppColors.BgBlack)
            .statusBarsPadding()
            .padding(horizontal = AppSpacing.standard, vertical = AppSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 31.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.RedPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "YouTube Auto",
                    tint = AppColors.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(AppSpacing.md))
            Column {
                Text(
                    text = "YouTube Auto",
                    color = AppColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = AppColors.TextSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(AppSpacing.sm))

        ConnectionStatusCard(connectionState = connectionState)
    }
}

@Composable
fun ConnectionStatusCard(
    connectionState: RemoteConnectionState,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when (connectionState) {
            RemoteConnectionState.CONNECTED -> AppColors.StatusConnected
            RemoteConnectionState.CONNECTING -> AppColors.StatusConnecting
            RemoteConnectionState.DISCONNECTED -> AppColors.StatusError
        },
        animationSpec = tween(180),
        label = "statusDotColor"
    )

    val statusText = when (connectionState) {
        RemoteConnectionState.CONNECTED -> "Connected"
        RemoteConnectionState.CONNECTING -> "Connecting…"
        RemoteConnectionState.DISCONNECTED -> "Disconnected"
    }

    Surface(
        modifier = modifier.semantics {
            contentDescription = "Android Auto $statusText"
        },
        color = AppColors.CardPrimary,
        shape = RoundedCornerShape(AppRadius.statusCard),
        border = BorderStroke(1.dp, AppColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.DirectionsCar,
                contentDescription = null,
                tint = AppColors.TextPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Android Auto",
                    color = AppColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 1.dp)
                ) {
                    if (connectionState == RemoteConnectionState.CONNECTING) {
                        CircularProgressIndicator(
                            color = AppColors.StatusConnecting,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(8.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = statusText,
                        color = dotColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Cohesive main media controller card grouping thumbnail, video metadata,
 * progress bar, 5 circular playback buttons, and Previous/Next pills.
 */
@Composable
fun NowPlayingCard(
    playbackState: PlaybackState,
    connectionState: RemoteConnectionState,
    onPlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Float) -> Unit,
    onNavigateBack: () -> Unit,
    onReloadCarScreen: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = connectionState == RemoteConnectionState.CONNECTED
    val hasActiveVideo = isConnected && playbackState.videoId.isNotEmpty()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AppColors.CardPrimary,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, AppColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Thumbnail / Empty Placeholder Area
            when {
                !isConnected -> {
                    DisconnectedThumbnailPlaceholder(
                        isConnecting = connectionState == RemoteConnectionState.CONNECTING,
                        onOpenSetup = onOpenSetup
                    )
                }
                !hasActiveVideo -> {
                    NoActiveVideoPlaceholder(onOpenSearch = onOpenSearch)
                }
                else -> {
                    VideoThumbnail(
                        videoId = playbackState.videoId,
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        activeQualityBadge = mapTechnicalQualityBadge(playbackState.currentQuality),
                        onTogglePlayPause = onPlayPause
                    )
                }
            }

            // 2. Video Metadata (or clean inactive state summary)
            if (hasActiveVideo) {
                VideoMetadataSection(
                    title = playbackState.title.ifBlank { "Playing on Android Auto" },
                    channel = playbackState.channel.ifBlank { "YouTube" },
                    channelAvatarUrl = playbackState.channelAvatarUrl,
                    videoSubtitle = playbackState.videoSubtitle,
                    onNavigateBack = onNavigateBack,
                    onReloadCarScreen = onReloadCarScreen
                )
            } else if (isConnected) {
                ConnectedIdleHeader(
                    onNavigateBack = onNavigateBack,
                    onReloadCarScreen = onReloadCarScreen
                )
            }

            HorizontalDivider(
                color = AppColors.BorderSubtle.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = AppSpacing.standard)
            )

            // 3. Progress Bar & Timestamps
            PlaybackProgressBar(
                currentTimeSeconds = if (hasActiveVideo) playbackState.currentTime.toFloat() else 0f,
                durationSeconds = if (hasActiveVideo) playbackState.duration.toFloat() else 0f,
                isPlaying = hasActiveVideo && playbackState.isPlaying,
                isSeekable = hasActiveVideo && !playbackState.isLive && playbackState.duration > 0.0,
                isLive = hasActiveVideo && playbackState.isLive,
                onSeekTo = onSeekTo
            )

            // 4. Primary 5 Circular Playback Controls
            PlaybackControls(
                isPlaying = hasActiveVideo && playbackState.isPlaying,
                controlsEnabled = hasActiveVideo,
                navButtonsEnabled = isConnected,
                onPrevious = onPrevious,
                onRewind10 = onRewind10,
                onPlayPause = onPlayPause,
                onForward10 = onForward10,
                onNext = onNext
            )

            Spacer(modifier = Modifier.height(AppSpacing.standard))

            // 5. Large Previous & Next Pill Buttons
            PlaybackNavigationButtons(
                enabled = isConnected,
                onPrevious = onPrevious,
                onNext = onNext,
                modifier = Modifier.padding(
                    start = AppSpacing.standard,
                    end = AppSpacing.standard,
                    bottom = AppSpacing.standard
                )
            )
        }
    }
}

@Composable
private fun VideoThumbnail(
    videoId: String,
    isPlaying: Boolean,
    isBuffering: Boolean,
    activeQualityBadge: String,
    onTogglePlayPause: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(topStart = AppRadius.card, topEnd = AppRadius.card))
            .background(AppColors.BgBlack)
            .clickable(
                role = Role.Button,
                onClickLabel = if (isPlaying) "Pause video" else "Play video"
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePlayPause()
            }
    ) {
        AsyncImage(
            model = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
            contentDescription = "Current video thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle dark vignette at bottom for badge contrast
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )

        // Center translucent Play/Pause button (with buffering indicator when buffering)
        Box(
            modifier = Modifier
                .size(58.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.58f))
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = AppColors.TextPrimary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = AppColors.TextPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Actual streaming resolution pill (only rendered when genuinely known)
        if (activeQualityBadge.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Text(
                    text = activeQualityBadge,
                    color = AppColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DisconnectedThumbnailPlaceholder(
    isConnecting: Boolean,
    onOpenSetup: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(topStart = AppRadius.card, topEnd = AppRadius.card))
            .background(AppColors.SurfaceSecondary),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = AppSpacing.xl)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(AppColors.ButtonBg),
                contentAlignment = Alignment.Center
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = AppColors.StatusConnecting,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = AppColors.TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.md))
            Text(
                text = if (isConnecting) "Connecting…" else "Not connected",
                color = AppColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = "Open YouTube Auto on your car display to connect.",
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            if (!isConnecting) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                OutlinedButton(
                    onClick = onOpenSetup,
                    shape = RoundedCornerShape(AppRadius.pill),
                    border = BorderStroke(1.dp, AppColors.BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = AppColors.ButtonBg,
                        contentColor = AppColors.TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Connection guide", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun NoActiveVideoPlaceholder(onOpenSearch: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(topStart = AppRadius.card, topEnd = AppRadius.card))
            .background(AppColors.SurfaceSecondary),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = AppSpacing.xl)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(AppColors.ButtonBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = AppColors.TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(AppSpacing.md))
            Text(
                text = "No video playing",
                color = AppColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = "Search for a video to start watching.",
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AppSpacing.md))
            Button(
                onClick = onOpenSearch,
                shape = RoundedCornerShape(AppRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.RedPrimary,
                    contentColor = AppColors.TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Search videos", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun VideoMetadataSection(
    title: String,
    channel: String,
    channelAvatarUrl: String,
    videoSubtitle: String,
    onNavigateBack: () -> Unit,
    onReloadCarScreen: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val metaLine = buildString {
        append(channel)
        if (videoSubtitle.isNotBlank()) {
            append(" · ")
            append(videoSubtitle)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(200))
            .padding(horizontal = AppSpacing.standard, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Channel Avatar (actual avatar if available, clean monogram placeholder otherwise)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(AppRadius.chip))
                .background(AppColors.SurfaceSecondary)
                .border(0.8.dp, AppColors.BorderSubtle, RoundedCornerShape(AppRadius.chip)),
            contentAlignment = Alignment.Center
        ) {
            if (channelAvatarUrl.isNotEmpty()) {
                AsyncImage(
                    model = channelAvatarUrl,
                    contentDescription = "$channel avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val initial = channel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
                Text(
                    text = initial,
                    color = AppColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(AppSpacing.md))

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { expanded = !expanded }
        ) {
            Text(
                text = title,
                color = AppColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 22.sp,
                maxLines = if (expanded) 8 else 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = metaLine,
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = if (expanded) 3 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Expand/Collapse chevron + Compact Overflow Menu preserving Back & Reload
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse video title" else "Expand video title",
                    tint = AppColors.TextSecondary
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Car display actions",
                        tint = AppColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = AppColors.SurfaceSecondary
                ) {
                    DropdownMenuItem(
                        text = { Text("Navigate back", color = AppColors.TextPrimary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = AppColors.TextPrimary)
                        },
                        onClick = {
                            menuExpanded = false
                            onNavigateBack()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reload car screen", color = AppColors.TextPrimary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = AppColors.TextPrimary)
                        },
                        onClick = {
                            menuExpanded = false
                            onReloadCarScreen()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectedIdleHeader(
    onNavigateBack: () -> Unit,
    onReloadCarScreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.standard, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Car display ready",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onNavigateBack,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = AppColors.TextPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Back", color = AppColors.TextPrimary, fontSize = 12.sp)
            }
            TextButton(
                onClick = onReloadCarScreen,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = AppColors.TextPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reload", color = AppColors.TextPrimary, fontSize = 12.sp)
            }
        }
    }
}

/**
 * Custom thin seek bar matching the reference (4dp rounded track, 13dp circular red thumb, 44dp touch area)
 * with smooth drag reconciliation and tap-to-seek support.
 */
@Composable
fun PlaybackProgressBar(
    currentTimeSeconds: Float,
    durationSeconds: Float,
    isPlaying: Boolean,
    isSeekable: Boolean,
    isLive: Boolean,
    onSeekTo: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableIntStateOf(1) }

    // Smooth visual 250ms sub-second interpolation while actively playing between 1s JS polls
    var interpolatedTime by remember(currentTimeSeconds) { mutableFloatStateOf(currentTimeSeconds) }
    LaunchedEffect(currentTimeSeconds, isPlaying, isDragging) {
        interpolatedTime = currentTimeSeconds
        if (isPlaying && isSeekable && !isDragging) {
            while (true) {
                kotlinx.coroutines.delay(250L)
                if (interpolatedTime < durationSeconds) {
                    interpolatedTime = (interpolatedTime + 0.25f).coerceAtMost(durationSeconds)
                }
            }
        }
    }

    val safeDuration = durationSeconds.coerceAtLeast(1f)
    val liveFraction = if (durationSeconds > 0f) (interpolatedTime / safeDuration).coerceIn(0f, 1f) else 0f
    val displayFraction = when {
        isLive -> 1f
        isDragging -> dragFraction
        else -> liveFraction
    }
    val displaySeconds = if (isDragging) (dragFraction * safeDuration) else interpolatedTime

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.standard, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .then(
                    if (isSeekable) {
                        Modifier
                            .pointerInput(durationSeconds) {
                                detectTapGestures { offset ->
                                    val frac = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                                    onSeekTo(frac * durationSeconds)
                                }
                            }
                            .pointerInput(durationSeconds) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        dragFraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                                    },
                                    onDragEnd = {
                                        val targetSeconds = dragFraction * durationSeconds
                                        isDragging = false
                                        onSeekTo(targetSeconds)
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        dragFraction = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                val trackHeight = 4.dp.toPx()
                val centerY = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                drawRoundRect(
                    color = AppColors.TrackInactive,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )

                val activeWidth = (size.width * displayFraction).coerceIn(0f, size.width)
                if (activeWidth > 0f) {
                    drawRoundRect(
                        color = AppColors.RedPrimary,
                        topLeft = Offset(0f, centerY - trackHeight / 2f),
                        size = Size(activeWidth, trackHeight),
                        cornerRadius = corner
                    )
                }

                if (isSeekable) {
                    val thumbRadius = (if (isDragging) 8.dp else 6.5.dp).toPx()
                    val thumbX = activeWidth.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
                    drawCircle(
                        color = AppColors.RedPrimary,
                        radius = thumbRadius,
                        center = Offset(thumbX, centerY)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isLive) "Live" else formatTime(displaySeconds),
                color = if (isLive) AppColors.RedPrimary else AppColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (isLive) "LIVE" else formatTime(durationSeconds),
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun PlaybackControls(
    isPlaying: Boolean,
    controlsEnabled: Boolean,
    navButtonsEnabled: Boolean,
    onPrevious: () -> Unit,
    onRewind10: () -> Unit,
    onPlayPause: () -> Unit,
    onForward10: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.standard, vertical = AppSpacing.sm),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaybackCircleButton(
            icon = Icons.Default.SkipPrevious,
            contentDescription = "Previous video",
            enabled = navButtonsEnabled,
            size = 48.dp,
            iconSize = 24.dp,
            onClick = onPrevious
        )
        PlaybackCircleButton(
            icon = Icons.Default.Replay10,
            contentDescription = "Rewind 10 seconds",
            enabled = controlsEnabled,
            size = 48.dp,
            iconSize = 24.dp,
            onClick = onRewind10
        )
        PlaybackCircleButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause video" else "Play video",
            enabled = controlsEnabled,
            size = 70.dp,
            iconSize = 32.dp,
            isPrimary = true,
            onClick = onPlayPause
        )
        PlaybackCircleButton(
            icon = Icons.Default.Forward10,
            contentDescription = "Forward 10 seconds",
            enabled = controlsEnabled,
            size = 48.dp,
            iconSize = 24.dp,
            onClick = onForward10
        )
        PlaybackCircleButton(
            icon = Icons.Default.SkipNext,
            contentDescription = "Next video",
            enabled = navButtonsEnabled,
            size = 48.dp,
            iconSize = 24.dp,
            onClick = onNext
        )
    }
}

@Composable
private fun PlaybackCircleButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    iconSize: Dp,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = tween(90),
        label = "circlePressScale"
    )

    val bgColor = when {
        !enabled -> AppColors.DisabledControl
        isPrimary && isPressed -> AppColors.RedDark
        isPrimary -> AppColors.RedPrimary
        isPressed -> AppColors.ButtonPressed
        else -> AppColors.ButtonBg
    }

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (!isPrimary && enabled) {
                    Modifier.border(0.5.dp, AppColors.BorderSubtle, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AppColors.TextPrimary,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun PlaybackNavigationButtons(
    enabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPrevious()
            },
            enabled = enabled,
            shape = RoundedCornerShape(AppRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.ButtonBg,
                contentColor = AppColors.TextPrimary,
                disabledContainerColor = AppColors.DisabledControl,
                disabledContentColor = AppColors.TextTertiary
            ),
            border = BorderStroke(0.5.dp, AppColors.BorderSubtle),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Icon(Icons.Default.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Previous", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNext()
            },
            enabled = enabled,
            shape = RoundedCornerShape(AppRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.ButtonBg,
                contentColor = AppColors.TextPrimary,
                disabledContainerColor = AppColors.DisabledControl,
                disabledContentColor = AppColors.TextTertiary
            ),
            border = BorderStroke(0.5.dp, AppColors.BorderSubtle),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Text("Next", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Compact Video Quality card showing Auto + supported resolution options.
 * Distinguishes selected user preference from active streaming resolution.
 */
@Composable
fun VideoQualitySelector(
    availableLevels: List<String>,
    selectedPreference: String,
    activeStreamingQuality: String,
    enabled: Boolean,
    onSelectQuality: (qualityKey: String, displayLabel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val qualityLabelMap = remember {
        mapOf(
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
    }

    val options = remember(availableLevels) {
        val raw = if (availableLevels.isNotEmpty()) {
            availableLevels
        } else {
            listOf("auto", "hd1080", "hd720", "large")
        }
        val ordered = mutableListOf<String>()
        if ("auto" in raw || raw.isEmpty()) ordered.add("auto")
        raw.forEach { if (it != "auto" && it !in ordered) ordered.add(it) }
        ordered
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AppColors.CardPrimary,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, AppColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Video Quality (Resolution)",
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                val activeBadge = mapTechnicalQualityBadge(activeStreamingQuality)
                if (activeBadge.isNotEmpty() && selectedPreference == "auto") {
                    Text(
                        text = "Playing $activeBadge",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.md))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                options.forEach { key ->
                    val label = qualityLabelMap[key] ?: key
                    val isSelected = selectedPreference == key
                    val chipBg by animateColorAsState(
                        targetValue = when {
                            !enabled -> AppColors.DisabledControl
                            isSelected -> AppColors.RedPrimary
                            else -> AppColors.ButtonBg
                        },
                        animationSpec = tween(150),
                        label = "qualityChipBg"
                    )

                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(AppRadius.chip))
                            .background(chipBg)
                            .then(
                                if (!isSelected && enabled) {
                                    Modifier.border(0.5.dp, AppColors.BorderSubtle, RoundedCornerShape(AppRadius.chip))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                enabled = enabled,
                                role = Role.Button
                            ) {
                                onSelectQuality(key, label)
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (enabled) AppColors.TextPrimary else AppColors.TextTertiary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Custom bottom navigation bar matching the reference design:
 * pure/near-black container, rounded top corners, red rounded rectangle for the active tab.
 */
@Composable
fun BottomNavigationBar(
    currentTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember {
        listOf(
            Triple(0, "Remote", Icons.Default.SettingsRemote),
            Triple(1, "Search", Icons.Default.Search),
            Triple(2, "Setup", Icons.Default.OndemandVideo),
            Triple(3, "Settings", Icons.Default.Settings)
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AppColors.CardPrimary,
        shape = RoundedCornerShape(topStart = AppRadius.bottomBar, topEnd = AppRadius.bottomBar),
        border = BorderStroke(1.dp, AppColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.standard, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (index, label, icon) ->
                val isSelected = currentTab == index
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) AppColors.RedPrimary else Color.Transparent,
                    animationSpec = tween(150),
                    label = "navBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) AppColors.TextPrimary else AppColors.TextSecondary,
                    animationSpec = tween(150),
                    label = "navContent"
                )

                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(AppRadius.navPill))
                        .background(bgColor)
                        .semantics {
                            selected = isSelected
                            contentDescription = label
                        }
                        .clickable(role = Role.Tab) { onSelectTab(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(23.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

fun mapTechnicalQualityBadge(rawQuality: String): String {
    return when (rawQuality) {
        "hd2160" -> "2160p"
        "hd1440" -> "1440p"
        "hd1080" -> "1080p"
        "hd720" -> "720p"
        "large" -> "480p"
        "medium" -> "360p"
        "small" -> "240p"
        "tiny" -> "144p"
        else -> ""
    }
}
