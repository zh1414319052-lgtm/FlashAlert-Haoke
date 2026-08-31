package fr.jnda.android.flashalert.tools

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import fr.jnda.android.flashalert.tools.FlashLog as Log

object AlertPlayer {

    private const val TAG = "AlertPlayer"

    fun playSound(context: Context, soundUriStr: String?) {
        val soundUri = if (!soundUriStr.isNullOrEmpty()) {
            Uri.parse(soundUriStr)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        soundUri?.let {
            try {
                val ringtone = RingtoneManager.getRingtone(context, it)
                ringtone.play()
            } catch (e: Exception) {
                Log.e(TAG, "Error playing alert sound", e)
            }
        }
    }

    fun vibrate(context: Context, durationMs: Long = 500L) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error triggering vibration", e)
        }
    }
}
