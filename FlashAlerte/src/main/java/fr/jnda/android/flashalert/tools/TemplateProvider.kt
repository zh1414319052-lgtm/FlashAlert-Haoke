package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.impl.call
import fr.jnda.android.flashalert.impl.default
import fr.jnda.android.flashalert.impl.sms
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.os.Build

object TemplateProvider {

    private fun getDefaultPattern(type: String): Array<Long> {
        return when (type) {
             "call" -> call
             "sms" -> sms
             else -> default
        }
    }

    fun getCustomProfiles(context: Context): Set<String> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getStringSet("custom_profiles", emptySet()) ?: emptySet()
    }

    fun addCustomProfile(context: Context, profileId: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val profiles = getCustomProfiles(context).toMutableSet()
        profiles.add(profileId)
        prefs.edit().putStringSet("custom_profiles", profiles).apply()
    }

    fun removeCustomProfile(context: Context, profileId: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val profiles = getCustomProfiles(context).toMutableSet()
        profiles.remove(profileId)
        prefs.edit().putStringSet("custom_profiles", profiles)
            .remove("pattern_$profileId")
            .remove("brightness_$profileId")
            .apply()
    }

    internal fun arrayToString(array: Array<Long>): String {
        return array.joinToString(",")
    }

    internal fun stringToArray(string: String, defaultArray: Array<Long>): Array<Long> {
        return try {
            string.split(",").map { it.trim().toLong() }.toTypedArray()
        } catch (e: Exception) {
            defaultArray
        }
    }

    fun getPattern(context: Context, type: String): Array<Long> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val defaultPattern = getDefaultPattern(type)
        val defaultString = arrayToString(defaultPattern)
        val savedString = prefs.getString("pattern_$type", defaultString) ?: defaultString
        return stringToArray(savedString, defaultPattern)
    }

    fun setPattern(context: Context, type: String, pattern: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putString("pattern_$type", pattern).apply()
    }

    fun getBrightness(context: Context, type: String): Int {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getInt("brightness_$type", 1)
    }

    fun setBrightness(context: Context, type: String, level: Int) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putInt("brightness_$type", level).apply()
    }

    fun getFlashCount(context: Context, type: String): Int {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val defaultCount = when (type) {
            "call" -> 0 // Infinite
            else -> 3
        }
        return prefs.getInt("flash_count_$type", defaultCount)
    }

    fun setFlashCount(context: Context, type: String, count: Int) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putInt("flash_count_$type", count).apply()
    }

    fun getMaxBrightness(context: Context): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return 1
        }
        try {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraIdList = camManager.cameraIdList
            if (cameraIdList.isNotEmpty()) {
                val camChars = camManager.getCameraCharacteristics(cameraIdList[0])
                val isTorchAvailable = camChars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (isTorchAvailable) {
                    return camChars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return 1
    }
}
