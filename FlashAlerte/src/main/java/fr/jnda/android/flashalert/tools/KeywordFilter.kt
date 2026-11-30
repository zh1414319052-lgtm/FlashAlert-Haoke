package fr.jnda.android.flashalert.tools

import android.content.SharedPreferences

/**
 * Purely offline local keyword filter for SMS and app notification title/body matching.
 * Blacklist takes precedence over whitelist.
 */
object KeywordFilter {

    const val KEY_ENABLED = "pref_keyword_filter_enabled"
    const val KEY_WHITELIST = "pref_keyword_whitelist"
    const val KEY_BLACKLIST = "pref_keyword_blacklist"

    enum class Result {
        ALLOWED,
        BLOCKED_BLACKLIST,
        BLOCKED_NOT_IN_WHITELIST
    }

    fun parseKeywords(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',', '，', ';', '；', '\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    fun evaluate(prefs: SharedPreferences, vararg textParts: String?): Result {
        if (!prefs.getBoolean(KEY_ENABLED, false)) {
            return Result.ALLOWED
        }
        val whitelist = parseKeywords(prefs.getString(KEY_WHITELIST, ""))
        val blacklist = parseKeywords(prefs.getString(KEY_BLACKLIST, ""))
        if (whitelist.isEmpty() && blacklist.isEmpty()) {
            return Result.ALLOWED
        }

        val combined = textParts.filterNotNull().joinToString(" ").trim()

        if (blacklist.isNotEmpty() && combined.isNotEmpty()) {
            if (blacklist.any { keyword -> combined.contains(keyword, ignoreCase = true) }) {
                return Result.BLOCKED_BLACKLIST
            }
        }

        if (whitelist.isNotEmpty()) {
            if (combined.isEmpty() || whitelist.none { keyword -> combined.contains(keyword, ignoreCase = true) }) {
                return Result.BLOCKED_NOT_IN_WHITELIST
            }
        }

        return Result.ALLOWED
    }
}
