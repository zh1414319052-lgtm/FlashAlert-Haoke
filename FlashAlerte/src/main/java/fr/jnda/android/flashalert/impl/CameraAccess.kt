package fr.jnda.android.flashalert.impl

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import fr.jnda.android.flashalert.tools.FlashLog as Log
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.FlashAlert

class CameraAccess(private val mContext: Context) {
    companion object {
        private val isFlashlightOn = AtomicBoolean(false)
        private val shouldStroboscopeStop = AtomicBoolean(false)
        private val isStroboscopeRunning = AtomicBoolean(false)
        private val shouldEnableFlashlight = AtomicBoolean(false)
        private var currentTemplate = default
        private var currentBrightness = 1
        private var currentFlashCount = 0
        private var index = 0
        private var stroboscopeThread: Thread? = null

        /**
         * Vrai si le flash (caméra et/ou écran) clignote actuellement en mode "infini"
         * (nombre de flashs == 0).
         */
        fun isInfiniteFlashRunning(): Boolean =
            (isStroboscopeRunning.get() && currentFlashCount == 0) ||
                ScreenFlashController.isInfiniteFlashRunning()

        /**
         * Arrête le clignotement uniquement s'il est en mode "infini".
         * Un clignotement à nombre de flashs fini n'est pas interrompu.
         *
         * @param ignoreGracePeriod si true, ignore la période de grâce de 1s (ex. swipe explicite de notification).
         * @return true si un clignotement infini a été arrêté.
         */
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

        /**
         * Instant (elapsedRealtime) du démarrage du dernier clignotement infini.
         * Sert à ignorer un ACTION_USER_PRESENT provoqué par l'allumage de l'écran
         * par l'alerte elle-même (FLAG_TURN_SCREEN_ON, API < 27, appareils sans verrouillage).
         */
        @Volatile
        private var infiniteFlashStartedAt = 0L
        private const val UNLOCK_GRACE_MS = 1000L

        private var cachedCameraId: String? = null
        private var cachedMaxStrength: Int? = null
        private var cachedIsTorchAvailable: Boolean? = null
    }

    private val camManager = mContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun stopStroboscope(){
        shouldStroboscopeStop.set(true)
        stroboscopeThread?.interrupt()
        ScreenFlashController.stopScreenFlash(mContext)
        fr.jnda.android.flashalert.tools.AlertNotifier.cancelAlertNotification(mContext)
    }

    fun toggleStroboscope(
        templates: Array<Long> = default,
        brightness: Int = 1,
        flashCount: Int = 0,
        eventType: String = "apps",
        sourceLabel: String? = null
    ): Boolean {
        currentTemplate = templates
        currentBrightness = brightness
        currentFlashCount = flashCount
        if (flashCount == 0) {
            infiniteFlashStartedAt = SystemClock.elapsedRealtime()
        }

        fr.jnda.android.flashalert.tools.AlertNotifier.notifyAlertActive(mContext, eventType, sourceLabel)

        if (ScreenFlashController.shouldFlashScreen(mContext)) {
            ScreenFlashController.triggerScreenFlash(
                mContext,
                templates.toLongArray(),
                flashCount,
                eventType
            )
        }

        if (!ScreenFlashController.shouldFlashCamera(mContext)) {
            return true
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
                } catch (e: Exception) {}
            } else {
                disableFlashlight()
            }

            shouldStroboscopeStop.set(false)
            isStroboscopeRunning.set(false)

            val t = Thread(stroboscope, "FlashAlert-Stroboscope")
            stroboscopeThread = t
            t.start()
            true
        } catch (e: CameraAccessException){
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
        wakeLock.acquire(5 * 60 * 1000L /* 5 minutes max */)

        try {
            val cameraId = cachedCameraId ?: run {
                val id = camManager.cameraIdList.firstOrNull() ?: "0"
                cachedCameraId = id
                id
            }
            
            val isTorchAvailable = cachedIsTorchAvailable ?: run {
                val chars = camManager.getCameraCharacteristics(cameraId)
                val available = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                cachedIsTorchAvailable = available
                available
            }

            if (isTorchAvailable) {
                index = 0
                val maxStrength = cachedMaxStrength ?: run {
                    val chars = camManager.getCameraCharacteristics(cameraId)
                    val max = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    } else {
                        1
                    }
                    cachedMaxStrength = max
                    max
                }
                
                val strengthLevel = if (currentBrightness > maxStrength) maxStrength else currentBrightness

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
        } catch (e: InterruptedException) {
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            if (Thread.currentThread() == stroboscopeThread) {
                isStroboscopeRunning.set(false)
                shouldStroboscopeStop.set(false)
                FlashAlert.isRunning = false
                fr.jnda.android.flashalert.tools.AlertNotifier.cancelAlertNotification(mContext)
            }
            
            try {
                val cameraId = cachedCameraId ?: camManager.cameraIdList.firstOrNull()
                if (cameraId != null) {
                    camManager.setTorchMode(cameraId, false)
                }
            } catch (ex: Exception) {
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
                } catch (e: Exception) {
                    // Ignore
                }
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
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }

        val mainRunnable = Runnable { stateChanged(true) }
        Handler(mContext.mainLooper).post(mainRunnable)
    }
}