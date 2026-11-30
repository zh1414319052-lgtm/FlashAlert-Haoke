package fr.jnda.android.flashalert.impl

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.FlashAlert
import fr.jnda.android.flashalert.tools.AlertHistoryStore
import fr.jnda.android.flashalert.tools.DeviceController
import fr.jnda.android.flashalert.tools.FlashLog as Log
import fr.jnda.android.flashalert.tools.FlashStopController
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider
import java.util.concurrent.atomic.AtomicBoolean

class CameraAccess(private val mContext: Context) {
    companion object {
        private val isFlashlightOn = AtomicBoolean(false)
        private val isManualTorchActive = AtomicBoolean(false)
        private val isSosActive = AtomicBoolean(false)
        private val shouldStroboscopeStop = AtomicBoolean(false)
        private val isStroboscopeRunning = AtomicBoolean(false)
        private val shouldEnableFlashlight = AtomicBoolean(false)
        private var currentTemplate = default
        private var currentBrightness = 1
        private var currentFlashCount = 0
        private var index = 0
        private var stroboscopeThread: Thread? = null

        fun isCameraStroboscopeRunning(): Boolean = isStroboscopeRunning.get()

        fun isManualTorchOn(): Boolean = isManualTorchActive.get()

        fun isSosRunning(): Boolean = isSosActive.get()

        fun isAnyAlertRunning(): Boolean =
            FlashAlert.isRunning || isStroboscopeRunning.get() || ScreenFlashController.isScreenFlashing()

        fun isInfiniteFlashRunning(): Boolean =
            (isStroboscopeRunning.get() && currentFlashCount == 0 && !isSosActive.get()) ||
                ScreenFlashController.isInfiniteFlashRunning()

        fun stopInfiniteFlashIfRunning(context: Context, ignoreGracePeriod: Boolean = false): Boolean {
            if (!isInfiniteFlashRunning()) {
                return false
            }
            if (!ignoreGracePeriod && SystemClock.elapsedRealtime() - infiniteStartTimestamp() < UNLOCK_GRACE_MS) {
                return false
            }
            FlashAlert.isRunning = false
            CameraAccess(context.applicationContext ?: context).stopStroboscope()
            return true
        }

        private fun infiniteStartTimestamp(): Long {
            val screenStart = ScreenFlashController.infiniteFlashStartedAt()
            return if (isStroboscopeRunning.get()) maxOf(infiniteFlashStartedAt, screenStart)
            else screenStart
        }

        @Volatile
        private var infiniteFlashStartedAt = 0L
        private const val UNLOCK_GRACE_MS = 1000L

        private var cachedCameraId: String? = null
        private var cachedMaxStrength: Int? = null
        private var cachedIsTorchAvailable: Boolean? = null
    }

