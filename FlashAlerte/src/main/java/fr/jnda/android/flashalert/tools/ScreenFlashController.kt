package fr.jnda.android.flashalert.tools

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.tools.FlashLog as Log
import java.util.concurrent.atomic.AtomicBoolean

object ScreenFlashController {

    private const val TAG = "ScreenFlashController"

    const val MODE_CAMERA_ONLY = "camera"
    const val MODE_SCREEN_ONLY = "screen"
    const val MODE_BOTH = "both"

    const val COLOR_CALLS_DEFAULT = "#4CAF50" // Green
    const val COLOR_SMS_DEFAULT = "#00E5FF"   // Cyan
    const val COLOR_APPS_DEFAULT = "#FFD600"  // Yellow
    const val COLOR_WHITE = "#FFFFFF"

    private val isFlashing = AtomicBoolean(false)
    @Volatile
    private var currentFlashCount = 0
    @Volatile
    private var infiniteFlashStartedAt = 0L
    private var overlayView: View? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun shouldFlashScreen(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString("pref_screen_flash_mode", null)

        val cameraAvailable = try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            cameraManager.cameraIdList.any { id ->
                cameraManager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            true
        }

        if (!cameraAvailable) return true

        return mode == MODE_SCREEN_ONLY || mode == MODE_BOTH
    }

    fun shouldFlashCamera(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString("pref_screen_flash_mode", MODE_CAMERA_ONLY)
        return mode == MODE_CAMERA_ONLY || mode == MODE_BOTH
    }

    fun getEventColor(context: Context, eventType: String): Int {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val colorHex = when (eventType) {
            "call" -> prefs.getString("pref_screen_flash_color_calls", COLOR_CALLS_DEFAULT)
            "sms" -> prefs.getString("pref_screen_flash_color_sms", COLOR_SMS_DEFAULT)
            else -> prefs.getString("pref_screen_flash_color_apps", COLOR_APPS_DEFAULT)
        } ?: COLOR_WHITE

        return try {
            Color.parseColor(colorHex)
        } catch (e: Exception) {
            Color.WHITE
        }
    }

    fun triggerScreenFlash(
        context: Context,
        pattern: LongArray,
        flashCount: Int,
        eventType: String = "apps"
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.d(TAG, "Cannot trigger screen flash: SYSTEM_ALERT_WINDOW permission not granted")
            return
        }

        currentFlashCount = flashCount
        if (flashCount == 0) {
            infiniteFlashStartedAt = android.os.SystemClock.elapsedRealtime()
        }

        if (!isFlashing.compareAndSet(false, true)) {
            Log.d(TAG, "Screen flash already in progress, skipping")
            return
        }

        val color = getEventColor(context, eventType)
        mainHandler.post {
            showOverlayAndPulse(context, pattern, flashCount, color)
        }
    }

    private fun showOverlayAndPulse(
        context: Context,
        pattern: LongArray,
        flashCount: Int,
        color: Int
    ) {
        try {
            val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            }

            val borderWidth = (10 * context.resources.displayMetrics.density).toInt()
            val cornerRadius = (16 * context.resources.displayMetrics.density)
            val borderDrawable = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(Color.TRANSPARENT)
                setStroke(borderWidth, color)
                setCornerRadius(cornerRadius)
            }

            val view = View(context).apply {
                background = borderDrawable
                alpha = 0f
            }
            overlayView = view
            windowManager.addView(view, params)

            Thread {
                try {
                    var cyclesPerformed = 0
                    while (isFlashing.get()) {
                        if (flashCount > 0 && cyclesPerformed >= flashCount) {
                            break
                        }

                        for (i in pattern.indices) {
                            if (!isFlashing.get()) break
                            val delayMs = pattern[i]
                            val isVisible = (i % 2 == 0) // even index is flash ON, odd is flash OFF
                            mainHandler.post {
                                overlayView?.alpha = if (isVisible) 0.9f else 0f
                            }
                            if (delayMs > 0) {
                                Thread.sleep(delayMs)
                            }
                        }

                        cyclesPerformed++
                        if (flashCount > 0 && cyclesPerformed >= flashCount) {
                            break
                        }
                    }
                } catch (e: InterruptedException) {
                    // Interrupted
                } finally {
                    mainHandler.post {
                        stopScreenFlash(context)
                    }
                }
            }.start()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing screen flash overlay", e)
            isFlashing.set(false)
        }
    }

    /**
     * Indique si un clignotement d'écran "infini" (flashCount == 0) est actuellement en cours.
     */
    fun isInfiniteFlashRunning(): Boolean = isFlashing.get() && currentFlashCount == 0

    /**
     * Instant ([android.os.SystemClock.elapsedRealtime]) du démarrage du dernier
     * clignotement d'écran infini. 0 si aucun clignotement infini d'écran n'a été lancé.
     */
    fun infiniteFlashStartedAt(): Long = infiniteFlashStartedAt

    fun stopScreenFlash(context: Context) {
        isFlashing.set(false)
        mainHandler.post {
            overlayView?.let { view ->
                try {
                    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    windowManager.removeViewImmediate(view)
                } catch (e: Exception) {
                    Log.e(TAG, "Error removing screen flash overlay", e)
                }
                overlayView = null
            }
            AlertNotifier.cancelAlertNotification(context)
        }
    }
}
