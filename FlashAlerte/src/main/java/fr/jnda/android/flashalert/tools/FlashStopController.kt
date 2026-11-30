package fr.jnda.android.flashalert.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.FlashLog as Log

/**
 * Monitors flip-to-stop (accelerometer Z-axis inversion) and volume-key presses ONLY while
 * a flash alert is actively running. Immediately unregisters on stop so idle power usage is zero.
 */
object FlashStopController {

    private const val TAG = "FlashStopController"
    const val KEY_STOP_ON_FLIP = "pref_stop_on_flip"
    const val KEY_STOP_ON_VOLUME_KEY = "pref_stop_on_volume_key"
    private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    private const val FLIP_GRACE_MS = 600L

    private val lock = Any()
    private var appContext: Context? = null
    private var sensorManager: SensorManager? = null
    private var flipListener: SensorEventListener? = null
    private var volumeReceiver: BroadcastReceiver? = null
    private var monitoringStartMs = 0L
    private var initialFaceUp: Boolean? = null

    fun startMonitoring(context: Context) {
        synchronized(lock) {
            stopMonitoringLocked()
            val ctx = context.applicationContext ?: context
            val prefs = PreferenceManager.getDefaultSharedPreferences(ctx)
            val flipEnabled = prefs.getBoolean(KEY_STOP_ON_FLIP, true)
            val volumeEnabled = prefs.getBoolean(KEY_STOP_ON_VOLUME_KEY, true)
            if (!flipEnabled && !volumeEnabled) return

            appContext = ctx
            monitoringStartMs = SystemClock.elapsedRealtime()
            initialFaceUp = null

            if (flipEnabled) {
                registerFlipSensorLocked(ctx)
            }
            if (volumeEnabled) {
                registerVolumeReceiverLocked(ctx)
            }
        }
    }

    fun stopMonitoring() {
        synchronized(lock) {
            stopMonitoringLocked()
        }
    }

    fun handleForegroundVolumeKey(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.getBoolean(KEY_STOP_ON_VOLUME_KEY, true)) return false
        if (!CameraAccess.isAnyAlertRunning()) return false

        stopWithReason(context, AlertHistoryStore.REASON_STOPPED_VOLUME)
        return true
    }

    private fun registerFlipSensorLocked(ctx: Context) {
        try {
            val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    if (values.size < 3) return
                    val z = values[2]
                    evaluateFlipZ(ctx, z, SystemClock.elapsedRealtime())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager = sm
            flipListener = listener
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register flip-to-stop sensor", e)
        }
    }

    internal fun evaluateFlipZ(ctx: Context, z: Float, nowElapsedMs: Long): Boolean {
        val baseline = initialFaceUp
        if (baseline == null) {
            if (z > 4.5f) {
                initialFaceUp = true
            } else if (z < -4.5f) {
                initialFaceUp = false
            }
            return false
        }
        if (nowElapsedMs - monitoringStartMs < FLIP_GRACE_MS) {
            return false
        }
        val flipped = (baseline && z < -5.5f) || (!baseline && z > 5.5f)
        if (flipped) {
            stopWithReason(ctx, AlertHistoryStore.REASON_STOPPED_FLIP)
            return true
        }
        return false
    }

    private fun registerVolumeReceiverLocked(ctx: Context) {
        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action != ACTION_VOLUME_CHANGED) return
                    if (SystemClock.elapsedRealtime() - monitoringStartMs < 250L) return
                    if (CameraAccess.isAnyAlertRunning()) {
                        stopWithReason(ctx, AlertHistoryStore.REASON_STOPPED_VOLUME)
                    }
                }
            }
            ContextCompat.registerReceiver(
                ctx,
                receiver,
                IntentFilter(ACTION_VOLUME_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            volumeReceiver = receiver
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register volume-key stop receiver", e)
        }
    }

    private fun stopWithReason(ctx: Context, reasonCode: String) {
        Log.i(TAG, "Quick stop triggered: $reasonCode")
        stopMonitoring()
        AlertHistoryStore.record(
            context = ctx,
            eventType = AlertHistoryStore.EVENT_STOP,
            source = reasonCode,
            triggered = true,
            reasonCode = reasonCode
        )
        CameraAccess(ctx).stopStroboscope()
    }

    private fun stopMonitoringLocked() {
        flipListener?.let { listener ->
            try {
                sensorManager?.unregisterListener(listener)
            } catch (_: Exception) {}
        }
        flipListener = null
        sensorManager = null

        volumeReceiver?.let { receiver ->
            try {
                appContext?.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
        volumeReceiver = null
        initialFaceUp = null
    }
}
