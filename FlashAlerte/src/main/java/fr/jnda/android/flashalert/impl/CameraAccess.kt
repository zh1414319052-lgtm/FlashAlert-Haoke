package fr.jnda.android.flashalert.impl

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.util.Log


class CameraAccess(private val mContext: Context) {
    companion object {
        var isFlashlightOn = false
        private const val stroboFrequency = 50L
        private var shouldStroboscopeStop = false
        private var isStroboscopeRunning = false
        private var shouldEnableFlashlight = false
    }

    private val camManager = mContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun stopStroboscope(){
        Log.d("CameraAccess", "stopStroboscope: ")
        shouldStroboscopeStop = true
    }

    fun toggleStroboscope(): Boolean {
        if (!isStroboscopeRunning) {
            disableFlashlight()
        }

        if (isStroboscopeRunning) {
            stopStroboscope()
        } else {
            Thread(stroboscope).start()
        }

        return true
    }

    private val stroboscope = Runnable {
        if (isStroboscopeRunning) {
            return@Runnable
        }

        shouldStroboscopeStop = false
        isStroboscopeRunning = true

        Log.d("CameraAccess", "switchFlash: ")
        try {
            val cameraId = camManager.cameraIdList[0]

            val camChars = camManager.getCameraCharacteristics(cameraId)

            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE).toString().toBoolean()
            Log.d("CameraAccess", "isTorchAvailable: $isTorchAvailable")

            if(isTorchAvailable) {

                while (!shouldStroboscopeStop) {
                    try {
                        camManager.setTorchMode(cameraId, true)
                        Thread.sleep(stroboFrequency)
                        camManager.setTorchMode(cameraId, false)
                        Thread.sleep(stroboFrequency)
                    } catch (e: Exception) {
                        shouldStroboscopeStop = true
                    }
                }
                isStroboscopeRunning = false
            }
        } catch (e:CameraAccessException) {
            e.printStackTrace()
        }

        isStroboscopeRunning = false
        shouldStroboscopeStop = false
        if (shouldEnableFlashlight) {
            enableFlashlight()
            shouldEnableFlashlight = false
        }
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
            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE).toString().toBoolean()
            if(isTorchAvailable)
                camManager.setTorchMode(it,false)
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
            val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE).toString().toBoolean()
            if(isTorchAvailable)
                camManager.setTorchMode(it,true)
        }

        val mainRunnable = Runnable { stateChanged(true) }
        Handler(mContext.mainLooper).post(mainRunnable)
    }
}