    private val camManager = mContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private fun resolveFlashCameraId(): String? {
        cachedCameraId?.let { return it }
        return try {
            val id = camManager.cameraIdList.firstOrNull { candidateId ->
                try {
                    camManager.getCameraCharacteristics(candidateId)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } catch (_: Exception) {
                    false
                }
            } ?: camManager.cameraIdList.firstOrNull()
            if (id != null) cachedCameraId = id
            id
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveMaxStrength(cameraId: String): Int {
        cachedMaxStrength?.let { return it }
        val max = try {
            val chars = camManager.getCameraCharacteristics(cameraId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            } else {
                1
            }
        } catch (_: Exception) {
            1
        }
        cachedMaxStrength = max
        return max
    }

    fun setManualTorch(enabled: Boolean, strengthLevel: Int = 1): Boolean {
        val cameraId = resolveFlashCameraId() ?: return false
        return try {
            if (enabled) {
                if (isStroboscopeRunning.get()) {
                    stopStroboscope()
                }
                val maxStrength = resolveMaxStrength(cameraId)
                val safeStrength = strengthLevel.coerceIn(1, maxStrength)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrength > 1) {
                    camManager.turnOnTorchWithStrengthLevel(cameraId, safeStrength)
                } else {
                    camManager.setTorchMode(cameraId, true)
                }
                isManualTorchActive.set(true)
                isFlashlightOn.set(true)
                AlertHistoryStore.record(
                    context = mContext,
                    eventType = AlertHistoryStore.EVENT_TORCH,
                    source = AlertHistoryStore.EVENT_TORCH,
                    triggered = true,
                    reasonCode = AlertHistoryStore.REASON_TORCH_ON
                )
            } else {
                isManualTorchActive.set(false)
                isSosActive.set(false)
                if (isStroboscopeRunning.get()) {
                    stopStroboscope()
                }
                camManager.setTorchMode(cameraId, false)
                isFlashlightOn.set(false)
            }
            true
        } catch (e: Exception) {
            Log.e("CameraAccess", "Failed to toggle manual torch", e)
            isManualTorchActive.set(false)
            false
        }
    }

    fun startSosEmergency(strengthLevel: Int = 1): Boolean {
        isManualTorchActive.set(false)
        isSosActive.set(true)
        AlertHistoryStore.record(
            context = mContext,
            eventType = AlertHistoryStore.EVENT_SOS,
            source = AlertHistoryStore.EVENT_SOS,
            triggered = true,
            reasonCode = AlertHistoryStore.REASON_SOS_ON
        )
        val started = startCameraOnlyStroboscope(
            templates = TemplateProvider.SOS_PATTERN,
            brightness = strengthLevel,
            flashCount = 0,
            eventType = "sos",
            sourceLabel = "SOS"
        )
        if (!started) {
            isSosActive.set(false)
        }
        return started
    }

    fun stopManualTorch() {
        isManualTorchActive.set(false)
        isSosActive.set(false)
        stopStroboscope()
        try {
            resolveFlashCameraId()?.let { camManager.setTorchMode(it, false) }
        } catch (_: Exception) {}
        isFlashlightOn.set(false)
    }

    fun stopStroboscope() {
        shouldStroboscopeStop.set(true)
        stroboscopeThread?.interrupt()
        isStroboscopeRunning.set(false)
        isSosActive.set(false)
        FlashAlert.isRunning = false
        FlashStopController.stopMonitoring()
        ScreenFlashController.stopScreenFlash(mContext)
        fr.jnda.android.flashalert.tools.AlertNotifier.cancelAlertNotification(mContext)
    }

    fun toggleStroboscope(
        templates: Array<Long> = default,
        brightness: Int = 1,
        flashCount: Int = 0,
        eventType: String = "apps",
        sourceLabel: String? = null,
        colorOverride: Int? = null
    ): Boolean {
        if (templates.none { it > 0L }) {
            return false
        }

        isManualTorchActive.set(false)
        isSosActive.set(false)
        currentTemplate = templates
        currentBrightness = brightness
        currentFlashCount = flashCount
        if (flashCount == 0) {
            infiniteFlashStartedAt = SystemClock.elapsedRealtime()
        }

        val prefs = PreferenceManager.getDefaultSharedPreferences(mContext)
        val configuredMode = prefs.getString("pref_screen_flash_mode", ScreenFlashController.MODE_CAMERA_ONLY)
        val isFaceDown = if (configuredMode == ScreenFlashController.MODE_AUTO_FLIP) {
            DeviceController.sampleIsFaceDown(mContext)
        } else {
            null
        }
        val (useCamera, useScreen) = ScreenFlashController.resolveOutputTargets(mContext, isFaceDown)

        val screenStarted = if (useScreen) {
            ScreenFlashController.triggerScreenFlash(
                mContext,
                templates.toLongArray(),
                flashCount,
                eventType,
                colorOverride
            )
        } else {
            false
        }

        if (!useCamera) {
            if (screenStarted) {
                FlashStopController.startMonitoring(mContext)
                fr.jnda.android.flashalert.tools.AlertNotifier.notifyAlertActive(mContext, eventType, sourceLabel)
            }
            return screenStarted
        }

        val cameraStarted = startCameraOnlyStroboscope(templates, brightness, flashCount, eventType, sourceLabel)
        if (cameraStarted || screenStarted) {
            FlashStopController.startMonitoring(mContext)
        }
        if (!cameraStarted && screenStarted) {
            fr.jnda.android.flashalert.tools.AlertNotifier.notifyAlertActive(mContext, eventType, sourceLabel)
        }
        return cameraStarted || screenStarted
    }

    private fun startCameraOnlyStroboscope(
        templates: Array<Long>,
        brightness: Int,
        flashCount: Int,
        eventType: String,
        sourceLabel: String?
    ): Boolean {
        currentTemplate = templates
        currentBrightness = brightness
        currentFlashCount = flashCount
        if (flashCount == 0) {
            infiniteFlashStartedAt = SystemClock.elapsedRealtime()
        }

        if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
            Log.d("FlashAlertDebug", "toggleStroboscope: count=$flashCount, brightness=$brightness, pattern=${templates.joinToString(",")}")
        }
        return try {
            if (isStroboscopeRunning.get()) {
                shouldStroboscopeStop.set(true)
                stroboscopeThread?.interrupt()
                try {
                    stroboscopeThread?.join(100)
                } catch (_: Exception) {}
            } else {
                disableFlashlight()
            }

            shouldStroboscopeStop.set(false)
            isStroboscopeRunning.set(false)

            fr.jnda.android.flashalert.tools.AlertNotifier.notifyAlertActive(mContext, eventType, sourceLabel)

            val t = Thread(stroboscope, "FlashAlert-Stroboscope")
            stroboscopeThread = t
            t.start()
            true
        } catch (e: CameraAccessException) {
            false
        }
    }

