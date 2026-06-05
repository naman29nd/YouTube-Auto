package com.example.youtubeauto.data

import android.content.Context
import android.content.SharedPreferences

class SharedPrefManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("youtube_auto_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_STREAM_URL = "stream_url"
        private const val KEY_CURRENT_ACTIVE_URL = "current_active_url"
        private const val DEFAULT_URL = "https://m.youtube.com"
    }

    var streamUrl: String
        get() = prefs.getString(KEY_STREAM_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_STREAM_URL, value).apply()

    var currentActiveUrl: String
        get() = prefs.getString(KEY_CURRENT_ACTIVE_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_CURRENT_ACTIVE_URL, value).apply()
}
