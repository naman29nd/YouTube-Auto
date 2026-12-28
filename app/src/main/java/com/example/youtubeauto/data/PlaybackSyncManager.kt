package com.example.youtubeauto.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RemoteConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISPLAY_PAUSED;

    val hasRemoteControls: Boolean
        get() = this == CONNECTED || this == DISPLAY_PAUSED
}

class RemotePageRequest internal constructor(
    val url: String,
    val enterFullscreenOnOpen: Boolean = false
)

enum class RemoteDeliveryStatus {
    WAITING_FOR_DISPLAY,
    LOADING,
    OPENED,
    LOAD_FAILED,
    CONNECTION_LOST,
    TIMED_OUT
}

data class RemoteDelivery(
    val request: RemotePageRequest,
    val status: RemoteDeliveryStatus
)

data class VideoChapter(val title: String, val startSeconds: Float)

data class PlaybackState(
    val title: String = "",
    val channel: String = "",
    val channelAvatarUrl: String = "",
    val videoSubtitle: String = "",
    val videoSummary: String = "",
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLive: Boolean = false,
    val playbackSpeed: Double = 1.0,
    val videoId: String = "",
    val qualityLevels: List<String> = emptyList(),
    val currentQuality: String = "",
    val videoResolution: Int = 0,
    val chapters: List<VideoChapter> = emptyList()
)

object PlaybackSyncManager {
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState = _playbackState.asStateFlow()

    private val _connectionState = MutableStateFlow(RemoteConnectionState.DISCONNECTED)
    val connectionState = _connectionState.asStateFlow()

    private val _selectedQualityPreference = MutableStateFlow("auto")
    val selectedQualityPreference = _selectedQualityPreference.asStateFlow()

    private val _remoteDelivery = MutableStateFlow<RemoteDelivery?>(null)
    val remoteDelivery = _remoteDelivery.asStateFlow()
    private val deliveryScope = CoroutineScope(Dispatchers.Main.immediate)
    private var deliveryTimeout: Job? = null
    private var openRemotePage: ((RemotePageRequest) -> Unit)? = null

    private val _carFullscreen = MutableStateFlow(false)
    val carFullscreen = _carFullscreen.asStateFlow()

    fun updateCarFullscreen(active: Boolean) {
        _carFullscreen.value = active
    }

    fun requestCarFullscreen(active: Boolean) {
        if (_connectionState.value == RemoteConnectionState.CONNECTED) {
            sendCommand(if (active) ENTER_CAR_FULLSCREEN else EXIT_CAR_FULLSCREEN)
        }
    }

    internal const val ENTER_CAR_FULLSCREEN = "CAR_FULLSCREEN:ENTER"
    internal const val EXIT_CAR_FULLSCREEN = "CAR_FULLSCREEN:EXIT"
    internal const val SYNC_LOGIN_RELOAD = "AUTH:RELOAD_SHARED_SESSION"

    // Callback to trigger JavaScript evaluation inside WebView
    var onCommandTriggered: ((String) -> Unit)? = null

    val SKIP_NEXT_JS: String = """
        (function() {
            var nextBtn = document.querySelector('.ytp-next-button, .ytm-next-button, button[aria-label*="Next" i], [data-tooltip-target-id="next-button"]');
            if (nextBtn) {
                nextBtn.click();
                return;
            }
            var currentMatch = window.location.href.match(/[?&]v=([^&#]+)/);
            var currentId = currentMatch ? currentMatch[1] : "";
            var links = document.querySelectorAll('ytm-video-with-context-renderer a[href*="/watch?v="], ytm-compact-video-renderer a[href*="/watch?v="], a.compact-media-item-image[href*="/watch?v="]');
            for (var i = 0; i < links.length; i++) {
                var href = links[i].getAttribute('href') || "";
                if (!currentId || href.indexOf(currentId) === -1) {
                    links[i].click();
                    return;
                }
            }
        })();
    """.trimIndent()