    private val stroboscope = Runnable {
        if (isStroboscopeRunning.get()) {
            return@Runnable
        }

        shouldStroboscopeStop.set(false)
        isStroboscopeRunning.set(true)

        val pm = mContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlashAlert:Stroboscope")
        wakeLock.acquire(5 * 60 * 1000L)

        try {
            val cameraId = resolveFlashCameraId() ?: "0"

            val isTorchAvailable = cachedIsTorchAvailable ?: run {
                val chars = camManager.getCameraCharacteristics(cameraId)
                val available = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                cachedIsTorchAvailable = available
                available
            }

            if (isTorchAvailable) {
                index = 0
                val maxStrength = resolveMaxStrength(cameraId)
                val strengthLevel = currentBrightness.coerceIn(1, maxStrength)

                var cyclesPerformed = 0
                try {
                    while (!shouldStroboscopeStop.get()) {
                        if (currentFlashCount > 0 && cyclesPerformed >= currentFlashCount) {
                            break
                        }

                        for (i in currentTemplate.indices) {
                            if (shouldStroboscopeStop.get()) break

                            val duration = currentTemplate.getTemplateInterval(i)
                            if (duration <= 0) continue

                            val isOn = i % 2 == 0
                            if (isOn) {
                                if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                                    Log.d("FlashAlertDebug", "Step $i: ON for ${duration}ms")
                                }

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrength > 1) {
                                    camManager.turnOnTorchWithStrengthLevel(cameraId, strengthLevel)
                                } else {
                                    camManager.setTorchMode(cameraId, true)
                                }
                            } else {
                                if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                                    Log.d("FlashAlertDebug", "Step $i: OFF for ${duration}ms")
                                }
                                camManager.setTorchMode(cameraId, false)
                            }

                            Thread.sleep(duration)
                        }

                        camManager.setTorchMode(cameraId, false)

                        cyclesPerformed++
                        if (currentFlashCount > 0 && cyclesPerformed >= currentFlashCount) {
                            break
                        }
                    }
                } finally {
                    if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                        Log.d("FlashAlertDebug", "Stroboscope sequence finished. Total cycles performed: $cyclesPerformed")
                    }
                }
            }
        } catch (_: InterruptedException) {
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            if (Thread.currentThread() == stroboscopeThread) {
                isStroboscopeRunning.set(false)
                isSosActive.set(false)
                shouldStroboscopeStop.set(false)
                if (!ScreenFlashController.isScreenFlashing()) {
                    FlashAlert.isRunning = false
                    FlashStopController.stopMonitoring()
                    fr.jnda.android.flashalert.tools.AlertNotifier.cancelAlertNotification(mContext)
                }
            }

            try {
                val cameraId = cachedCameraId ?: camManager.cameraIdList.firstOrNull()
                if (cameraId != null && !isManualTorchActive.get()) {
                    camManager.setTorchMode(cameraId, false)
                }
            } catch (_: Exception) {
                // Ignore
            }

            if (shouldEnableFlashlight.get()) {
                enableFlashlight()
                shouldEnableFlashlight.set(false)
            }
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    private fun Array<Long>.getTemplateInterval(idx: Int): Long {
        return if (idx < size) this[idx] else 0L
    }

    private fun stateChanged(isEnabled: Boolean) {
        isFlashlightOn.set(isEnabled)
    }

    private fun disableFlashlight() {
        if (isStroboscopeRunning.get()) {
            return
        }
        camManager.cameraIdList.forEach {
            val camChars = camManager.getCameraCharacteristics(it)
            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (isTorchAvailable) {
                try {
                    camManager.setTorchMode(it, false)
                } catch (_: Exception) {}
            }
        }
        stateChanged(false)
    }

    private fun enableFlashlight() {
        shouldStroboscopeStop.set(true)
        if (isStroboscopeRunning.get()) {
            shouldEnableFlashlight.set(true)
            return
        }
        camManager.cameraIdList.forEach {
            val camChars = camManager.getCameraCharacteristics(it)
            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (isTorchAvailable) {
                try {
                    camManager.setTorchMode(it, true)
                } catch (_: Exception) {}
            }
        }

        val mainRunnable = Runnable { stateChanged(true) }
        Handler(mContext.mainLooper).post(mainRunnable)
    }
}
