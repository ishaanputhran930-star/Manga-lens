package com.mangalens.app.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mangalens.app.MainActivity
import com.mangalens.app.capture.ScreenCaptureManager
import com.mangalens.app.model.ReadingDirection
import com.mangalens.app.model.SpeechBubble
import com.mangalens.app.ocr.BubbleDetector
import com.mangalens.app.ui.FloatingBubbleIcon
import com.mangalens.app.ui.OverlayViewer
import com.mangalens.app.ui.theme.MangaLensTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var captureManager: ScreenCaptureManager
    private lateinit var bubbleDetector: BubbleDetector

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bubbleView: ComposeView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleOwner: ComposeOverlayOwner? = null

    private var overlayView: ComposeView? = null
    private var overlayOwner: ComposeOverlayOwner? = null

    private var activeBitmap: Bitmap? = null
    private var readingDirection = ReadingDirection.RTL
    private var isCapturing = false

    private val overlayBubbles = mutableStateOf<List<SpeechBubble>>(emptyList())
    private val overlayBitmapState = mutableStateOf<Bitmap?>(null)

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(WindowManager::class.java)
        captureManager = ScreenCaptureManager(this)
        bubbleDetector = BubbleDetector()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                intent.getStringExtra(EXTRA_DIRECTION)?.let {
                    readingDirection = ReadingDirection.valueOf(it)
                }

                startForegroundCompat()

                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    captureManager.start(resultCode, resultData) { stopSelf() }
                    showFloatingBubble()
                } else {
                    stopSelf()
                }
            }
            ACTION_SET_DIRECTION -> {
                intent.getStringExtra(EXTRA_DIRECTION)?.let {
                    readingDirection = ReadingDirection.valueOf(it)
                }
            }
            ACTION_STOP -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_zoom)
            .setContentTitle("MangaLens active")
            .setContentText("Tap the edge bubble to zoom into speech bubbles.")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBubble() {
        if (bubbleView != null) return

        val density = resources.displayMetrics.density
        val sizePx = (52 * density).toInt()
        val edgeMargin = (12 * density).toInt()

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - edgeMargin
            y = (resources.displayMetrics.heightPixels * 0.56f).toInt()
        }

        val owner = ComposeOverlayOwner().apply { onCreate() }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                MangaLensTheme {
                    FloatingBubbleIcon()
                }
            }
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var touchDownX = 0f
        var touchDownY = 0f
        var isDragging = false

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchDownX = event.rawX
                    touchDownY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchDownX).toInt()
                    val dy = (event.rawY - touchDownY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        isDragging = true
                    }
                    if (isDragging) {
                        params.x = startX + dx
                        params.y = (startY + dy).coerceIn(
                            (48 * density).toInt(),
                            resources.displayMetrics.heightPixels - sizePx - (48 * density).toInt()
                        )
                        windowManager.updateViewLayout(view, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        snapBubbleToEdge(view, params, sizePx, edgeMargin)
                    } else {
                        onBubbleTapped()
                    }
                    true
                }
                else -> false
            }
        }

        bubbleOwner = owner
        bubbleParams = params
        bubbleView = view
        windowManager.addView(view, params)
    }

    private fun snapBubbleToEdge(
        view: View,
        params: WindowManager.LayoutParams,
        sizePx: Int,
        edgeMargin: Int
    ) {
        val screenW = resources.displayMetrics.widthPixels
        val targetX = if (params.x + sizePx / 2 < screenW / 2) {
            edgeMargin
        } else {
            screenW - sizePx - edgeMargin
        }
        ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                if (view.isAttachedToWindow) {
                    windowManager.updateViewLayout(view, params)
                }
            }
            start()
        }
    }

    private fun onBubbleTapped() {
        if (isCapturing || overlayView != null) return
        isCapturing = true

        serviceScope.launch {
            try {
                // Temporarily hide bubble so it never appears inside its own capture
                bubbleView?.visibility = View.INVISIBLE

                val captured = captureManager.captureSingleFrame()
                if (captured == null) {
                    bubbleView?.visibility = View.VISIBLE
                    return@launch
                }

                // Store active frame & run on-device ML Kit detection
                activeBitmap = captured
                overlayBitmapState.value = captured
                overlayBubbles.value = bubbleDetector.detectBubbles(captured, readingDirection)

                showOverlayViewer()
            } finally {
                isCapturing = false
            }
        }
    }

    private fun showOverlayViewer() {
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        val owner = ComposeOverlayOwner().apply { onCreate() }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val bmp = overlayBitmapState.value
                if (bmp != null) {
                    MangaLensTheme {
                        OverlayViewer(
                            bitmap = bmp,
                            bubbles = overlayBubbles.value,
                            readingDirection = readingDirection,
                            onDismiss = { dismissOverlayAndReleaseBitmap() }
                        )
                    }
                }
            }
        }

        overlayOwner = owner
        overlayView = view
        windowManager.addView(view, params)
    }

    private fun dismissOverlayAndReleaseBitmap() {
        overlayView?.let { view ->
            if (view.isAttachedToWindow) windowManager.removeView(view)
        }
        overlayView = null
        overlayOwner?.onDestroy()
        overlayOwner = null

        // Clear Compose state before recycling so the UI never draws a recycled bitmap
        overlayBitmapState.value = null
        overlayBubbles.value = emptyList()
        activeBitmap?.let { if (!it.isRecycled) it.recycle() }
        activeBitmap = null

        bubbleView?.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        dismissOverlayAndReleaseBitmap()
        bubbleView?.let { view ->
            if (view.isAttachedToWindow) windowManager.removeView(view)
        }
        bubbleView = null
        bubbleOwner?.onDestroy()
        bubbleOwner = null

        captureManager.release()
        bubbleDetector.close()
        serviceScope.cancel()
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MangaLens Overlay",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the floating speech-bubble zoom icon active above Chrome."
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "com.mangalens.app.START"
        const val ACTION_STOP = "com.mangalens.app.STOP"
        const val ACTION_SET_DIRECTION = "com.mangalens.app.SET_DIRECTION"

        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_DIRECTION = "direction"

        private const val CHANNEL_ID = "mangalens_overlay"
        private const val NOTIFICATION_ID = 404

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