    val SKIP_PREVIOUS_JS: String = """
        (function() {
            var v = document.querySelector('video');
            if (v && v.currentTime > 3.0) {
                v.currentTime = 0;
            } else if (window.history.length > 1) {
                window.history.back();
            }
        })();
    """.trimIndent()

    fun updateConnectionState(state: RemoteConnectionState) {
        _connectionState.value = state
    }

    fun connectRemoteDisplay(openPage: (RemotePageRequest) -> Unit) {
        openRemotePage = openPage
        updateConnectionState(RemoteConnectionState.CONNECTED)
        val waiting = _remoteDelivery.value
        if (waiting?.status == RemoteDeliveryStatus.WAITING_FOR_DISPLAY) {
            dispatchRemotePage(waiting.request)
        }
    }

    fun requestRemotePage(url: String, enterFullscreenOnOpen: Boolean = false) {
        val request = RemotePageRequest(url, enterFullscreenOnOpen)
        deliveryTimeout?.cancel()
        if (_connectionState.value == RemoteConnectionState.CONNECTED && openRemotePage != null) {
            dispatchRemotePage(request)
        } else {
            _remoteDelivery.value = RemoteDelivery(request, RemoteDeliveryStatus.WAITING_FOR_DISPLAY)
        }
    }

    private fun dispatchRemotePage(request: RemotePageRequest) {
        val openPage = checkNotNull(openRemotePage)
        _remoteDelivery.value = RemoteDelivery(request, RemoteDeliveryStatus.LOADING)
        deliveryTimeout = deliveryScope.launch {
            delay(15_000)
            completeRemotePage(request, RemoteDeliveryStatus.TIMED_OUT)
        }
        openPage(request)
    }

    fun completeRemotePage(request: RemotePageRequest, status: RemoteDeliveryStatus) {
        val delivery = _remoteDelivery.value
        if (delivery?.request !== request || delivery.status != RemoteDeliveryStatus.LOADING) return
        deliveryTimeout?.cancel()
        deliveryTimeout = null
        _remoteDelivery.value = RemoteDelivery(request, status)
    }

    fun updateSelectedQualityPreference(quality: String) {
        _selectedQualityPreference.value = quality
    }

    fun resetOnDisconnect() {
        _connectionState.value = RemoteConnectionState.DISCONNECTED
        openRemotePage = null
        deliveryTimeout?.cancel()
        deliveryTimeout = null
        _remoteDelivery.value?.let { delivery ->
            if (delivery.status == RemoteDeliveryStatus.LOADING ||
                delivery.status == RemoteDeliveryStatus.WAITING_FOR_DISPLAY
            ) {
                _remoteDelivery.value = RemoteDelivery(delivery.request, RemoteDeliveryStatus.CONNECTION_LOST)
            }
        }
        _playbackState.value = PlaybackState()
        updateCarFullscreen(false)
    }

    fun updateState(
        title: String,
        channel: String,
        channelAvatarUrl: String = "",
        videoSubtitle: String = "",
        videoSummary: String = "",
        currentTime: Double,
        duration: Double,
        isPlaying: Boolean,
        isBuffering: Boolean,
        isLive: Boolean = false,
        playbackSpeed: Double,
        videoId: String,
        qualityLevels: List<String>,
        currentQuality: String,
        videoResolution: Int = 0,
        chapters: List<VideoChapter> = emptyList()
    ) {
        _playbackState.value = PlaybackState(
            title = title,
            channel = channel,
            channelAvatarUrl = channelAvatarUrl,
            videoSubtitle = videoSubtitle,
            videoSummary = videoSummary,
            currentTime = currentTime,
            duration = duration,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            isLive = isLive,
            playbackSpeed = playbackSpeed,
            videoId = videoId,
            qualityLevels = qualityLevels,
            currentQuality = currentQuality,
            videoResolution = videoResolution,
            chapters = chapters
        )
    }

    fun sendCommand(jsCode: String) {
        onCommandTriggered?.invoke(jsCode)
    }
}
