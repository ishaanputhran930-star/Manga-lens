package com.mangalens.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.mangalens.app.model.ReadingDirection
import com.mangalens.app.service.FloatingOverlayService
import com.mangalens.app.ui.SetupScreen
import com.mangalens.app.ui.theme.MangaLensTheme

class MainActivity : ComponentActivity() {

    private var hasOverlayPermission by mutableStateOf(false)
    private var hasCapturePermission by mutableStateOf(false)
    private var readingDirection by mutableStateOf(ReadingDirection.RTL)

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            hasCapturePermission = true
            startOverlayService(result.resultCode, result.data!!)
        } else {
            hasCapturePermission = false
        }
    }

    private val notificationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Service runs cleanly with or without visible badge */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        readingDirection = ReadingDirection.valueOf(
            prefs.getString(KEY_DIRECTION, ReadingDirection.RTL.name) ?: ReadingDirection.RTL.name
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        refreshPermissionState()

        setContent {
            MangaLensTheme {
                SetupScreen(
                    overlayEnabled = hasOverlayPermission,
                    captureEnabled = hasCapturePermission,
                    readingDirection = readingDirection,
                    onToggleOverlay = { requestOverlayPermission() },
                    onToggleCapture = { enable ->
                        if (enable) {
                            requestScreenCapture()
                        } else {
                            stopOverlayService()
                        }
                    },
                    onChangeDirection = { next ->
                        readingDirection = next
                        prefs.edit().putString(KEY_DIRECTION, next.name).apply()
                        if (FloatingOverlayService.isRunning) {
                            val update = Intent(this, FloatingOverlayService::class.java).apply {
                                action = FloatingOverlayService.ACTION_SET_DIRECTION
                                putExtra(FloatingOverlayService.EXTRA_DIRECTION, next.name)
                            }
                            startService(update)
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
    }

    private fun refreshPermissionState() {
        hasOverlayPermission = Settings.canDrawOverlays(this)
        hasCapturePermission = FloatingOverlayService.isRunning
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun requestScreenCapture() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun startOverlayService(resultCode: Int, data: Intent) {
        val serviceIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_START
            putExtra(FloatingOverlayService.EXTRA_RESULT_CODE, resultCode)
            putExtra(FloatingOverlayService.EXTRA_RESULT_DATA, data)
            putExtra(FloatingOverlayService.EXTRA_DIRECTION, readingDirection.name)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        // Return user straight to their previous app (e.g. Chrome)
        moveTaskToBack(true)
    }

    private fun stopOverlayService() {
        val stopIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_STOP
        }
        startService(stopIntent)
        hasCapturePermission = false
    }

    companion object {
        private const val PREFS_NAME = "mangalens_prefs"
        private const val KEY_DIRECTION = "reading_direction"
    }
}
