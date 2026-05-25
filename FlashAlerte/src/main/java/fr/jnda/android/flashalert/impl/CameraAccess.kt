package fr.jnda.android.flashalert.impl

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.util.Log
import fr.jnda.android.flashalert.FlashAlert

class CameraAccess(private val mContext: Context) {
    companion object {
        private var isFlashlightOn = false
        private var shouldStroboscopeStop = false
        private var isStroboscopeRunning = false
        private var shouldEnableFlashlight = false
        private var currentTemplate = default
        private var currentBrightness = 1
        private var currentFlashCount = 0
        private var index = 0
        private var stroboscopeThread: Thread? = null

        private var cachedCameraId: String? = null
        private var cachedMaxStrength: Int? = null
        private var cachedIsTorchAvailable: Boolean? = null
    }

    private val camManager = mContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun stopStroboscope(){
        shouldStroboscopeStop = true
        stroboscopeThread?.interrupt()
    }

    fun toggleStroboscope(templates: Array<Long> = default, brightness: Int = 1, flashCount: Int = 0): Boolean {
        currentTemplate = templates
        currentBrightness = brightness
        currentFlashCount = flashCount
        
        if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
            Log.d("FlashAlertDebug", "toggleStroboscope: count=$flashCount, brightness=$brightness, pattern=${templates.joinToString(",")}")
        }
        return try {
            if (isStroboscopeRunning) {
                shouldStroboscopeStop = true
                stroboscopeThread?.interrupt()
                try {
                    stroboscopeThread?.join(100)
                } catch (e: Exception) {}
            } else {
                disableFlashlight()
            }

            shouldStroboscopeStop = false
            isStroboscopeRunning = false

            val t = Thread(stroboscope)
            stroboscopeThread = t
            t.start()
            true
        } catch (e: CameraAccessException){
            false
        }
    }

    private val stroboscope = Runnable {
        if (isStroboscopeRunning) {
            return@Runnable
        }

        shouldStroboscopeStop = false
        isStroboscopeRunning = true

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

                var flashesPerformed = 0
                try {
                    while (!shouldStroboscopeStop) {
                        if (currentFlashCount > 0 && flashesPerformed >= currentFlashCount) {
                            break
                        }
                        
                        for (i in currentTemplate.indices) {
                            if (shouldStroboscopeStop) break
                            
                            val duration = currentTemplate.getTemplateInterval(i)
                            if (duration <= 0) continue

                            val isOn = i % 2 == 0
                            if (isOn) {
                                if (currentFlashCount > 0 && flashesPerformed >= currentFlashCount) break
                                
                                if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                                    Log.d("FlashAlertDebug", "Step $i: ON for ${duration}ms (Flash #${flashesPerformed + 1})")
                                }

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrength > 1) {
                                    camManager.turnOnTorchWithStrengthLevel(cameraId, strengthLevel)
                                } else {
                                    camManager.setTorchMode(cameraId, true)
                                }
                            } else {
                                if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                                    Log.d("FlashAlertDebug", "Step $i: OFF for ${duration}ms (Flash #$flashesPerformed)")
                                }
                                camManager.setTorchMode(cameraId, false)
                            }
                            
                            Thread.sleep(duration)
                            
                            if (isOn) {
                                flashesPerformed++
                                if (currentFlashCount > 0 && flashesPerformed >= currentFlashCount) {
                                    camManager.setTorchMode(cameraId, false)
                                    break
                                }
                            }
                        }
                        
                        // Assure que le flash est éteint à la fin de la séquence si le pattern est impair
                        camManager.setTorchMode(cameraId, false)
                        
                        // Si on a un flashCount et qu'on l'a atteint, on arrête
                        if (currentFlashCount > 0 && flashesPerformed >= currentFlashCount) {
                            break
                        }
                    }
                } finally {
                    if (fr.jnda.android.flashalert.BuildConfig.DEBUG) {
                        Log.d("FlashAlertDebug", "Stroboscope sequence finished. Total flashes performed: $flashesPerformed")
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } catch (e: InterruptedException) {
            // Graceful stop
        } finally {
            if (Thread.currentThread() == stroboscopeThread) {
                isStroboscopeRunning = false
                shouldStroboscopeStop = false
                FlashAlert.isRunning = false
            }
            
            try {
                val cameraId = cachedCameraId ?: camManager.cameraIdList.firstOrNull()
                if (cameraId != null) {
                    camManager.setTorchMode(cameraId, false)
                }
            } catch (ex: Exception) {
                // Ignore
            }

            if (shouldEnableFlashlight) {
                enableFlashlight()
                shouldEnableFlashlight = false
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
        isFlashlightOn = isEnabled
    }

    private fun disableFlashlight() {
        if (isStroboscopeRunning) {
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
        shouldStroboscopeStop = true
        if (isStroboscopeRunning) {
            shouldEnableFlashlight = true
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