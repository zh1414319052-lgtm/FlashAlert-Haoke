package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import fr.jnda.android.flashalert.tools.FlashLog as Log
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.FlashAlert
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object DeviceController {

    private const val zenMode = "zen_mode"
    private const val zenModeOff = 0
    private lateinit var compassInfo: CompassInfo
    private const val delayFlash = 5000
    private const val keyLastFlash = "lastFlash"
    private const val TAG = "DeviceController"
    private val verrou = Mutex()

    suspend fun continueEvent(context: Context, test: Boolean = false): Boolean {
        verrou.withLock {
            val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

            Log.d(TAG, "continueEvent: 1 ")
            val isActive = sharedPreferences.getBoolean("isActivate", true)

            if (!isActive)
                return false

            Log.d(TAG, "continueEvent: 2")
            val now = System.currentTimeMillis()

            if ((sharedPreferences.getLong(keyLastFlash, (now - delayFlash)) + delayFlash) > now) {
                return false
            }
            Log.d(TAG, "continueEvent: 3")
            val onScreeOn = sharedPreferences.getBoolean("event_screenon", false)
            val isScreenOn = isScreenOn(context)
            if (onScreeOn && isScreenOn && !FlashAlert.isRunning)
                return false
            Log.d(TAG, "continueEvent: 4")
            val dnd = getDNDMode(context)
            Log.d(TAG, "continueEvent: DND $dnd")
            // 0 - If DnD is off.
            // 1 - If DnD is on -RenderScript.Priority Only
            // 2 - If DnD is on - Total Silence
            // 3 - If DnD is on - Alarms Only
            if (dnd > 0 && !sharedPreferences.getBoolean(
                    "event_dnd",
                    false
                ) && !FlashAlert.isRunning
            ) {
                return false
            }
            Log.d(TAG, "continueEvent: 4.5")
            val isQuietHoursEnabled = sharedPreferences.getBoolean("pref_quiet_hours_enabled", false)
            if (isQuietHoursEnabled && !FlashAlert.isRunning) {
                val startHour = sharedPreferences.getInt("pref_quiet_hours_start_hour", 22)
                val startMin = sharedPreferences.getInt("pref_quiet_hours_start_minute", 0)
                val endHour = sharedPreferences.getInt("pref_quiet_hours_end_hour", 7)
                val endMin = sharedPreferences.getInt("pref_quiet_hours_end_minute", 0)
                
                if (isCurrentTimeInQuietHours(startHour, startMin, endHour, endMin)) {
                    Log.d(TAG, "continueEvent: Quiet Hours is active. Skipping flash.")
                    return false
                }
            }
            Log.d(TAG, "continueEvent: 5")
            val onlyFlat = sharedPreferences.getBoolean("event_onlyflat", false)
            if (onlyFlat && !FlashAlert.isRunning && !deviceIsFlat(context))
                return false
            Log.d(TAG, "continueEvent: 6")
            val isBatteryGuardEnabled = sharedPreferences.getBoolean("pref_battery_guard", false)
            if (isBatteryGuardEnabled && !test && !FlashAlert.isRunning) {
                val threshold = sharedPreferences.getInt("pref_battery_threshold", 15)
                if (isBatteryLow(context, threshold)) {
                    Log.d(TAG, "continueEvent: Battery Guard active and battery is low. Skipping flash.")
                    return false
                }
            }
            sharedPreferences.edit {
                putLong(keyLastFlash, System.currentTimeMillis())
            }
            return true
        }
    }

    private fun isScreenOn(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isInteractive
    }

    private fun getDNDMode(context: Context): Int {
        return try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
                val filter = notificationManager.currentInterruptionFilter
                if (filter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL) 1 else 0
            } else {
                Settings.Global.getInt(context.contentResolver, zenMode, zenModeOff)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking DND mode", e)
            zenModeOff
        }
    }

    private suspend fun deviceIsFlat(mContext: Context): Boolean {
        val mSensorManager = mContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return true
        return try {
            compassInfo = CompassInfo(object : DeviceControllerCallBack {
                override fun onSensorEvent() {
                    mSensorManager.unregisterListener(compassInfo)
                }
            })
            val accelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (accelerometer != null) {
                mSensorManager.registerListener(compassInfo, accelerometer, SensorManager.SENSOR_DELAY_UI)
                delay(500)
                compassInfo.flatEnough()
            } else {
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if device is flat", e)
            true
        } finally {
            mSensorManager.unregisterListener(compassInfo)
        }
    }

    fun isBatteryLow(context: Context, threshold: Int): Boolean {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val isCharging = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && bm != null) {
            bm.isCharging
        } else {
            val batteryStatus: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        }
        
        if (isCharging) return false
        
        val level = if (bm != null) {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        } else {
            val batteryStatus: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val l = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val s = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (l >= 0 && s > 0) ((l.toFloat() / s.toFloat()) * 100).toInt() else 100
        }
        
        return level <= threshold
    }

    internal fun isTimeInQuietHours(
        currentHour: Int, currentMinute: Int,
        startHour: Int, startMinute: Int,
        endHour: Int, endMinute: Int
    ): Boolean {
        val currentTotalMinutes = currentHour * 60 + currentMinute
        val startTotalMinutes = startHour * 60 + startMinute
        val endTotalMinutes = endHour * 60 + endMinute

        if (startTotalMinutes == endTotalMinutes) return false

        return if (startTotalMinutes < endTotalMinutes) {
            currentTotalMinutes in startTotalMinutes until endTotalMinutes
        } else {
            currentTotalMinutes >= startTotalMinutes || currentTotalMinutes < endTotalMinutes
        }
    }

    private fun isCurrentTimeInQuietHours(
        startHour: Int, startMinute: Int,
        endHour: Int, endMinute: Int
    ): Boolean {
        val calendar = java.util.Calendar.getInstance()
        val currentHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(java.util.Calendar.MINUTE)
        return isTimeInQuietHours(currentHour, currentMinute, startHour, startMinute, endHour, endMinute)
    }

    interface DeviceControllerCallBack {
        fun onSensorEvent()
    }

}