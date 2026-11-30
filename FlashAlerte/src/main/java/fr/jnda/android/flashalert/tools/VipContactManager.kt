package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.edit
import androidx.preference.PreferenceManager

/**
 * Local VIP contact rules: dedicated flash profile, dedicated edge color,
 * and optional bypass of Quiet Hours & DND for critical contacts.
 */
object VipContactManager {

    const val KEY_ENABLED = "pref_vip_enabled"
    const val KEY_CONTACTS = "pref_vip_contacts"
    const val KEY_PROFILE = "pref_vip_profile"
    const val KEY_COLOR = "pref_vip_color"
    const val KEY_BYPASS_QUIET = "pref_vip_bypass_quiet"

    const val DEFAULT_VIP_COLOR = "#FF1744" // Vivid Red

    fun isEnabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun isBypassQuietEnabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_BYPASS_QUIET, true)

    fun getVipProfile(prefs: SharedPreferences): String {
        return prefs.getString(KEY_PROFILE, "call")?.takeIf { it.isNotBlank() } ?: "call"
    }

    fun getVipColorHex(prefs: SharedPreferences): String {
        return prefs.getString(KEY_COLOR, DEFAULT_VIP_COLOR)?.takeIf { it.isNotBlank() } ?: DEFAULT_VIP_COLOR
    }

    fun getVipColorInt(prefs: SharedPreferences): Int {
        return try {
            android.graphics.Color.parseColor(getVipColorHex(prefs))
        } catch (_: Exception) {
            android.graphics.Color.parseColor(DEFAULT_VIP_COLOR)
        }
    }

    fun getVipEntries(prefs: SharedPreferences): List<String> {
        return (prefs.getStringSet(KEY_CONTACTS, emptySet()) ?: emptySet())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .sortedBy { it.lowercase() }
    }

    fun addVipEntry(context: Context, rawEntry: String): Boolean {
        val cleaned = rawEntry.trim()
        if (cleaned.isEmpty()) return false
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val current = LinkedHashSet(prefs.getStringSet(KEY_CONTACTS, emptySet()) ?: emptySet())
        if (current.any { it.equals(cleaned, ignoreCase = true) }) {
            return false
        }
        current.add(cleaned)
        prefs.edit { putStringSet(KEY_CONTACTS, current) }
        return true
    }

    fun removeVipEntry(context: Context, entry: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val current = LinkedHashSet(prefs.getStringSet(KEY_CONTACTS, emptySet()) ?: emptySet())
        current.remove(entry)
        prefs.edit { putStringSet(KEY_CONTACTS, current) }
    }

    fun normalizePhoneDigits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("0086") && digits.length > 10 -> digits.removePrefix("0086")
            digits.startsWith("86") && digits.length == 13 -> digits.removePrefix("86")
            else -> digits
        }
    }

    fun isVipMatch(context: Context, prefs: SharedPreferences, nameOrNumber: String?): Boolean {
        if (!isEnabled(prefs) || nameOrNumber.isNullOrBlank()) return false
        val entries = getVipEntries(prefs)
        if (entries.isEmpty()) return false

        val candidateTrimmed = nameOrNumber.trim()
        val candidateDigits = normalizePhoneDigits(candidateTrimmed)

        if (matchesEntries(entries, candidateTrimmed, candidateDigits)) {
            return true
        }

        // If candidate is a phone number, also resolve contact display name so name-based VIP rules match calls/SMS
        if (candidateDigits.length >= 3) {
            val displayName = lookupContactName(context, candidateTrimmed)
            if (!displayName.isNullOrBlank() && matchesEntries(entries, displayName, "")) {
                return true
            }
        }
        return false
    }

    internal fun matchesEntries(entries: List<String>, candidateText: String, candidateDigits: String): Boolean {
        for (entry in entries) {
            val entryDigits = normalizePhoneDigits(entry)
            if (entryDigits.length >= 4 && candidateDigits.length >= 4) {
                if (candidateDigits == entryDigits ||
                    candidateDigits.endsWith(entryDigits) ||
                    entryDigits.endsWith(candidateDigits)
                ) {
                    return true
                }
            }
            // Name or label match (also supports "Name (138xxxx)" stored format)
            val entryNameOnly = entry.substringBefore("(").trim()
            if (entryNameOnly.isNotEmpty() && candidateText.contains(entryNameOnly, ignoreCase = true)) {
                return true
            }
            if (candidateText.equals(entry, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun lookupContactName(context: Context, number: String): String? {
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
