package fr.jnda.android.flashalert.impl

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.util.Log

class CameraAccess(private val mContext: Context) {
    companion object {
        private var isFlashlightOn = false
        private var shouldStroboscopeStop = false
        private var isStroboscopeRunning = false
        private var shouldEnableFlashlight = false
        private var currentTemplate = default
        private var currentBrightness = 1
        private var index = 0
    }

    private val camManager = mContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun stopStroboscope(){
        shouldStroboscopeStop = true
    }

    fun toggleStroboscope(templates: Array<Long> = default, brightness: Int = 1): Boolean {
        currentTemplate = templates
        currentBrightness = brightness
        return try {
            if (!isStroboscopeRunning) {
                disableFlashlight()
            }

            if (isStroboscopeRunning) {
                stopStroboscope()
            } else {
                Thread(stroboscope).start()
            }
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

        try {
            val cameraId = camManager.cameraIdList[0]
            val camChars = camManager.getCameraCharacteristics(cameraId)
            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

            if (isTorchAvailable) {
                index = 0
                val maxStrength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    camChars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                } else {
                    1
                }
                
                // Cap brightness to device maximum
                val strengthLevel = if (currentBrightness > maxStrength) maxStrength else currentBrightness

                while (!shouldStroboscopeStop) {
                    try {
                        // ON duration
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrength > 1) {
                            camManager.turnOnTorchWithStrengthLevel(cameraId, strengthLevel)
                        } else {
                            camManager.setTorchMode(cameraId, true)
                        }
                        Thread.sleep(currentTemplate.getTemplateInterval())

                        // OFF duration
                        camManager.setTorchMode(cameraId, false)
                        Thread.sleep(currentTemplate.getTemplateInterval())
                    } catch (e: Exception) {
                        e.printStackTrace()
                        shouldStroboscopeStop = true
                    }
                }
                isStroboscopeRunning = false
            }
        } catch (e: CameraAccessException) {
            e.printStackTrace()
        }

        isStroboscopeRunning = false
        shouldStroboscopeStop = false
        if (shouldEnableFlashlight) {
            enableFlashlight()
            shouldEnableFlashlight = false
        }
    }

    private fun Array<Long>.getTemplateInterval(): Long {
        if (size <= index) {
            index = 0
        }
        val value = this[index]
        index++
        return value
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