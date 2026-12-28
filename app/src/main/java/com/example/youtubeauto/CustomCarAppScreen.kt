package com.example.youtubeauto

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import android.widget.FrameLayout
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import com.example.youtubeauto.data.PlaybackSyncManager
import com.example.youtubeauto.data.RemoteConnectionState
import com.example.youtubeauto.data.RemoteDeliveryStatus
import com.example.youtubeauto.data.RemotePageRequest
import com.example.youtubeauto.data.SharedPrefManager
import com.example.youtubeauto.data.VideoChapter
import com.example.youtubeauto.data.matchesRemotePage
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import androidx.activity.OnBackPressedCallback
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.info.Speed
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.common.CarValue
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import android.graphics.Typeface
import android.graphics.Color
import android.os.Build
import android.media.session.MediaSession
import android.media.MediaMetadata
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class CustomCarAppScreen(carContext: CarContext) : Screen(carContext) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: CarPresentation? = null
    private val sharedPrefManager = SharedPrefManager(carContext)
    private var isCarMoving = false

    private var mediaSession: MediaSession? = null
    private var lastActiveUrl = ""
    private var lastActiveVideoId = ""
    private var lastActiveTitle = ""
    private var lastActiveChannel = ""
    private var lastActiveTime = 0.0
    private var lastActiveDuration = 0.0
    private var lastActiveIsPlaying = false
    private var wasPlayingBeforeSurfaceDestroyed = false

    private val speedListener = OnCarDataAvailableListener<Speed> { speedData ->
        val rawSpeed = speedData.rawSpeedMetersPerSecond
        if (rawSpeed.status == CarValue.STATUS_SUCCESS) {
            val speedMps = rawSpeed.value
            val moving = speedMps != null && speedMps > 0.5f // 0.5 m/s (~1.8 km/h)
            if (moving != isCarMoving) {
                isCarMoving = moving
                mainHandler.post {
                    presentation?.updateDrivingRestrictionState(isCarMoving)
                }
            }
        }
    }

    private fun registerSpeedListener() {
        try {
            val carHardwareManager = carContext.getCarService(CarHardwareManager::class.java)
            carHardwareManager.carInfo.addSpeedListener(
                androidx.core.content.ContextCompat.getMainExecutor(carContext),
                speedListener
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun unregisterSpeedListener() {
        try {
            val carHardwareManager = carContext.getCarService(CarHardwareManager::class.java)
            carHardwareManager.carInfo.removeSpeedListener(speedListener)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private val preferenceChangeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "stream_url") {
            val newUrl = sharedPrefManager.streamUrl
            if (presentation?.consumeInternalRemoteUrl(newUrl) == true) {
                return@OnSharedPreferenceChangeListener
            }
            mainHandler.post {
                val activePresentation = presentation ?: return@post
                if (activePresentation.isSimulatedFullscreen || activePresentation.customView != null) {
                    activePresentation.exitFullscreen()
                }
                activePresentation.webView.loadUrl(newUrl)
            }
        } else if (key == "allow_playback_while_driving") {
            mainHandler.post {
                presentation?.updateDrivingRestrictionState()
            }
        }
    }

    init {
        // Ensure stream URL has a valid default without overriding active sessions
        if (sharedPrefManager.streamUrl.isBlank()) {
            sharedPrefManager.streamUrl = "https://m.youtube.com"
        }

        // Clean up lifecycle observers and preferences listener on Screen destruction
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                val prefs = carContext.getSharedPreferences("youtube_auto_prefs", Context.MODE_PRIVATE)
                prefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
                cleanupPresentation(releaseMediaSession = true)
            }
        })

        // Request speed permissions for driving detection safely
        try {
            val permissions = listOf(
                "android.car.permission.CAR_SPEED",
                "com.google.android.gms.permission.CAR_SPEED"
            )
            val hasPermission = permissions.any {
                androidx.core.content.ContextCompat.checkSelfPermission(carContext, it) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (hasPermission) {
                mainHandler.post {
                    registerSpeedListener()
                }
            } else {
                carContext.requestPermissions(permissions) { granted, _ ->
                    if ("android.car.permission.CAR_SPEED" in granted || "com.google.android.gms.permission.CAR_SPEED" in granted) {
                        mainHandler.post {
                            registerSpeedListener()
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            android.util.Log.w("CustomCarAppScreen", "Speed permission request bypassed on secondary display: ${e.message}")
            // Still attempt to register speed listener in case car host provides speed without runtime dialog
            mainHandler.post {
                registerSpeedListener()
            }
        }

        // Register the SurfaceCallback so we receive the car screen's Surface
        carContext.getCarService(androidx.car.app.AppManager::class.java)
            .setSurfaceCallback(CustomSurfaceCallback())

        // Register SharedPreferences change listener to support remote search/control from phone
        val prefs = carContext.getSharedPreferences("youtube_auto_prefs", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)

        // Handle back button on phone/car: exit fullscreen first, then webview history, then pop screen
        carContext.onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val activePresentation = presentation
                if (activePresentation != null && (activePresentation.isSimulatedFullscreen || activePresentation.customView != null)) {
                    mainHandler.post {
                        activePresentation.exitFullscreen()
                    }
                } else if (activePresentation != null && activePresentation.webView.canGoBack()) {
                    mainHandler.post {
                        activePresentation.webView.goBack()
                    }
                } else {
                    // Disable callback temporarily and trigger default back behavior (pop screen/app)
                    isEnabled = false
                    carContext.onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        // Initialize MediaSession for Kia steering wheel and instrument cluster sync
        setupMediaSession()
        com.example.youtubeauto.data.PlaybackSyncManager.updateConnectionState(
            com.example.youtubeauto.data.RemoteConnectionState.CONNECTING
        )
    }

    private fun handlePlaybackUpdate(
        title: String,
        channel: String,
        currentTime: Double,
        duration: Double,
        isPlaying: Boolean,
        videoId: String,
        pageUrl: String
    ) {
        if (pageUrl.isNotEmpty() && !pageUrl.startsWith("about:") && !pageUrl.contains("accounts.google")) {
            lastActiveUrl = pageUrl
        }
        if (videoId.isNotEmpty()) {
            lastActiveVideoId = videoId
            lastActiveTime = currentTime
            lastActiveDuration = duration
            lastActiveIsPlaying = isPlaying
            lastActiveTitle = title
            lastActiveChannel = channel
        } else {
            lastActiveVideoId = ""
            lastActiveTime = 0.0
            lastActiveDuration = 0.0
            lastActiveIsPlaying = false
            lastActiveTitle = ""
            lastActiveChannel = ""
        }

        updateMediaSession(title, channel, currentTime, duration, isPlaying)
    }

    private fun setupMediaSession() {
        try {
            val session = MediaSession(carContext, "YouTubeAutoSession")
            session.setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    mainHandler.post { presentation?.play() }
                }

                override fun onPause() {
                    mainHandler.post { presentation?.pause() }
                }

                override fun onSkipToNext() {
                    mainHandler.post { presentation?.skipNext() }
                }

                override fun onSkipToPrevious() {
                    mainHandler.post { presentation?.skipPrevious() }
                }

                override fun onFastForward() {
                    mainHandler.post { presentation?.seekRelative(10.0) }
                }

                override fun onRewind() {
                    mainHandler.post { presentation?.seekRelative(-10.0) }
                }

                override fun onSeekTo(pos: Long) {
                    mainHandler.post { presentation?.seekTo(pos / 1000.0) }
                }

                override fun onMediaButtonEvent(mediaButtonIntent: android.content.Intent): Boolean {
                    val event = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        mediaButtonIntent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT, android.view.KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        mediaButtonIntent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT)
                    }
                    if (event != null && event.action == android.view.KeyEvent.ACTION_DOWN) {
                        when (event.keyCode) {
                            android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                                onSkipToNext()
                                return true
                            }
                            android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                                onSkipToPrevious()
                                return true
                            }
                            android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                onPlay()
                                return true
                            }
                            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                onPause()
                                return true
                            }
                            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            android.view.KeyEvent.KEYCODE_HEADSETHOOK -> {
                                mainHandler.post { presentation?.togglePlayPause() }
                                return true
                            }
                        }
                    }
                    return super.onMediaButtonEvent(mediaButtonIntent)
                }
            })

            session.setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            session.isActive = true
            mediaSession = session
        } catch (e: Exception) {
            android.util.Log.e("CustomCarAppScreen", "Failed to setup MediaSession: ${e.message}")
        }
    }

    private fun updateMediaSession(
        title: String,
        channel: String,
        currentTime: Double,
        duration: Double,
        isPlaying: Boolean
    ) {
        val session = mediaSession ?: return
        try {
            val metadataBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title.ifEmpty { "YouTube Video" })
                .putString(MediaMetadata.METADATA_KEY_ARTIST, channel.ifEmpty { "YouTube" })
            if (duration > 0) {
                metadataBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, (duration * 1000).toLong())
            }
            session.setMetadata(metadataBuilder.build())

            val actions = android.media.session.PlaybackState.ACTION_PLAY or
                          android.media.session.PlaybackState.ACTION_PAUSE or
                          android.media.session.PlaybackState.ACTION_PLAY_PAUSE or
                          android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT or
                          android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                          android.media.session.PlaybackState.ACTION_FAST_FORWARD or
                          android.media.session.PlaybackState.ACTION_REWIND or
                          android.media.session.PlaybackState.ACTION_SEEK_TO

            val stateBuilder = android.media.session.PlaybackState.Builder()
                .setActions(actions)
                .setState(
                    if (isPlaying) android.media.session.PlaybackState.STATE_PLAYING else android.media.session.PlaybackState.STATE_PAUSED,
                    (currentTime * 1000).toLong(),
                    if (isPlaying) 1.0f else 0.0f
                )
            session.setPlaybackState(stateBuilder.build())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun dispatchTouchToWebView(x: Float, y: Float) {
        val activePresentation = presentation ?: return
        if (activePresentation.isDrivingRestricted() || !activePresentation.isRootLayoutReady()) return
        val downTime = SystemClock.uptimeMillis()

        val downEvent = MotionEvent.obtain(
            downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0
        )
        activePresentation.rootLayout.dispatchTouchEvent(downEvent)
        downEvent.recycle()

        // 60ms delay ensures WebView's Chromium engine registers a genuine tap gesture
        mainHandler.postDelayed({
            val current = presentation
            if (current !== activePresentation || !current.isRootLayoutReady()) return@postDelayed
            val upTime = SystemClock.uptimeMillis()
            val upEvent = MotionEvent.obtain(
                downTime, upTime, MotionEvent.ACTION_UP, x, y, 0
            )
            current.rootLayout.dispatchTouchEvent(upEvent)
            upEvent.recycle()
        }, 60)
    }

    override fun onGetTemplate(): Template {
        val actionStripBuilder = ActionStrip.Builder()

        // 1. Back button (Icon-only)
        actionStripBuilder.addAction(
            Action.Builder()
                .setIcon(CarIcon.BACK)
                .setOnClickListener {
                    mainHandler.post {
                        val activePresentation = presentation ?: return@post
                        if (activePresentation.isSimulatedFullscreen || activePresentation.customView != null) {
                            activePresentation.exitFullscreen()
                        } else if (activePresentation.webView.canGoBack()) {
                            activePresentation.webView.goBack()
                        }
                    }
                }
                .build()
        )

        // 2. Reload button (Icon-only)
        val refreshIcon = CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(
                carContext,
                R.drawable.ic_refresh
            )
        ).build()

        actionStripBuilder.addAction(
            Action.Builder()
                .setIcon(refreshIcon)
                .setOnClickListener {
                    mainHandler.post {
                        presentation?.webView?.reload()
                    }
                }
                .build()
        )

        return NavigationTemplate.Builder()
            .setActionStrip(actionStripBuilder.build())
            .setMapActionStrip(
                ActionStrip.Builder()
                    .addAction(Action.PAN)
                    .build()
            )
            .build()
    }

    inner class CustomSurfaceCallback : SurfaceCallback {
        private var surfaceWidth = 1280
        private var surfaceHeight = 720
        private var surfaceDpi = 160

        private var lastTapTime = 0L
        private var lastTapX = 0f
        private var lastTapY = 0f
        private var pendingTapRunnable: Runnable? = null

        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            val surface = surfaceContainer.surface ?: return
            surfaceWidth = surfaceContainer.width
            surfaceHeight = surfaceContainer.height
            surfaceDpi = surfaceContainer.dpi

            mainHandler.post {
                try {
                    // 1. REVERSE GEAR ANTI-RELOAD: If presentation & virtualDisplay already exist, rebind surface!
                    if (virtualDisplay != null && presentation != null) {
                        try {
                            android.util.Log.d("CustomCarAppScreen", "Re-attaching existing surface after camera/interruption: ${surfaceWidth}x${surfaceHeight}")
                            virtualDisplay?.resize(surfaceWidth, surfaceHeight, surfaceDpi)
                            virtualDisplay?.setSurface(surface)
                            presentation?.show()
                            presentation?.resumePoller()
                            presentation?.let { PlaybackSyncManager.connectRemoteDisplay(it::openRemotePage) }
                            val shouldResume = wasPlayingBeforeSurfaceDestroyed
                            wasPlayingBeforeSurfaceDestroyed = false
                            if (shouldResume && presentation?.isDrivingRestricted() != true) {
                                mainHandler.postDelayed({
                                    if (presentation?.isDrivingRestricted() != true) {
                                        presentation?.play()
                                    }
                                }, 350)
                            }
                            presentation?.updateDrivingRestrictionState(isCarMoving)
                            val hasGmsSpeed = carContext.checkSelfPermission("com.google.android.gms.permission.CAR_SPEED") == android.content.pm.PackageManager.PERMISSION_GRANTED
                            val hasAndroidSpeed = carContext.checkSelfPermission("android.car.permission.CAR_SPEED") == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (hasGmsSpeed || hasAndroidSpeed) {
                                registerSpeedListener()
                            }
                            return@post
                        } catch (rebindError: Exception) {
                            android.util.Log.w("CustomCarAppScreen", "Failed to rebind surface to existing VirtualDisplay, recreating: ${rebindError.message}")
                            cleanupPresentation()
                        }
                    }

                    // 2. Fresh initialization or fallback
                    cleanupPresentation()
                    if (mediaSession == null) {
                        setupMediaSession()
                    }
                    PlaybackSyncManager.updateConnectionState(RemoteConnectionState.CONNECTING)

                    val displayManager = carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                    virtualDisplay = displayManager.createVirtualDisplay(
                        "CarVirtualDisplay",
                        surfaceWidth,
                        surfaceHeight,
                        surfaceDpi,
                        surface,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                    )

                    val display = virtualDisplay?.display
                    if (display != null) {
                        // Restore previous video & timestamp if available
                        val initialUrl = if (lastActiveVideoId.isNotEmpty() && lastActiveTime > 2.0) {
                            "https://m.youtube.com/watch?v=$lastActiveVideoId&t=${lastActiveTime.toInt()}s"
                        } else if (lastActiveUrl.isNotEmpty()) {
                            lastActiveUrl
                        } else {
                            sharedPrefManager.streamUrl
                        }

                        presentation = CarPresentation(
                            context = carContext,
                            display = display,
                            startUrl = initialUrl,
                            onFullscreenChanged = { entered ->
                                PlaybackSyncManager.updateCarFullscreen(entered)
                                mainHandler.post { invalidate() }
                            },
                            onPlaybackUpdate = { title, channel, curTime, dur, isPlay, vId, pageUrl ->
                                handlePlaybackUpdate(title, channel, curTime, dur, isPlay, vId, pageUrl)
                            },
                            onUrlNavigated = { url ->
                                lastActiveUrl = url
                            }
                        )
                        presentation?.show()
                        presentation?.let { PlaybackSyncManager.connectRemoteDisplay(it::openRemotePage) }

                        val hasGmsSpeed = carContext.checkSelfPermission("com.google.android.gms.permission.CAR_SPEED") == android.content.pm.PackageManager.PERMISSION_GRANTED
                        val hasAndroidSpeed = carContext.checkSelfPermission("android.car.permission.CAR_SPEED") == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (hasGmsSpeed || hasAndroidSpeed) {
                            registerSpeedListener()
                        }

                        presentation?.updateDrivingRestrictionState(isCarMoving)
                    } else {
                        cleanupPresentation()
                    }
                } catch (e: Exception) {
                    cleanupPresentation()
                    e.printStackTrace()
                }
            }
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            mainHandler.post {
                if (presentation != null) {
                    PlaybackSyncManager.updateConnectionState(RemoteConnectionState.DISPLAY_PAUSED)
                }
                presentation?.pausePoller()
                android.util.Log.d("CustomCarAppScreen", "Surface destroyed (e.g. reverse camera). Pausing display without destroying WebView.")
                unregisterSpeedListener()
                pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                pendingTapRunnable = null

                wasPlayingBeforeSurfaceDestroyed = lastActiveIsPlaying
                if (wasPlayingBeforeSurfaceDestroyed) {
                    presentation?.pause()
                }
                // Decouple physical surface so VirtualDisplay pauses frame generation without destroying WebView
                try {
                    virtualDisplay?.setSurface(null)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        override fun onClick(x: Float, y: Float) {
            if (presentation?.isDrivingRestricted() == true) {
                pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                pendingTapRunnable = null
                lastTapTime = 0L
                return
            }
            val now = SystemClock.uptimeMillis()
            val timeDelta = now - lastTapTime
            val distance = Math.hypot((x - lastTapX).toDouble(), (y - lastTapY).toDouble())
            val maxDoubleTapDistancePx = (64.0 * surfaceDpi.coerceAtLeast(120) / 160.0)

            // Double-tap seek gestures when video is active
            if (lastActiveVideoId.isNotEmpty() && timeDelta in 50..350 && distance < maxDoubleTapDistancePx) {
                pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
                pendingTapRunnable = null
                lastTapTime = 0L

                mainHandler.post {
                    val activePresentation = presentation ?: return@post
                    if (activePresentation.isDrivingRestricted()) return@post
                    val screenWidth = activePresentation.rootLayout.width.takeIf { it > 0 } ?: surfaceWidth

                    if (x < screenWidth * 0.35f) {
                        // Double-tap LEFT: Seek -10s
                        activePresentation.seekRelative(-10.0)
                    } else if (x > screenWidth * 0.65f) {
                        // Double-tap RIGHT: Seek +10s
                        activePresentation.seekRelative(10.0)
                    } else {
                        // Double-tap CENTER: Toggle Play / Pause
                        activePresentation.togglePlayPause()
                    }
                }
            } else if (lastActiveVideoId.isNotEmpty()) {
                // Video active: wait 220ms to distinguish single tap vs double tap
                lastTapTime = now
                lastTapX = x
                lastTapY = y

                val runnable = Runnable {
                    dispatchTouchToWebView(x, y)
                    pendingTapRunnable = null
                }
                pendingTapRunnable = runnable
                mainHandler.postDelayed(runnable, 220)
            } else {
                // Browsing mode (no video active): instantaneous tap with 0ms delay!
                lastTapTime = now
                lastTapX = x
                lastTapY = y
                dispatchTouchToWebView(x, y)
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingTapRunnable = null
            lastTapTime = 0L

            mainHandler.post {
                val activePresentation = presentation
                if (activePresentation != null) {
                    if (activePresentation.isDrivingRestricted() ||
                        activePresentation.isSimulatedFullscreen ||
                        activePresentation.customView != null
                    ) {
                        return@post
                    }
                    val targetView = activePresentation.customView ?: activePresentation.webView
                    targetView.scrollBy(distanceX.toInt(), distanceY.toInt())
                }
            }
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            pendingTapRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingTapRunnable = null
            lastTapTime = 0L

            mainHandler.post {
                val activePresentation = presentation ?: return@post
                if (activePresentation.isDrivingRestricted() ||
                    activePresentation.isSimulatedFullscreen ||
                    activePresentation.customView != null
                ) {
                    return@post
                }
                val targetView = activePresentation.customView ?: activePresentation.webView
                val scrollY = (-velocityY * 0.35f).toInt()
                targetView.scrollBy(0, scrollY)
            }
        }
    }

    private fun cleanupPresentation(releaseMediaSession: Boolean = false) {
        try {
            mainHandler.removeCallbacksAndMessages(null)
            unregisterSpeedListener()
            com.example.youtubeauto.data.PlaybackSyncManager.onCommandTriggered = null
            com.example.youtubeauto.data.PlaybackSyncManager.resetOnDisconnect()
            if (releaseMediaSession) {
                mediaSession?.isActive = false
                mediaSession?.release()
                mediaSession = null
            }
            presentation?.destroyPresentation()
            presentation?.dismiss()
            presentation = null
            virtualDisplay?.release()
            virtualDisplay = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

class CarPresentation(
    context: Context, 
    display: Display, 
    private val startUrl: String,
    private val onFullscreenChanged: (Boolean) -> Unit,
    private val onPlaybackUpdate: ((title: String, channel: String, currentTime: Double, duration: Double, isPlaying: Boolean, videoId: String, pageUrl: String) -> Unit)? = null,
    private val onUrlNavigated: ((String) -> Unit)? = null
) : Presentation(context, display) {

    private var remotePage: RemotePageRequest? = null
    @Volatile
    private var pendingInternalPrefUrl: String? = null
    private var remotePageStarted = false
    private var autoFullscreenPending = false
    private var autoFullscreenAttempts = 0
    private val autoFullscreenRunnable = object : Runnable {
        override fun run() {
            if (!isPollerActive || isSimulatedFullscreen || customView != null) return
            val bypassAllowed = SharedPrefManager(context).allowPlaybackWhileDriving
            if (isCarMovingState && !bypassAllowed) return

            enterFullscreenFromRemote()
            autoFullscreenAttempts++
            if (autoFullscreenAttempts < 8) {
                mainHandler.postDelayed(this, 450)
            }
        }
    }

    fun isOpeningRemotePage(url: String): Boolean = remotePage?.url == url

    fun consumeInternalRemoteUrl(url: String): Boolean {
        if (remotePage?.url == url) {
            if (pendingInternalPrefUrl == url) pendingInternalPrefUrl = null
            return true
        }
        if (pendingInternalPrefUrl == url) {
            pendingInternalPrefUrl = null
            return true
        }
        return false
    }

    fun openRemotePage(request: RemotePageRequest) {
        mainHandler.removeCallbacks(autoFullscreenRunnable)
        remotePage = request
        remotePageStarted = false
        autoFullscreenPending = request.enterFullscreenOnOpen
        try {
            webView.stopLoading()
            val prefs = SharedPrefManager(context)
            if (prefs.streamUrl != request.url) {
                pendingInternalPrefUrl = request.url
                prefs.streamUrl = request.url
            }
            if (isSimulatedFullscreen || customView != null) exitFullscreen()
            webView.loadUrl(request.url)
        } catch (_: RuntimeException) {
            finishRemotePage(RemoteDeliveryStatus.LOAD_FAILED)
        }
    }

    private fun finishRemotePage(status: RemoteDeliveryStatus) {
        val request = remotePage ?: return
        remotePage = null
        val shouldEnterFullscreen = status == RemoteDeliveryStatus.OPENED && autoFullscreenPending
        autoFullscreenPending = false
        PlaybackSyncManager.completeRemotePage(request, status)
        if (shouldEnterFullscreen) {
            scheduleAutoEnterCarFullscreen()
        }
    }

    private fun scheduleAutoEnterCarFullscreen() {
        mainHandler.removeCallbacks(autoFullscreenRunnable)
        autoFullscreenAttempts = 0
        mainHandler.postDelayed(autoFullscreenRunnable, 250)
    }

    private fun isRemoteTarget(url: String): Boolean {
        val request = remotePage ?: return false
        return matchesRemotePage(request.url, url)
    }

    lateinit var rootLayout: FrameLayout
    lateinit var webView: WebView
    
    var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    
    private var restrictionOverlay: android.widget.LinearLayout? = null
    private var isCarMovingState = false

    fun isRootLayoutReady(): Boolean = ::rootLayout.isInitialized && ::webView.isInitialized

    fun isDrivingRestricted(): Boolean = isCarMovingState && !SharedPrefManager(context).allowPlaybackWhileDriving

    private fun createRestrictionOverlay(context: Context): android.widget.LinearLayout {
        val layout = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setBackgroundColor(android.graphics.Color.BLACK)
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }

        val icon = android.widget.TextView(context).apply {
            text = "⚠️"
            textSize = 54f
            gravity = android.view.Gravity.CENTER
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 16
            }
        }

        val title = android.widget.TextView(context).apply {
            text = "Video Playback Restricted"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 22f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = android.view.Gravity.CENTER
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 8
            }
        }

        val message = android.widget.TextView(context).apply {
            text = "For your safety, video streaming is disabled while the vehicle is in motion."
            setTextColor(android.graphics.Color.LTGRAY)
            textSize = 15f
            gravity = android.view.Gravity.CENTER
            setPadding(48, 0, 48, 0)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        layout.addView(icon)
        layout.addView(title)
        layout.addView(message)
        return layout
    }

    fun updateDrivingRestrictionState(moving: Boolean? = null) {
        if (moving != null) {
            isCarMovingState = moving
        }

        mainHandler.post {
            if (isDrivingRestricted()) {
                restrictionOverlay?.visibility = View.VISIBLE
                restrictionOverlay?.bringToFront()
                if (::webView.isInitialized) {
                    webView.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.pause();});", null)
                }
            } else {
                restrictionOverlay?.visibility = View.GONE
            }
        }
    }
    var isSimulatedFullscreen = false
    private var isPollerActive = true
    private val mainHandler = Handler(Looper.getMainLooper())

    private val adBlockAndFullscreenJs = """
        (function() {
            var applyStyles = function() {
                var style = document.getElementById('simulated-fullscreen-style');
                if (!style && document.head) {
                    style = document.createElement('style');
                    style.id = 'simulated-fullscreen-style';
                    style.textContent = `
                        ytm-autonav-bar, 
                        ytm-playlist-panel-renderer, 
                        ytm-mealbar-promo-renderer, 
                        ytm-bottom-sheet-renderer,
                        .ytm-autonav-bar, 
                        .ytm-playlist-panel, 
                        .ytm-playlist-panel-renderer, 
                        .ytm-mealbar-promo-renderer,
                        .ytm-bottom-sheet-renderer,
                        .yt-spec-bottom-sheet-layout,
                        .ytm-pivot-bar-renderer {
                            display: none !important;
                            visibility: hidden !important;
                            height: 0 !important;
                            opacity: 0 !important;
                            pointer-events: none !important;
                        }
                        video.yt-auto-car-video {
                            position: fixed !important;
                            inset: 0 !important;
                            width: 100% !important;
                            height: 100% !important;
                            min-width: 100% !important;
                            min-height: 100% !important;
                            max-width: none !important;
                            max-height: none !important;
                            display: block !important;
                            transform: none !important;
                            margin: 0 !important;
                            padding: 0 !important;
                            border: 0 !important;
                            border-radius: 0 !important;
                            object-fit: contain !important;
                            background: black !important;
                            z-index: 2147483647 !important;
                        }
                        .yt-auto-car-ancestor {
                            transform: none !important;
                            contain: none !important;
                            filter: none !important;
                            perspective: none !important;
                            overflow: visible !important;
                            clip-path: none !important;
                            will-change: auto !important;
                            z-index: 2147483647 !important;
                        }
                    `;
                    document.head.appendChild(style);
                }
            };
            
            applyStyles();
            
            if (!document.getElementById('simulated-fullscreen-style') && !window.StyleObserverActive) {
                var headTarget = document.head || document.documentElement;
                if (headTarget) {
                    window.StyleObserverActive = true;
                    var headObserver = new MutationObserver(function() {
                        applyStyles();
                        if (document.getElementById('simulated-fullscreen-style')) {
                            headObserver.disconnect();
                            window.StyleObserverActive = false;
                        }
                    });
                    headObserver.observe(headTarget, { childList: true });
                }
            }
            
            if (window.ytAutoCarVideo) return;
            var active = null;
            var ancestors = [];
            var usedPopover = false;
            var observer = new MutationObserver(function() {
                if (active && !active.isConnected) exit();
            });
            function exit() {
                if (!active) return;
                observer.disconnect();
                active.removeEventListener('toggle', onToggle);
                if (usedPopover) {
                    if (active.matches(':popover-open')) active.hidePopover();
                    active.removeAttribute('popover');
                }
                active.classList.remove('yt-auto-car-video');
                ancestors.forEach(function(node) { node.classList.remove('yt-auto-car-ancestor'); });
                ancestors = [];
                active = null;
                usedPopover = false;
                window.AndroidFullscreen.onExitedFullscreen();
            }
            function onToggle() {
                if (active && usedPopover && !active.matches(':popover-open')) exit();
            }
            window.ytAutoCarVideo = {
                exit: exit,
                enter: function() {
                    if (active || document.fullscreenElement) return;
                    var videos = Array.from(document.querySelectorAll('video'));
                    var video = videos.find(function(v) { return !v.paused && v.getClientRects().length; }) ||
                        videos.find(function(v) { return v.getClientRects().length; });
                    if (!video) return;
                    applyStyles();
                    active = video;
                    video.classList.add('yt-auto-car-video');
                    if (video.showPopover && !video.hasAttribute('popover')) {
                        try {
                            video.setAttribute('popover', 'manual');
                            video.showPopover();
                            usedPopover = true;
                            video.addEventListener('toggle', onToggle);
                        } catch (error) {
                            video.removeAttribute('popover');
                        }
                    }
                    if (!usedPopover) {
                        for (var parent = video.parentElement; parent; parent = parent.parentElement) {
                            parent.classList.add('yt-auto-car-ancestor');
                            ancestors.push(parent);
                        }
                    }
                    observer.observe(document.documentElement, {subtree: true, childList: true});
                    var rect = video.getBoundingClientRect();
                    if (rect.width >= window.innerWidth - 2 && rect.height >= window.innerHeight - 2) {
                        window.AndroidFullscreen.onEnteredFullscreen();
                    } else {
                        exit();
                    }
                }
            };
        })();
    """.trimIndent()

    private val metadataHelperJs by lazy {
        val metadataReader = context.assets.open("now-playing-metadata.js").bufferedReader().use { it.readText() }
        """
        (function() {
            if (typeof window.__ytAutoReadMetadata === 'function') return;
            $metadataReader
            window.__ytAutoReadMetadata = readNowPlayingMetadata;
        })();
        """.trimIndent()
    }

    private val videoStatePollJs = """
        (function() {
            var video = null;
            var videos = document.querySelectorAll('video');
            for (var i = 0; i < videos.length; i++) {
                var v = videos[i];
                if (v.src && (v.currentTime > 0 || !v.paused || v.className.indexOf('html5-main-video') !== -1)) {
                    video = v;
                    break;
                }
            }
            if (!video && videos.length > 0) {
                video = videos[0];
            }

            var videoId = "";
            var urlMatch = window.location.href.match(/[?&]v=([^&#]+)/) || 
                           window.location.href.match(/\/embed\/([^&#?]+)/) || 
                           window.location.href.match(/\/shorts\/([^&#?]+)/) ||
                           window.location.href.match(/\/live\/([^&#?]+)/);
            if (urlMatch) { videoId = urlMatch[1]; }

            if (!video || !videoId) {
                if (window.AndroidPlayback) {
                    window.AndroidPlayback.reportPlaybackState(JSON.stringify({"hasVideo": false}));
                }
                return;
            }
            if (typeof window.__ytAutoReadMetadata !== 'function') {
                if (!window.__ytAutoMetadataRequested && window.AndroidPlayback && window.AndroidPlayback.requestMetadataHelper) {
                    window.__ytAutoMetadataRequested = true;
                    window.AndroidPlayback.requestMetadataHelper();
                }
                return;
            }
            var player = document.querySelector('.html5-video-player');
            var title = "";
            var titleEl = document.querySelector('h2.slim-video-metadata-title, .ytm-slim-video-metadata-title, h1.media-item-metadata-title, .ytm-slim-video-information-holder .ytm-slim-video-metadata-title');
            if (titleEl) { title = titleEl.innerText; } else { title = document.title.replace(" - YouTube", ""); }
            var rawDur = video.duration;
            var metadata = window.__ytAutoReadMetadata(videoId, player, rawDur);
            var isLive = !isFinite(rawDur) || rawDur <= 0;
            
            var qualityLevels = [];
            var currentQuality = "";
            if (player) {
                if (typeof player.getAvailableQualityLevels === 'function') {
                    qualityLevels = player.getAvailableQualityLevels();
                }
                if (typeof player.getPlaybackQuality === 'function') {
                    currentQuality = player.getPlaybackQuality();
                }
            }
            
            var data = {
                "hasVideo": true,
                "url": window.location.href,
                "title": title || "",
                "channel": metadata.channel,
                "channelAvatarUrl": metadata.avatarUrl,
                "videoSubtitle": metadata.subtitle,
                "videoSummary": metadata.summary,
                "chapters": metadata.chapters,
                "currentTime": Math.round((video.currentTime || 0) * 10) / 10,
                "duration": isFinite(rawDur) ? (Math.round((rawDur || 0) * 10) / 10) : 0,
                "isPlaying": !video.paused,
                "isBuffering": video.seeking || (video.readyState < 3),
                "isLive": isLive,
                "playbackSpeed": video.playbackRate || 1.0,
                "videoId": videoId,
                "qualityLevels": qualityLevels || [],
                "currentQuality": currentQuality || "",
                "videoResolution": Math.min(video.videoWidth || 0, video.videoHeight || 0)
            };
            if (window.AndroidPlayback) {
                window.AndroidPlayback.reportPlaybackState(JSON.stringify(data));
            }
        })();
        """.trimIndent()

    private val splashHtml = """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <style>
                body {
                    background-color: #000000;
                    color: #ffffff;
                    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    justify-content: center;
                    height: 100vh;
                    margin: 0;
                    padding: 20px;
                    box-sizing: border-box;
                    text-align: center;
                }
                .logo-container {
                    display: flex;
                    align-items: center;
                    margin-bottom: 30px;
                }
                .play-icon {
                    width: 45px;
                    height: 32px;
                    background-color: #FF0000;
                    border-radius: 8px;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                }
                .play-arrow {
                    width: 0;
                    height: 0;
                    border-top: 8px solid transparent;
                    border-bottom: 8px solid transparent;
                    border-left: 14px solid #ffffff;
                }
                .logo-text {
                    font-size: 28px;
                    font-weight: bold;
                    margin-left: 12px;
                    letter-spacing: -1px;
                }
                .content-box {
                    display: flex;
                    flex-direction: row;
                    align-items: center;
                    justify-content: space-evenly;
                    width: 100%;
                    max-width: 800px;
                    background-color: #0d0d0d;
                    border: 1px solid #272727;
                    border-radius: 20px;
                    padding: 30px;
                    box-sizing: border-box;
                }
                .qr-section {
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                }
                .qr-code {
                    width: 200px;
                    height: 200px;
                    background-color: #ffffff;
                    padding: 10px;
                    border-radius: 12px;
                    margin-bottom: 15px;
                }
                .instructions {
                    font-size: 15px;
                    color: #aaaaaa;
                    max-width: 250px;
                    line-height: 1.4;
                }
                .instructions b {
                    color: #ffffff;
                }
                .divider {
                    width: 1px;
                    height: 200px;
                    background-color: #272727;
                }
                .guest-section {
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    justify-content: center;
                    max-width: 280px;
                }
                .guest-title {
                    font-size: 20px;
                    font-weight: bold;
                    margin-bottom: 10px;
                }
                .guest-desc {
                    font-size: 13px;
                    color: #aaaaaa;
                    margin-bottom: 25px;
                    line-height: 1.4;
                }
                .btn {
                    background-color: #ffffff;
                    color: #000000;
                    border: none;
                    padding: 12px 30px;
                    font-size: 15px;
                    font-weight: bold;
                    border-radius: 30px;
                    cursor: pointer;
                    transition: transform 0.2s;
                }
                .btn:active {
                    transform: scale(0.95);
                }
                @media (max-width: 650px) {
                    .content-box {
                        flex-direction: column;
                        padding: 20px;
                    }
                    .divider {
                        width: 100%;
                        height: 1px;
                        margin: 25px 0;
                    }
                }
            </style>
        </head>
        <body>
            <div class="logo-container">
                <div class="play-icon">
                    <div class="play-arrow"></div>
                </div>
                <div class="logo-text">YouTube Auto</div>
            </div>
            
            <div class="content-box">
                <div class="qr-section">
                    <img class="qr-code" src="https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=yauto%3A%2F%2Flogin" alt="Scan to Login">
                    <div class="instructions">Scan QR code to <b>Log In securely</b> via your phone.</div>
                </div>
                
                <div class="divider"></div>
                
                <div class="guest-section">
                    <div class="guest-title">Use without Account</div>
                    <div class="guest-desc">Browse trending videos, search, and watch anonymously in Guest Mode.</div>
                    <button class="btn" onclick="location.href='https://m.youtube.com'">Use Guest Mode</button>
                </div>
            </div>
        </body>
        </html>
    """.trimIndent()

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setup layout window properties
        window?.setType(WindowManager.LayoutParams.TYPE_PRIVATE_PRESENTATION)

        // Create overlay container layout
        rootLayout = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        webView = WebView(context).apply {
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            }

            addJavascriptInterface(AndroidFullscreenInterface { entered ->
                mainHandler.post {
                    if (!isPollerActive) return@post
                    isSimulatedFullscreen = entered
                    onFullscreenChanged(entered || customView != null)
                }
            }, "AndroidFullscreen")

            addJavascriptInterface(AndroidPlaybackInterface(), "AndroidPlayback")

            // Register Command Trigger Bridge
            com.example.youtubeauto.data.PlaybackSyncManager.onCommandTriggered = { js ->
                mainHandler.post {
                    if (js == PlaybackSyncManager.ENTER_CAR_FULLSCREEN) {
                        enterFullscreenFromRemote()
                    } else if (js == PlaybackSyncManager.EXIT_CAR_FULLSCREEN) {
                        if (isSimulatedFullscreen || customView != null) exitFullscreen()
                    } else if (js == PlaybackSyncManager.SYNC_LOGIN_RELOAD) {
                        android.webkit.CookieManager.getInstance().flush()
                        SharedPrefManager(context).apply {
                            isUserLoggedIn = true
                            skipLoginSplash = true
                        }
                        if (isSimulatedFullscreen || customView != null) exitFullscreen()
                        webView.loadUrl("https://m.youtube.com")
                    } else {
                        val isAllowedWhileRestricted = js.startsWith("window.history.back") ||
                            js.startsWith("window.location.reload") ||
                            (js.contains(".pause()") && !js.contains(".play()"))
                        if (isDrivingRestricted() && !isAllowedWhileRestricted) {
                            updateDrivingRestrictionState()
                        } else {
                            webView.evaluateJavascript(js, null)
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (isSimulatedFullscreen) {
                        isSimulatedFullscreen = false
                        view?.evaluateJavascript("window.ytAutoCarVideo && window.ytAutoCarVideo.exit();", null)
                        onFullscreenChanged(customView != null)
                    }
                    if (url != null && isRemoteTarget(url)) remotePageStarted = true
                    injectFullscreenHelper()
                    injectMetadataHelper()
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null && remotePageStarted && url == view?.url && isRemoteTarget(url)) {
                        finishRemotePage(RemoteDeliveryStatus.OPENED)
                    }
                    injectFullscreenHelper()
                    injectMetadataHelper()
                    if (url != null && !url.startsWith("about:") && !url.contains("accounts.google")) {
                        onUrlNavigated?.invoke(url)
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: android.webkit.WebResourceRequest,
                    error: android.webkit.WebResourceError
                ) {
                    if (request.isForMainFrame && isRemoteTarget(request.url.toString())) {
                        finishRemotePage(RemoteDeliveryStatus.LOAD_FAILED)
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: android.webkit.WebResourceRequest,
                    errorResponse: android.webkit.WebResourceResponse
                ) {
                    if (request.isForMainFrame && isRemoteTarget(request.url.toString())) {
                        finishRemotePage(RemoteDeliveryStatus.LOAD_FAILED)
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    injectFullscreenHelper()
                    if (url != null && !url.startsWith("about:") && !url.contains("accounts.google")) {
                        onUrlNavigated?.invoke(url)
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                    if (request?.isForMainFrame == true) {
                        val host = request.url?.host?.lowercase().orEmpty()
                        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be"
                        if (isYouTube) {
                            SharedPrefManager(context).skipLoginSplash = true
                        }
                    }
                    return false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    super.onShowCustomView(view, callback)
                    if (view == null || customView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customView = view
                    customViewCallback = callback
                    onFullscreenChanged(true)
                    
                    // Add the fullscreen video view directly to the root layout above the webView
                    rootLayout.addView(customView, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    ))
                    // Hide webView so the video has focus
                    webView.visibility = View.GONE
                    // Ensure safety restriction overlay stays on top of fullscreen video
                    restrictionOverlay?.bringToFront()
                }

                override fun onHideCustomView() {
                    super.onHideCustomView()
                    val activeCustomView = customView ?: return
                    
                    // Remove video view and restore WebView
                    rootLayout.removeView(activeCustomView)
                    customView = null
                    customViewCallback = null
                    onFullscreenChanged(isSimulatedFullscreen)

                    webView.visibility = View.VISIBLE
                    restrictionOverlay?.bringToFront()
                }

                override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                    if (consoleMessage != null) {
                        android.util.Log.d("WebViewConsole", "${consoleMessage.message()} -- From line ${consoleMessage.lineNumber()} of ${consoleMessage.sourceId()}")
                    }
                    return true
                }
            }
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val rules = setOf("https://*.youtube.com", "https://youtube.com")
            WebViewCompat.addDocumentStartJavaScript(webView, adBlockAndFullscreenJs, rules)
        }

        rootLayout.addView(webView)

        restrictionOverlay = createRestrictionOverlay(context)
        rootLayout.addView(restrictionOverlay)

        // On-screen feedback badge for double-tap seeking and playback toggles
        seekHudView = TextView(context).apply {
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(40, 24, 40, 24)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 32f
                setColor(Color.parseColor("#E6111111"))
                setStroke(3, Color.parseColor("#44FFFFFF"))
            }
            visibility = View.GONE
        }
        rootLayout.addView(seekHudView)

        setContentView(rootLayout)

        val sharedPrefs = SharedPrefManager(context)
        if (sharedPrefs.isUserLoggedIn || sharedPrefs.skipLoginSplash) {
            webView.loadUrl(startUrl)
        } else {
            webView.loadDataWithBaseURL("https://youtube.com", splashHtml, "text/html", "UTF-8", null)
        }

        // Start Kotlin-side polling loop to pull video state via evaluateJavascript
        startPlaybackStatePoll()
    }

    inner class AndroidPlaybackInterface {
        @JavascriptInterface
        fun reportPlaybackState(jsonStr: String) {
            mainHandler.post {
                handlePlaybackStateJson(jsonStr)
            }
        }

        @JavascriptInterface
        fun requestMetadataHelper() {
            mainHandler.post {
                if (::webView.isInitialized) {
                    injectMetadataHelper()
                }
            }
        }
    }

    private var seekHudView: TextView? = null
    private val hideHudRunnable = Runnable {
        seekHudView?.animate()?.alpha(0f)?.setDuration(250)?.withEndAction {
            seekHudView?.visibility = View.GONE
        }?.start()
    }

    fun showSeekFeedback(text: String, isLeft: Boolean, isCenter: Boolean = false) {
        mainHandler.post {
            if (isDrivingRestricted()) return@post
            mainHandler.removeCallbacks(hideHudRunnable)
            val hud = seekHudView ?: return@post
            hud.animate()?.cancel()
            hud.text = text
            val params = hud.layoutParams as? FrameLayout.LayoutParams ?: FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            params.gravity = if (isCenter) Gravity.CENTER else if (isLeft) (Gravity.START or Gravity.CENTER_VERTICAL) else (Gravity.END or Gravity.CENTER_VERTICAL)
            val margin = if (isCenter) 0 else 80
            params.setMargins(if (isLeft && !isCenter) margin else 0, 0, if (!isLeft && !isCenter) margin else 0, 0)
            hud.layoutParams = params
            hud.alpha = 1f
            hud.visibility = View.VISIBLE
            hud.bringToFront()
            mainHandler.postDelayed(hideHudRunnable, 750)
        }
    }

    private val activeVideoJs =
        "var vs=document.querySelectorAll('video'),v=null;for(var i=0;i<vs.length;i++){var c=vs[i];if(c.src&&(c.currentTime>0||!c.paused||c.className.indexOf('html5-main-video')!==-1)){v=c;break;}}if(!v&&vs.length){v=vs[0];}"

    fun play() {
        if (!::webView.isInitialized) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        webView.evaluateJavascript("${activeVideoJs}if (v) { v.play(); }", null)
    }

    fun pause() {
        if (!::webView.isInitialized) return
        webView.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.pause();});", null)
    }

    fun togglePlayPause() {
        if (!::webView.isInitialized) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        val js = """
            (function() {
                $activeVideoJs
                if (v) {
                    if (v.paused) {
                        v.play();
                        return "playing";
                    } else {
                        v.pause();
                        return "paused";
                    }
                }
                return "";
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { result ->
            val clean = result?.replace("\"", "") ?: ""
            if (clean == "playing") {
                showSeekFeedback("▶ Play", isLeft = false, isCenter = true)
            } else if (clean == "paused") {
                showSeekFeedback("⏸ Pause", isLeft = false, isCenter = true)
            }
        }
    }

    fun seekRelative(seconds: Double) {
        if (!::webView.isInitialized || !seconds.isFinite()) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        val js = """
            (function() {
                $activeVideoJs
                if (v) {
                    var newTime = v.currentTime + ($seconds);
                    if (newTime < 0) newTime = 0;
                    if (isFinite(v.duration) && v.duration > 0 && newTime > v.duration) newTime = v.duration;
                    v.currentTime = newTime;
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
        val text = if (seconds > 0) "+${seconds.toInt()}s ⏩" else "⏪ ${Math.abs(seconds.toInt())}s"
        showSeekFeedback(text, isLeft = seconds < 0, isCenter = false)
    }

    fun seekTo(seconds: Double) {
        if (!::webView.isInitialized || !seconds.isFinite()) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        val clamped = seconds.coerceAtLeast(0.0)
        val js = """
            (function() {
                $activeVideoJs
                if (v) {
                    var t = $clamped;
                    if (isFinite(v.duration) && v.duration > 0 && t > v.duration) t = v.duration;
                    v.currentTime = t;
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun skipNext() {
        if (!::webView.isInitialized) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        webView.evaluateJavascript(com.example.youtubeauto.data.PlaybackSyncManager.SKIP_NEXT_JS, null)
    }

    fun skipPrevious() {
        if (!::webView.isInitialized) return
        if (isDrivingRestricted()) {
            updateDrivingRestrictionState()
            return
        }
        webView.evaluateJavascript(com.example.youtubeauto.data.PlaybackSyncManager.SKIP_PREVIOUS_JS, null)
    }

    private var lastReportedVideoId = ""
    private var lastReportedIsPlaying = false
    private var lastReportedTime = 0.0
    private var lastReportedTitle = ""
    private var lastAppliedQualityVideoId = ""

    private fun applyPreferredQualityIfNeeded(videoId: String, availableLevels: List<String>) {
        val preferred = PlaybackSyncManager.selectedQualityPreference.value
        if (preferred.isBlank() || preferred == "auto" || videoId.isEmpty() || videoId == lastAppliedQualityVideoId) {
            return
        }
        if (availableLevels.isEmpty() || preferred !in availableLevels) {
            return
        }
        lastAppliedQualityVideoId = videoId
        val quotedQuality = JSONObject.quote(preferred)
        val js = """
            (function() {
                var q = $quotedQuality;
                var player = document.querySelector('.html5-video-player');
                if (player) {
                    if (typeof player.setPlaybackQualityRange === 'function') player.setPlaybackQualityRange(q);
                    if (typeof player.setPlaybackQuality === 'function') player.setPlaybackQuality(q);
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun handlePlaybackStateJson(jsonStr: String) {
        try {
            if (jsonStr.isEmpty() || jsonStr == "null") return
            val json = JSONObject(jsonStr)
            val hasVideo = json.optBoolean("hasVideo", false)
            if (hasVideo) {
                val videoId = json.optString("videoId", "")
                val isPlaying = json.optBoolean("isPlaying", false)
                if (isPlaying && isDrivingRestricted()) {
                    updateDrivingRestrictionState()
                }
                val currentTime = json.optDouble("currentTime", 0.0)
                val title = json.optString("title", "")
                val duration = json.optDouble("duration", 0.0)
                val isBuffering = json.optBoolean("isBuffering", false)
                val playbackSpeed = json.optDouble("playbackSpeed", 1.0)
                val previous = PlaybackSyncManager.playbackState.value
                    .takeIf { it.videoId == videoId }
                val channel = json.optString("channel", "").ifBlank { previous?.channel.orEmpty() }
                val sameChannel = previous?.channel.isNullOrBlank() || previous.channel == channel
                val channelAvatarUrl = json.optString("channelAvatarUrl", "")
                    .ifBlank { previous?.takeIf { sameChannel }?.channelAvatarUrl.orEmpty() }
                val videoSubtitle = json.optString("videoSubtitle", "")
                    .ifBlank { previous?.videoSubtitle.orEmpty() }
                val videoSummary = json.optString("videoSummary", "")
                    .ifBlank { previous?.videoSummary.orEmpty() }
                val isLive = json.optBoolean("isLive", false)
                val currentQuality = json.optString("currentQuality", "")
                val chapters = buildList {
                    val markers = json.optJSONArray("chapters") ?: return@buildList
                    for (index in 0 until markers.length()) {
                        val marker = markers.optJSONObject(index) ?: continue
                        val start = marker.optDouble("startSeconds").toFloat()
                        val name = marker.optString("title").trim()
                        if (start.isFinite() && start >= 0f && name.isNotEmpty()) {
                            add(VideoChapter(name, start))
                        }
                    }
                }.ifEmpty { previous?.chapters.orEmpty() }
                val videoResolution = json.optInt("videoResolution")
                val pageUrl = json.optString("url", "")

                val qLevelsJson = json.optJSONArray("qualityLevels")
                val qLevels = mutableListOf<String>()
                if (qLevelsJson != null) {
                    for (i in 0 until qLevelsJson.length()) {
                        val level = qLevelsJson.optString(i, "")
                        if (level.isNotEmpty()) {
                            qLevels.add(level)
                        }
                    }
                }
                applyPreferredQualityIfNeeded(videoId, qLevels)

                // Publish late metadata and playback flag changes even while paused; throttle steady progress.
                val timeDiff = Math.abs(currentTime - lastReportedTime)
                val stateChanged = videoId != lastReportedVideoId ||
                                   isPlaying != lastReportedIsPlaying ||
                                   title != lastReportedTitle ||
                                   channel != previous?.channel ||
                                   channelAvatarUrl != previous.channelAvatarUrl ||
                                   videoSubtitle != previous.videoSubtitle ||
                                   videoSummary != previous.videoSummary ||
                                   currentQuality != previous.currentQuality ||
                                   videoResolution != previous.videoResolution ||
                                   chapters != previous.chapters ||
                                   isBuffering != previous.isBuffering ||
                                   isLive != previous.isLive ||
                                   playbackSpeed != previous.playbackSpeed ||
                                   Math.abs(duration - previous.duration) >= 0.5 ||
                                   qLevels != previous.qualityLevels ||
                                   timeDiff >= 1.0

                if (stateChanged) {
                    lastReportedVideoId = videoId
                    lastReportedIsPlaying = isPlaying
                    lastReportedTime = currentTime
                    lastReportedTitle = title

                    onPlaybackUpdate?.invoke(title, channel, currentTime, duration, isPlaying, videoId, pageUrl)

                    com.example.youtubeauto.data.PlaybackSyncManager.updateState(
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
                        qualityLevels = qLevels,
                        currentQuality = currentQuality,
                        videoResolution = videoResolution,
                        chapters = chapters
                    )
                }
            } else {
                if (lastReportedVideoId.isNotEmpty()) {
                    lastReportedVideoId = ""
                    lastReportedIsPlaying = false
                    lastReportedTime = 0.0
                    lastReportedTitle = ""
                    lastAppliedQualityVideoId = ""

                    onPlaybackUpdate?.invoke("", "", 0.0, 0.0, false, "", "")

                    com.example.youtubeauto.data.PlaybackSyncManager.updateState(
                        title = "",
                        channel = "",
                        currentTime = 0.0,
                        duration = 0.0,
                        isPlaying = false,
                        isBuffering = false,
                        playbackSpeed = 1.0,
                        videoId = "",
                        qualityLevels = emptyList(),
                        currentQuality = ""
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private var pollRunnable: Runnable? = null

    private fun startPlaybackStatePoll() {
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        isPollerActive = true
        val runnable = object : Runnable {
            override fun run() {
                if (!isPollerActive) return
                try {
                    webView.evaluateJavascript(videoStatePollJs, null)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                if (isPollerActive) {
                    mainHandler.postDelayed(this, 1000)
                }
            }
        }
        pollRunnable = runnable
        mainHandler.postDelayed(runnable, 1000)
    }

    fun injectFullscreenHelper() {
        webView.evaluateJavascript(adBlockAndFullscreenJs, null)
    }

    fun injectMetadataHelper() {
        webView.evaluateJavascript(metadataHelperJs, null)
    }

    fun pausePoller() {
        isPollerActive = false
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        mainHandler.removeCallbacks(autoFullscreenRunnable)
    }

    fun resumePoller() {
        if (::webView.isInitialized && !isPollerActive) {
            startPlaybackStatePoll()
        }
    }

    private fun enterFullscreenFromRemote() {
        val bypassAllowed = SharedPrefManager(context).allowPlaybackWhileDriving
        if ((isCarMovingState && !bypassAllowed) || isSimulatedFullscreen || customView != null) return
        injectFullscreenHelper()
        webView.evaluateJavascript(
            "window.ytAutoCarVideo && window.ytAutoCarVideo.enter();",
            null
        )
    }

    fun exitFullscreen() {
        autoFullscreenPending = false
        mainHandler.removeCallbacks(autoFullscreenRunnable)
        if (isSimulatedFullscreen) {
            webView.evaluateJavascript("window.ytAutoCarVideo && window.ytAutoCarVideo.exit();", null)
        } else {
            // Triggers standard onHideCustomView to restore Web layout
            customViewCallback?.onCustomViewHidden()
        }
    }

    fun destroyPresentation() {
        try {
            isPollerActive = false
            mainHandler.removeCallbacksAndMessages(null)
            if (::webView.isInitialized) {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.destroy()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onStart() {
        super.onStart()
        if (::webView.isInitialized) {
            startPlaybackStatePoll()
        }
    }

    override fun onStop() {
        isPollerActive = false
        mainHandler.removeCallbacksAndMessages(null)
        super.onStop()
    }

    override fun dismiss() {
        isPollerActive = false
        mainHandler.removeCallbacksAndMessages(null)
        super.dismiss()
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                togglePlayPause()
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                play()
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                pause()
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                skipNext()
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                skipPrevious()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

class AndroidFullscreenInterface(private val onFullscreenChanged: (Boolean) -> Unit) {
    @JavascriptInterface
    fun onEnteredFullscreen() {
        onFullscreenChanged(true)
    }

    @JavascriptInterface
    fun onExitedFullscreen() {
        onFullscreenChanged(false)
    }
}


