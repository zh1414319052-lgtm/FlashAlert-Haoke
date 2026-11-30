package fr.jnda.android.flashalert.tools

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.tools.FlashLog as Log
import java.util.concurrent.atomic.AtomicBoolean

object ScreenFlashController {

    private const val TAG = "ScreenFlashController"

    const val MODE_CAMERA_ONLY = "camera"
    const val MODE_SCREEN_ONLY = "screen"
    const val MODE_BOTH = "both"
    const val MODE_AUTO_FLIP = "auto_flip"

    const val COLOR_CALLS_DEFAULT = "#4CAF50" // Green
    const val COLOR_SMS_DEFAULT = "#00E5FF"   // Cyan
    const val COLOR_APPS_DEFAULT = "#FFD600"  // Yellow
    const val COLOR_WHITE = "#FFFFFF"
    private const val APP_COLOR_KEY_PREFIX = "app_screen_color_"

    val PRESET_COLOR_HEXES = arrayOf(
        "#FFFFFF",
        "#FFD600",
        "#FF1744",
        "#4CAF50",
        "#2979FF",
        "#00E5FF",
        "#E040FB"
    )

    private val isFlashing = AtomicBoolean(false)
    @Volatile
    private var currentFlashCount = 0
    @Volatile
    private var infiniteFlashStartedAt = 0L
    @Volatile
    private var screenFlashThread: Thread? = null
    private var overlayView: View? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isScreenFlashing(): Boolean = isFlashing.get()

    fun hasCameraFlashHardware(context: Context): Boolean {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraManager.cameraIdList.any { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            true
        }
    }

    fun shouldFlashScreen(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString("pref_screen_flash_mode", null)
        if (!hasCameraFlashHardware(context)) return true
        return mode == MODE_SCREEN_ONLY || mode == MODE_BOTH || mode == MODE_AUTO_FLIP
    }

    fun shouldFlashCamera(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString("pref_screen_flash_mode", MODE_CAMERA_ONLY)
        return mode == MODE_CAMERA_ONLY || mode == MODE_BOTH || mode == MODE_AUTO_FLIP
    }

    /**
     * Resolves (flashCamera, flashScreen) taking MODE_AUTO_FLIP orientation into account.
     * In auto_flip mode: face down -> rear camera LED; face up -> screen edge glow (with safe
     * fallback to camera LED if overlay permission is not granted).
     */
    fun resolveOutputTargets(context: Context, isFaceDown: Boolean? = null): Pair<Boolean, Boolean> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString("pref_screen_flash_mode", MODE_CAMERA_ONLY) ?: MODE_CAMERA_ONLY
        val hasCamera = hasCameraFlashHardware(context)
        val canDrawOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        return when (mode) {
            MODE_SCREEN_ONLY -> Pair(false, true)
            MODE_BOTH -> Pair(hasCamera, true)
            MODE_AUTO_FLIP -> {
                if (!hasCamera) {
                    Pair(false, true)
                } else if (isFaceDown == true) {
                    Pair(true, false)
                } else {
                    if (canDrawOverlay) Pair(false, true) else Pair(true, false)
                }
            }
            else -> Pair(hasCamera, !hasCamera)
        }
    }

    fun getAppCustomColorHex(context: Context, packageId: String): String? {
        if (packageId.isBlank()) return null
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getString("$APP_COLOR_KEY_PREFIX$packageId", null)?.takeIf { it.isNotBlank() }
    }

    fun setAppCustomColorHex(context: Context, packageId: String, hex: String?) {
        if (packageId.isBlank()) return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit {
            if (hex.isNullOrBlank()) {
                remove("$APP_COLOR_KEY_PREFIX$packageId")
            } else {
                putString("$APP_COLOR_KEY_PREFIX$packageId", hex)
            }
        }
    }

    fun getAppCustomColorInt(context: Context, packageId: String): Int? {
        val hex = getAppCustomColorHex(context, packageId) ?: return null
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            null
        }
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
        eventType: String = "apps",
        colorOverride: Int? = null
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.d(TAG, "Cannot trigger screen flash: SYSTEM_ALERT_WINDOW permission not granted")
            return false
        }

        if (pattern.none { it > 0L }) {
            Log.d(TAG, "Cannot trigger screen flash: pattern has no positive duration")
            return false
        }

        if (!isFlashing.compareAndSet(false, true)) {
            Log.d(TAG, "Screen flash already in progress, skipping")
            return false
        }

        currentFlashCount = flashCount
        if (flashCount == 0) {
            infiniteFlashStartedAt = android.os.SystemClock.elapsedRealtime()
        }

        val appContext = context.applicationContext ?: context
        val color = colorOverride ?: getEventColor(appContext, eventType)
        mainHandler.post {
            showOverlayAndPulse(appContext, pattern, flashCount, color)
        }
        return true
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

            val pulseThread = Thread({
                try {
                    var cyclesPerformed = 0
                    while (isFlashing.get()) {
                        if (flashCount > 0 && cyclesPerformed >= flashCount) {
                            break
                        }

                        for (i in pattern.indices) {
                            if (!isFlashing.get()) break
                            val delayMs = pattern[i]
                            if (delayMs <= 0L) continue
                            val isVisible = (i % 2 == 0)
                            mainHandler.post {
                                overlayView?.alpha = if (isVisible) 0.9f else 0f
                            }
                            Thread.sleep(delayMs)
                        }

                        cyclesPerformed++
                        if (flashCount > 0 && cyclesPerformed >= flashCount) {
                            break
                        }
                    }
                } catch (e: InterruptedException) {
                    // Interrupted
                } finally {
                    if (Thread.currentThread() == screenFlashThread) {
                        screenFlashThread = null
                    }
                    stopScreenFlash(context)
                }
            }, "FlashAlert-ScreenFlash")
            screenFlashThread = pulseThread
            pulseThread.start()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing screen flash overlay", e)
            isFlashing.set(false)
            if (!fr.jnda.android.flashalert.impl.CameraAccess.isCameraStroboscopeRunning()) {
                fr.jnda.android.flashalert.FlashAlert.isRunning = false
                FlashStopController.stopMonitoring()
                AlertNotifier.cancelAlertNotification(context)
            }
        }
    }

    fun isInfiniteFlashRunning(): Boolean = isFlashing.get() && currentFlashCount == 0

    fun infiniteFlashStartedAt(): Long = infiniteFlashStartedAt

    fun stopScreenFlash(context: Context) {
        isFlashing.set(false)
        screenFlashThread?.interrupt()
        screenFlashThread = null
        if (!fr.jnda.android.flashalert.impl.CameraAccess.isCameraStroboscopeRunning()) {
            fr.jnda.android.flashalert.FlashAlert.isRunning = false
            FlashStopController.stopMonitoring()
        }
        val appContext = context.applicationContext ?: context
        mainHandler.post {
            overlayView?.let { view ->
                try {
                    val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    windowManager.removeViewImmediate(view)
                } catch (e: Exception) {
                    Log.e(TAG, "Error removing screen flash overlay", e)
                }
                overlayView = null
            }
            if (!fr.jnda.android.flashalert.impl.CameraAccess.isCameraStroboscopeRunning()) {
                AlertNotifier.cancelAlertNotification(appContext)
            }
        }
    }
}
