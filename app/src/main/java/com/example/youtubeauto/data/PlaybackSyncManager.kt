package com.example.youtubeauto.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RemoteConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class PlaybackState(
    val title: String = "",
    val channel: String = "",
    val channelAvatarUrl: String = "",
    val videoSubtitle: String = "",
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLive: Boolean = false,
    val playbackSpeed: Double = 1.0,
    val videoId: String = "",
    val qualityLevels: List<String> = emptyList(),
    val currentQuality: String = ""
)

object PlaybackSyncManager {
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState = _playbackState.asStateFlow()

    private val _connectionState = MutableStateFlow(RemoteConnectionState.DISCONNECTED)
    val connectionState = _connectionState.asStateFlow()

    private val _selectedQualityPreference = MutableStateFlow("auto")
    val selectedQualityPreference = _selectedQualityPreference.asStateFlow()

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

    fun updateSelectedQualityPreference(quality: String) {
        _selectedQualityPreference.value = quality
    }

    fun resetOnDisconnect() {
        _connectionState.value = RemoteConnectionState.DISCONNECTED
        _playbackState.value = PlaybackState()
    }

    fun updateState(
        title: String,
        channel: String,
        channelAvatarUrl: String = "",
        videoSubtitle: String = "",
        currentTime: Double,
        duration: Double,
        isPlaying: Boolean,
        isBuffering: Boolean,
        isLive: Boolean = false,
        playbackSpeed: Double,
        videoId: String,
        qualityLevels: List<String>,
        currentQuality: String
    ) {
        _playbackState.value = PlaybackState(
            title = title,
            channel = channel,
            channelAvatarUrl = channelAvatarUrl,
            videoSubtitle = videoSubtitle,
            currentTime = currentTime,
            duration = duration,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            isLive = isLive,
            playbackSpeed = playbackSpeed,
            videoId = videoId,
            qualityLevels = qualityLevels,
            currentQuality = currentQuality
        )
    }

    fun sendCommand(jsCode: String) {
        onCommandTriggered?.invoke(jsCode)
    }
}
