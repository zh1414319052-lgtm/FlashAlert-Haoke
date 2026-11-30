package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.annotation.StringRes
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.impl.call
import fr.jnda.android.flashalert.impl.default
import fr.jnda.android.flashalert.impl.sms
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.os.Build

object TemplateProvider {

    data class PatternPreset(
        val id: String,
        @param:StringRes val labelRes: Int,
        val pattern: String
    )

    val SOS_PATTERN: Array<Long> = arrayOf(
        120L, 120L, 120L, 120L, 120L, 320L,
        360L, 120L, 360L, 120L, 360L, 320L,
        120L, 120L, 120L, 120L, 120L, 800L
    )

    val PRESETS: List<PatternPreset> = listOf(
        PatternPreset("rapid", R.string.preset_rapid, "80, 80, 80, 80, 80, 300"),
        PatternPreset("heartbeat", R.string.preset_heartbeat, "100, 100, 100, 700"),
        PatternPreset("breathe", R.string.preset_breathe, "450, 450"),
        PatternPreset("triple", R.string.preset_triple, "90, 90, 90, 90, 90, 600"),
        PatternPreset("sos", R.string.preset_sos, SOS_PATTERN.joinToString(", ")),
        PatternPreset("gentle", R.string.preset_gentle, "200, 800")
    )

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
            .remove("flash_count_$profileId")
            .apply()
    }

    internal fun arrayToString(array: Array<Long>): String {
        return array.joinToString(",")
    }

    fun parsePositivePattern(string: String): Array<Long>? {
        val trimmed = string.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val parts = trimmed.split(",").map { it.trim().toLong() }
            if (parts.isEmpty() || parts.any { it <= 0L }) {
                null
            } else {
                parts.toTypedArray()
            }
        } catch (e: Exception) {
            null
        }
    }

    internal fun stringToArray(string: String, defaultArray: Array<Long>): Array<Long> {
        return parsePositivePattern(string) ?: defaultArray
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
            for (cameraId in camManager.cameraIdList) {
                val camChars = camManager.getCameraCharacteristics(cameraId)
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
