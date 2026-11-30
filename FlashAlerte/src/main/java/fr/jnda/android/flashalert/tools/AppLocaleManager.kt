package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Resolves the effective app language strictly from the FIRST entry of the real system UI
 * language preference list:
 * - Primary language subtag == "zh" (any region/script, e.g. zh, zh-CN, zh-SG, zh-TW, zh-HK,
 *   zh-Hans, zh-Hant) -> Simplified Chinese (zh-CN)
 * - Primary language subtag == "en" (any region/variant) -> English (en)
 * - Any other primary language or unavailable locale -> English (en)
 *
 * Secondary entries in the system locale list never override the primary decision.
 * The resolved locale is never persisted to SharedPreferences so system language changes
 * take effect immediately on lifecycle refresh or relaunch.
 */
object AppLocaleManager {

    val SIMPLIFIED_CHINESE: Locale = Locale.SIMPLIFIED_CHINESE
    val ENGLISH: Locale = Locale.ENGLISH

    @Volatile
    internal var systemLocalesProvider: () -> List<Locale> = { readSystemPrimaryLocaleList() }

    private fun readSystemPrimaryLocaleList(): List<Locale> {
        return try {
            val sysConfig = Resources.getSystem()?.configuration
            if (sysConfig != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val list = sysConfig.locales
                buildList(list.size()) {
                    for (i in 0 until list.size()) {
                        list[i]?.let { add(it) }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                listOfNotNull(sysConfig?.locale ?: Locale.getDefault())
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Resolves the target locale from the given ordered system locale list by inspecting
     * ONLY the first entry's primary language subtag.
     */
    fun resolveTargetLocale(systemLocales: List<Locale>): Locale {
        val primary = systemLocales.firstOrNull() ?: return ENGLISH
        return resolveTargetLocaleFromTag(primary.toLanguageTag().ifBlank { primary.language })
    }

    /**
     * Normalizes a BCP-47 or legacy underscore language tag and maps strictly by the
     * primary language subtag: "zh" -> Simplified Chinese, everything else -> English.
     */
    fun resolveTargetLocaleFromTag(rawTag: String?): Locale {
        if (rawTag.isNullOrBlank()) return ENGLISH
        val normalized = rawTag.trim().replace('_', '-').lowercase(Locale.ROOT)
        val primarySubtag = normalized.substringBefore('-')
        return if (primarySubtag == "zh") SIMPLIFIED_CHINESE else ENGLISH
    }

    fun getCurrentTargetLocale(): Locale = resolveTargetLocale(systemLocalesProvider())

    fun isSimplifiedChinese(locale: Locale = getCurrentTargetLocale()): Boolean =
        locale.language.equals("zh", ignoreCase = true)

    /**
     * Wraps [base] with a single-entry [LocaleList] containing only the resolved target locale,
     * preventing Android from falling back to secondary locales in the system preference list.
     */
    fun wrapContext(base: Context): Context {
        return wrapContextForLocales(base, systemLocalesProvider())
    }

    internal fun wrapContextForLocales(base: Context, systemLocales: List<Locale>): Context {
        val target = resolveTargetLocale(systemLocales)
        val config = Configuration(base.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = LocaleList(target)
            config.setLocales(localeList)
            config.setLocale(target)
        } else {
            @Suppress("DEPRECATION")
            config.setLocale(target)
        }
        return base.createConfigurationContext(config)
    }

    /**
     * Returns a localized [Context] suitable for services, widgets, quick tiles, and notifications.
     */
    fun localizedContext(context: Context): Context {
        return try {
            wrapContext(context)
        } catch (_: Exception) {
            context
        }
    }

    internal fun resetSystemLocalesProvider() {
        systemLocalesProvider = { readSystemPrimaryLocaleList() }
    }
}
