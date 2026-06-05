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
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import com.example.youtubeauto.data.SharedPrefManager
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

class CustomCarAppScreen(carContext: CarContext) : Screen(carContext) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: CarPresentation? = null
    private val sharedPrefManager = SharedPrefManager(carContext)

    private val preferenceChangeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "stream_url") {
            mainHandler.post {
                val newUrl = sharedPrefManager.streamUrl
                presentation?.webView?.loadUrl(newUrl)
            }
        }
    }

    init {
        // Register the SurfaceCallback so we receive the car screen's Surface
        carContext.getCarService(androidx.car.app.AppManager::class.java)
            .setSurfaceCallback(CustomSurfaceCallback())

        // Register SharedPreferences change listener to support remote search/control from phone
        val prefs = carContext.getSharedPreferences("youtube_auto_prefs", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    private fun dispatchTouchToWebView(x: Float, y: Float) {
        val activePresentation = presentation ?: return
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()

        val downEvent = MotionEvent.obtain(
            downTime, eventTime, MotionEvent.ACTION_DOWN, x, y, 0
        )
        val upEvent = MotionEvent.obtain(
            downTime, eventTime + 100, MotionEvent.ACTION_UP, x, y, 0
        )

        // Dispatch touch directly to the root layout which forwards it to either the fullscreen custom view or the WebView
        activePresentation.rootLayout.dispatchTouchEvent(downEvent)
        activePresentation.rootLayout.dispatchTouchEvent(upEvent)

        downEvent.recycle()
        upEvent.recycle()
    }

    override fun onGetTemplate(): Template {
        val actionStripBuilder = ActionStrip.Builder()

        actionStripBuilder.addAction(
            Action.Builder()
                .setTitle("Go Back")
                .setOnClickListener {
                    mainHandler.post {
                        val activePresentation = presentation ?: return@post
                        // If simulated fullscreen or standard custom view is active, exit fullscreen first
                        if (activePresentation.isSimulatedFullscreen) {
                            activePresentation.exitFullscreen()
                        } else if (activePresentation.customView != null) {
                            activePresentation.exitFullscreen()
                        } else if (activePresentation.webView.canGoBack()) {
                            activePresentation.webView.goBack()
                        }
                    }
                }
                .build()
        )

        actionStripBuilder.addAction(
            Action.Builder()
                .setTitle("Reload")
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
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            val surface = surfaceContainer.surface ?: return

            mainHandler.post {
                try {
                    // Release any existing presentation or virtual display
                    cleanupPresentation()

                    val width = surfaceContainer.width
                    val height = surfaceContainer.height
                    val dpi = surfaceContainer.dpi

                    // Get display manager from CarContext
                    val displayManager = carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

                    // Create a hardware-accelerated VirtualDisplay backed by the car infotainment screen's Surface
                    virtualDisplay = displayManager.createVirtualDisplay(
                        "CarVirtualDisplay",
                        width,
                        height,
                        dpi,
                        surface,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                    )

                    val display = virtualDisplay?.display
                    if (display != null) {
                        // Instantiate and show the hardware-accelerated Presentation window on the virtual display
                        presentation = CarPresentation(carContext, display, sharedPrefManager.streamUrl)
                        presentation?.show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            mainHandler.post {
                cleanupPresentation()
            }
        }

        override fun onClick(x: Float, y: Float) {
            // Forward clicks directly to the presentation window
            mainHandler.post {
                presentation?.injectFullscreenHelper()
                dispatchTouchToWebView(x, y)
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            // Scroll WebView or custom layout directly based on drag offsets
            mainHandler.post {
                val activePresentation = presentation
                if (activePresentation != null) {
                    // If a custom fullscreen view is active, scroll it; otherwise scroll the WebView
                    val targetView = activePresentation.customView ?: activePresentation.webView
                    targetView.scrollBy(distanceX.toInt(), distanceY.toInt())
                }
            }
        }
    }

    private fun cleanupPresentation() {
        try {
            presentation?.dismiss()
            presentation = null
            virtualDisplay?.release()
            virtualDisplay = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

class CarPresentation(context: Context, display: Display, private val startUrl: String) : Presentation(context, display) {

    lateinit var rootLayout: FrameLayout
    lateinit var webView: WebView
    
    var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    var isSimulatedFullscreen = false

    private val adBlockAndFullscreenJs = """
        (function() {
            var applyStyles = function() {
                var style = document.getElementById('simulated-fullscreen-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'simulated-fullscreen-style';
                    style.innerHTML = `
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
                        .simulated-fullscreen {
                            position: fixed !important;
                            top: 0 !important;
                            left: 0 !important;
                            width: 100vw !important;
                            height: 100vh !important;
                            margin: 0 !important;
                            z-index: 99999999 !important;
                            background: black !important;
                            border-radius: 0 !important;
                            transition: none !important;
                        }
                        body.has-simulated-fullscreen {
                            overflow: hidden !important;
                            background: black !important;
                        }
                    `;
                    document.head.appendChild(style);
                }
            };
            
            applyStyles();
            
            if (!window.StyleObserverActive) {
                window.StyleObserverActive = true;
                var observer = new MutationObserver(function() {
                    applyStyles();
                });
                observer.observe(document.documentElement, { childList: true, subtree: true });
            }
            
            var fullscreenElement = null;
            
            var customRequest = function() {
                if (fullscreenElement === this) return Promise.resolve();
                fullscreenElement = this;
                this.classList.add('simulated-fullscreen');
                document.body.classList.add('has-simulated-fullscreen');
                
                var events = ['fullscreenchange', 'webkitfullscreenchange', 'mozfullscreenchange', 'MSFullscreenChange'];
                events.forEach(function(evt) {
                    var event = new Event(evt, { bubbles: true, cancelable: true });
                    document.dispatchEvent(event);
                });
                
                if (window.AndroidFullscreen) {
                    window.AndroidFullscreen.onEnteredFullscreen();
                }
                return Promise.resolve();
            };
            
            Element.prototype.requestFullscreen = customRequest;
            Element.prototype.webkitRequestFullscreen = customRequest;
            Element.prototype.mozRequestFullScreen = customRequest;
            Element.prototype.msRequestFullscreen = customRequest;
            
            var customExit = function() {
                if (fullscreenElement) {
                    fullscreenElement.classList.remove('simulated-fullscreen');
                    document.body.classList.remove('has-simulated-fullscreen');
                    fullscreenElement = null;
                }
                
                var events = ['fullscreenchange', 'webkitfullscreenchange', 'mozfullscreenchange', 'MSFullscreenChange'];
                events.forEach(function(evt) {
                    var event = new Event(evt, { bubbles: true, cancelable: true });
                    document.dispatchEvent(event);
                });
                
                if (window.AndroidFullscreen) {
                    window.AndroidFullscreen.onExitedFullscreen();
                }
                return Promise.resolve();
            };
            
            Document.prototype.exitFullscreen = customExit;
            Document.prototype.webkitExitFullscreen = customExit;
            Document.prototype.mozCancelFullScreen = customExit;
            Document.prototype.msExitFullscreen = customExit;
            
            Object.defineProperty(document, 'fullscreenElement', {
                get: function() { return fullscreenElement; },
                configurable: true
            });
            Object.defineProperty(document, 'webkitFullscreenElement', {
                get: function() { return fullscreenElement; },
                configurable: true
            });
            
            Object.defineProperty(document, 'fullscreenEnabled', {
                get: function() { return true; },
                configurable: true
            });
            Object.defineProperty(document, 'webkitFullscreenEnabled', {
                get: function() { return true; },
                configurable: true
            });
            Object.defineProperty(document, 'mozFullScreenEnabled', {
                get: function() { return true; },
                configurable: true
            });
            Object.defineProperty(document, 'msFullscreenEnabled', {
                get: function() { return true; },
                configurable: true
            });
        })();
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
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, http://g.co/chrome) Chrome/120.0.0.0 Mobile Safari/537.36"
            }

            addJavascriptInterface(object {
                @JavascriptInterface
                fun onEnteredFullscreen() {
                    isSimulatedFullscreen = true
                }

                @JavascriptInterface
                fun onExitedFullscreen() {
                    isSimulatedFullscreen = false
                }
            }, "AndroidFullscreen")

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    injectFullscreenHelper()
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    injectFullscreenHelper()
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    injectFullscreenHelper()
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    super.onShowCustomView(view, callback)
                    if (customView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customView = view
                    customViewCallback = callback
                    
                    // Add the fullscreen video view directly to the root layout above the webView
                    rootLayout.addView(customView, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    ))
                    // Hide webView so the video has focus
                    webView.visibility = View.GONE
                }

                override fun onHideCustomView() {
                    super.onHideCustomView()
                    val activeCustomView = customView ?: return
                    
                    // Remove video view and restore WebView
                    rootLayout.removeView(activeCustomView)
                    customView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    
                    webView.visibility = View.VISIBLE
                }
            }
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val rules = setOf("https://*.youtube.com", "https://youtube.com")
            WebViewCompat.addDocumentStartJavaScript(webView, adBlockAndFullscreenJs, rules)
        }

        rootLayout.addView(webView)
        setContentView(rootLayout)
        webView.loadUrl(startUrl)
    }

    fun injectFullscreenHelper() {
        webView.evaluateJavascript(adBlockAndFullscreenJs, null)
    }

    fun exitFullscreen() {
        if (isSimulatedFullscreen) {
            webView.evaluateJavascript("document.exitFullscreen();", null)
        } else {
            // Triggers standard onHideCustomView to restore Web layout
            webView.webChromeClient?.onHideCustomView()
        }
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                webView.evaluateJavascript("document.querySelector('video')?.paused ? document.querySelector('video')?.play() : document.querySelector('video')?.pause();", null)
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                webView.evaluateJavascript("document.querySelector('video')?.play();", null)
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                webView.evaluateJavascript("document.querySelector('video')?.pause();", null)
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                webView.evaluateJavascript("document.querySelector('.ytp-next-button')?.click();", null)
                return true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                webView.evaluateJavascript("window.history.back();", null)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
