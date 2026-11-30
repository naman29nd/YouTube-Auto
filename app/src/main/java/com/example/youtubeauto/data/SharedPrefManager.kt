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

    var isUserLoggedIn: Boolean
        get() = prefs.getBoolean("is_user_logged_in", false)
        set(value) = prefs.edit().putBoolean("is_user_logged_in", value).apply()

    var skipLoginSplash: Boolean
        get() = prefs.getBoolean("skip_login_splash", false)
        set(value) = prefs.edit().putBoolean("skip_login_splash", value).apply()

    var isDeveloperModeEnabled: Boolean
        get() = prefs.getBoolean("is_developer_mode_enabled", false)
        set(value) = prefs.edit().putBoolean("is_developer_mode_enabled", value).apply()

    var allowPlaybackWhileDriving: Boolean
        get() = prefs.getBoolean("allow_playback_while_driving", false)
        set(value) = prefs.edit().putBoolean("allow_playback_while_driving", value).apply()

    var hasAcceptedTerms: Boolean
        get() = prefs.getBoolean("has_accepted_terms", false)
        set(value) = prefs.edit().putBoolean("has_accepted_terms", value).apply()

    var termsAcceptedTimestamp: Long
        get() = prefs.getLong("terms_accepted_timestamp", 0L)
        set(value) = prefs.edit().putLong("terms_accepted_timestamp", value).apply()
}
