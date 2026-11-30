package com.example.youtubeauto.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackState(
    val title: String = "",
    val channel: String = "",
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackSpeed: Double = 1.0,
    val videoId: String = "",
    val qualityLevels: List<String> = emptyList(),
    val currentQuality: String = ""
)

object PlaybackSyncManager {
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState = _playbackState.asStateFlow()

    // Callback to trigger JavaScript evaluation inside WebView
    var onCommandTriggered: ((String) -> Unit)? = null

    fun updateState(
        title: String,
        channel: String,
        currentTime: Double,
        duration: Double,
        isPlaying: Boolean,
        isBuffering: Boolean,
        playbackSpeed: Double,
        videoId: String,
        qualityLevels: List<String>,
        currentQuality: String
    ) {
        _playbackState.value = PlaybackState(
            title = title,
            channel = channel,
            currentTime = currentTime,
            duration = duration,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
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
