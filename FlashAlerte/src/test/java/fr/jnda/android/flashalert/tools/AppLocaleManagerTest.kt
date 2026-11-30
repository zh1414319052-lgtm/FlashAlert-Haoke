package fr.jnda.android.flashalert.tools

import android.app.NotificationManager
import android.content.Context
import android.widget.Button
import android.widget.TextView
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import fr.jnda.android.flashalert.MainActivity
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.ui.Informations
import fr.jnda.android.flashalert.ui.onboarding.OnboardingActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppLocaleManagerTest {

    private lateinit var baseContext: Context

    @Before
    fun setUp() {
        baseContext = ApplicationProvider.getApplicationContext()
        AppLocaleManager.resetSystemLocalesProvider()
    }

    @After
    fun tearDown() {
        AppLocaleManager.resetSystemLocalesProvider()
    }

    @Test
    fun testPrimaryLocaleMappingRules() {
        // All Chinese variants -> Simplified Chinese
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-CN"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh_SG"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-TW"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-HK"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-MO"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-Hans-CN"))
        assertEquals(AppLocaleManager.SIMPLIFIED_CHINESE, AppLocaleManager.resolveTargetLocaleFromTag("zh-Hant-TW"))

        // English variants -> English
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("en"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("en-US"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("en_GB"))

        // Non-zh / non-en or empty -> English
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("ja-JP"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("fr-FR"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("de-DE"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag("ko-KR"))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag(""))
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocaleFromTag(null))
    }

    @Test
    fun testMultiLocaleListUsesOnlyFirstEntry() {
        // [en-US, zh-CN] MUST resolve to English (not pulled by secondary zh-CN)
        assertEquals(
            AppLocaleManager.ENGLISH,
            AppLocaleManager.resolveTargetLocale(listOf(Locale.US, Locale.SIMPLIFIED_CHINESE))
        )
        // [ja-JP, zh-TW] MUST resolve to English
        assertEquals(
            AppLocaleManager.ENGLISH,
            AppLocaleManager.resolveTargetLocale(listOf(Locale.JAPAN, Locale.TRADITIONAL_CHINESE))
        )
        // [fr-FR, zh-CN] MUST resolve to English
        assertEquals(
            AppLocaleManager.ENGLISH,
            AppLocaleManager.resolveTargetLocale(listOf(Locale.FRANCE, Locale.SIMPLIFIED_CHINESE))
        )
        // [zh-TW, en-US] MUST resolve to Simplified Chinese
        assertEquals(
            AppLocaleManager.SIMPLIFIED_CHINESE,
            AppLocaleManager.resolveTargetLocale(listOf(Locale.TRADITIONAL_CHINESE, Locale.US))
        )
        // Empty list falls back to English
        assertEquals(AppLocaleManager.ENGLISH, AppLocaleManager.resolveTargetLocale(emptyList()))
    }

    @Test
    fun testWrappedContextResourcesAndDisplayNameForAllPrimaryCombinations() {
        // [zh-CN] -> Simplified Chinese
        val zhCnCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.SIMPLIFIED_CHINESE))
        assertEquals("来电短信闪光提醒", zhCnCtx.getString(R.string.app_name))
        assertEquals("浅色模式", zhCnCtx.resources.getStringArray(R.array.theme)[0])
        assertEquals("5 分钟", zhCnCtx.getString(R.string.minutes_suffix, 5))

        // [zh-TW, en-US] -> Simplified Chinese (not Traditional)
        val zhTwCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.TRADITIONAL_CHINESE, Locale.US))
        assertEquals("来电短信闪光提醒", zhTwCtx.getString(R.string.app_name))
        assertEquals("设置", zhTwCtx.getString(R.string.title_config))

        // [zh-HK] -> Simplified Chinese
        val zhHkCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.forLanguageTag("zh-HK")))
        assertEquals("来电短信闪光提醒", zhHkCtx.getString(R.string.app_name))

        // [en-US, zh-CN] -> English
        val enZhCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.US, Locale.SIMPLIFIED_CHINESE))
        assertEquals("FlashAlert", enZhCtx.getString(R.string.app_name))
        assertEquals("Light", enZhCtx.resources.getStringArray(R.array.theme)[0])
        assertEquals("5 minutes", enZhCtx.getString(R.string.minutes_suffix, 5))

        // [ja-JP, zh-TW] -> English
        val jaZhCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.JAPAN, Locale.TRADITIONAL_CHINESE))
        assertEquals("FlashAlert", jaZhCtx.getString(R.string.app_name))
        assertEquals("Settings", jaZhCtx.getString(R.string.title_config))

        // [fr-FR, zh-CN] -> English
        val frZhCtx = AppLocaleManager.wrapContextForLocales(baseContext, listOf(Locale.FRANCE, Locale.SIMPLIFIED_CHINESE))
        assertEquals("FlashAlert", frZhCtx.getString(R.string.app_name))
        assertEquals("Settings", frZhCtx.getString(R.string.title_config))
    }

    @Test
    fun testActivityAndNotificationChannelSwitchWithoutPersistingLocale() {
        PreferenceManager.getDefaultSharedPreferences(baseContext)
            .edit().putBoolean("onboarding_completed", true).apply()

        // Launch under [zh-TW, en-US] -> Simplified Chinese
        AppLocaleManager.systemLocalesProvider = { listOf(Locale.TRADITIONAL_CHINESE, Locale.US) }
        val zhMain = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        assertEquals("来电短信闪光提醒", zhMain.getString(R.string.app_name))
        assertEquals("来电短信闪光提醒已开启", zhMain.findViewById<TextView>(R.id.status_text).text.toString())

        AlertNotifier.createNotificationChannel(zhMain)
        val nm = zhMain.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals("闪光提醒活动记录", nm.getNotificationChannel(AlertNotifier.CHANNEL_ID)?.name.toString())

        // Switch system primary language to [en-US, zh-CN] and relaunch -> English
        AppLocaleManager.systemLocalesProvider = { listOf(Locale.US, Locale.SIMPLIFIED_CHINESE) }
        val enMain = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        assertEquals("FlashAlert", enMain.getString(R.string.app_name))
        assertEquals("FlashAlert Enabled", enMain.findViewById<TextView>(R.id.status_text).text.toString())

        AlertNotifier.createNotificationChannel(enMain)
        assertEquals("FlashAlert Activity", nm.getNotificationChannel(AlertNotifier.CHANNEL_ID)?.name.toString())

        // Verify About and Onboarding follow live primary language
        AppLocaleManager.systemLocalesProvider = { listOf(Locale.SIMPLIFIED_CHINESE) }
        val zhInfo = Robolectric.buildActivity(Informations::class.java).create().start().resume().get()
        assertEquals("来电短信闪光提醒", zhInfo.getString(R.string.app_name))
        assertTrue(zhInfo.findViewById<TextView>(R.id.txtVersion).text.toString().startsWith("应用版本："))

        val zhOnboarding = Robolectric.buildActivity(OnboardingActivity::class.java).create().start().resume().get()
        assertEquals("跳过", zhOnboarding.findViewById<Button>(R.id.btn_skip).text.toString())

        // Ensure locale was never persisted to SharedPreferences
        val prefs = PreferenceManager.getDefaultSharedPreferences(baseContext)
        assertFalse(prefs.all.keys.any { it.contains("locale", ignoreCase = true) || it.contains("lang", ignoreCase = true) })
        assertNotNull(zhMain)
    }
}
