package fr.jnda.android.flashalert

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.widget.EditText
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.poko.AppItem
import fr.jnda.android.flashalert.tools.AlertHistoryStore
import fr.jnda.android.flashalert.tools.ConfigExporter
import fr.jnda.android.flashalert.tools.ConfigImporter
import fr.jnda.android.flashalert.tools.DeviceController
import fr.jnda.android.flashalert.tools.FlashStopController
import fr.jnda.android.flashalert.tools.KeywordFilter
import fr.jnda.android.flashalert.tools.NotificationFilter
import fr.jnda.android.flashalert.tools.PauseManager
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider
import fr.jnda.android.flashalert.tools.VipContactManager
import fr.jnda.android.flashalert.ui.HistoryFragment
import fr.jnda.android.flashalert.ui.TemplateConfigFragment
import fr.jnda.android.flashalert.ui.TorchFragment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class NewFeaturesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().apply()
        AlertHistoryStore.clear(context)
        FlashAlert.isRunning = false
    }

    @Test
    fun testAllPatternPresetsAreValidAndClickableInUi() {
        assertEquals(6, TemplateProvider.PRESETS.size)
        for (preset in TemplateProvider.PRESETS) {
            val parsed = TemplateProvider.parsePositivePattern(preset.pattern)
            assertNotNull("Preset ${preset.id} must parse cleanly", parsed)
            assertTrue("Preset ${preset.id} must have positive steps", parsed!!.all { it > 0L })
        }

        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean("onboarding_completed", true).apply()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, TemplateConfigFragment.newInstance("call"), "TPL")
            .addToBackStack("TPL")
            .commit()
        activity.supportFragmentManager.executePendingTransactions()

        val chipGroup = activity.findViewById<ChipGroup>(R.id.chip_group_presets)
        assertEquals(TemplateProvider.PRESETS.size, chipGroup.childCount)

        val secondChip = chipGroup.getChildAt(1) as Chip
        secondChip.performClick()
        val editPattern = activity.findViewById<EditText>(R.id.edit_pattern)
        assertEquals(TemplateProvider.PRESETS[1].pattern, editPattern.text.toString())
    }

    @Test
    fun testOnlySilentOrVibrateConditionAndAutoFlipMode() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("isActivate", true)
            .putBoolean(DeviceController.KEY_ONLY_SILENT_OR_VIBRATE, true)
            .putLong("lastFlash", 0L)
            .apply()

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val normalDecision = DeviceController.evaluateEvent(context, test = true)
        assertFalse(normalDecision.allowed)
        assertEquals(AlertHistoryStore.REASON_RINGER_NORMAL, normalDecision.reasonCode)

        audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        val vibrateDecision = DeviceController.evaluateEvent(context, test = true)
        assertTrue(vibrateDecision.allowed)

        // Auto-flip mode output routing: register a mock flash-capable rear camera in Robolectric
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val mockChars = mock(android.hardware.camera2.CameraCharacteristics::class.java)
        `when`(mockChars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)).thenReturn(true)
        shadowOf(cameraManager).addCamera("0", mockChars)

        prefs.edit().putString("pref_screen_flash_mode", ScreenFlashController.MODE_AUTO_FLIP).apply()
        val faceDownTargets = ScreenFlashController.resolveOutputTargets(context, isFaceDown = true)
        assertTrue("Face-down auto-flip should enable camera LED", faceDownTargets.first)
        assertFalse("Face-down auto-flip should not use screen overlay", faceDownTargets.second)

        val faceUpFallbackTargets = ScreenFlashController.resolveOutputTargets(context, isFaceDown = false)
        assertTrue("Without overlay permission, face-up auto-flip should safely fall back to camera", faceUpFallbackTargets.first)
    }

    @Test
    fun testPauseManagerLifecycleAndEventBlocking() = runBlocking {
        val now = 1_700_000_000_000L
        assertFalse(PauseManager.isPaused(context, now))

        val until = PauseManager.pauseForMinutes(context, 30, now)
        assertEquals(now + 30 * 60_000L, until)
        assertTrue(PauseManager.isPaused(context, now + 1000L))
        assertTrue(PauseManager.getRemainingMillis(context, now + 1000L) > 0L)

        // Active pause blocks DeviceController.evaluateEvent
        val realNow = System.currentTimeMillis()
        PauseManager.pauseForMinutes(context, 30, realNow)
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean("isActivate", true)
            .putLong("lastFlash", 0L)
            .apply()
        val pausedDecision = DeviceController.evaluateEvent(context, test = true)
        assertFalse(pausedDecision.allowed)
        assertEquals(AlertHistoryStore.REASON_PAUSED, pausedDecision.reasonCode)

        // Exporter must omit transient pause timestamp
        val repo = mock(AppEntryRepository::class.java)
        `when`(repo.getAllApps()).thenReturn(emptyList())
        val exported = ConfigExporter.exportJson(context, repo)
        assertFalse(exported.contains(PauseManager.KEY_PAUSE_UNTIL_MS))

        // Auto-expires once time passes
        assertFalse(PauseManager.isPaused(context, realNow + 31 * 60_000L))
        assertEquals(0L, PauseManager.getPauseUntilMs(context))
    }

    @Test
    fun testPerAppCustomEdgeColorPersistenceAndBackupRoundTrip() = runBlocking {
        val pkg = "com.tencent.mm"
        assertNull(ScreenFlashController.getAppCustomColorHex(context, pkg))
        ScreenFlashController.setAppCustomColorHex(context, pkg, "#4CAF50")
        assertEquals("#4CAF50", ScreenFlashController.getAppCustomColorHex(context, pkg))
        assertNotNull(ScreenFlashController.getAppCustomColorInt(context, pkg))

        val repo = mock(AppEntryRepository::class.java)
        `when`(repo.getAllApps()).thenReturn(emptyList())
        val json = ConfigExporter.exportJson(context, repo)
        assertTrue(json.contains("app_screen_color_$pkg"))

        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().apply()
        assertNull(ScreenFlashController.getAppCustomColorHex(context, pkg))

        assertTrue(ConfigImporter.importJson(context, json, repo))
        assertEquals("#4CAF50", ScreenFlashController.getAppCustomColorHex(context, pkg))

        // Clearing reverts to global color
        ScreenFlashController.setAppCustomColorHex(context, pkg, null)
        assertNull(ScreenFlashController.getAppCustomColorHex(context, pkg))
    }

    @Test
    fun testKeywordFilterBlacklistAndWhitelistAndNotificationIntegration() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean(KeywordFilter.KEY_ENABLED, true)
            .putString(KeywordFilter.KEY_WHITELIST, "紧急，快递\n验证码")
            .putString(KeywordFilter.KEY_BLACKLIST, "广告, 退订")
            .putBoolean("event_apps", true)
            .apply()

        assertEquals(KeywordFilter.Result.ALLOWED, KeywordFilter.evaluate(prefs, "顺丰速运", "您的快递已到驿站"))
        assertEquals(KeywordFilter.Result.BLOCKED_BLACKLIST, KeywordFilter.evaluate(prefs, "紧急促销", "回复退订广告"))
        assertEquals(KeywordFilter.Result.BLOCKED_NOT_IN_WHITELIST, KeywordFilter.evaluate(prefs, "闲聊群", "今晚吃什么"))

        // Integration with NotificationFilter records skip reason in AlertHistoryStore
        val repo = mock(AppEntryRepository::class.java)
        `when`(repo.getItemByPackage("com.example.chat"))
            .thenReturn(AppItem("Chat", "com.example.chat", true, "apps"))

        val sbn = mock(StatusBarNotification::class.java)
        val notif = Notification().apply {
            flags = Notification.FLAG_AUTO_CANCEL
            extras = Bundle().apply {
                putCharSequence(Notification.EXTRA_TITLE, "促销通知")
                putCharSequence(Notification.EXTRA_TEXT, "限时广告回复退订")
            }
        }
        `when`(sbn.packageName).thenReturn("com.example.chat")
        `when`(sbn.key).thenReturn("k_kw")
        `when`(sbn.isClearable).thenReturn(true)
        `when`(sbn.isOngoing).thenReturn(false)
        `when`(sbn.notification).thenReturn(notif)

        val (eligible, _) = NotificationFilter.isNotificationEligible(context, sbn, repo, null, prefs)
        assertFalse(eligible)
        val history = AlertHistoryStore.getEntries(context)
        assertEquals(1, history.size)
        assertEquals(AlertHistoryStore.REASON_KEYWORD_BLACKLIST, history[0].reasonCode)
    }

    @Test
    fun testVipContactMatchingAndQuietHoursBypass() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("isActivate", true)
            .putBoolean(VipContactManager.KEY_ENABLED, true)
            .putBoolean(VipContactManager.KEY_BYPASS_QUIET, true)
            .putBoolean("pref_quiet_hours_enabled", true)
            // Cover entire 24h window via 00:00 -> 23:59
            .putInt("pref_quiet_hours_start_hour", 0)
            .putInt("pref_quiet_hours_start_minute", 0)
            .putInt("pref_quiet_hours_end_hour", 23)
            .putInt("pref_quiet_hours_end_minute", 59)
            .putLong("lastFlash", 0L)
            .apply()

        assertTrue(VipContactManager.addVipEntry(context, "妈妈 (13800138000)"))
        assertFalse(VipContactManager.addVipEntry(context, "妈妈 (13800138000)"))
        assertTrue(VipContactManager.isVipMatch(context, prefs, "+86 138-0013-8000"))
        assertTrue(VipContactManager.isVipMatch(context, prefs, "妈妈"))
        assertFalse(VipContactManager.isVipMatch(context, prefs, "13999998888"))

        // Non-VIP blocked by quiet hours
        val normalBlocked = DeviceController.evaluateEvent(context, test = true, isVip = false)
        assertFalse(normalBlocked.allowed)
        assertEquals(AlertHistoryStore.REASON_QUIET_HOURS, normalBlocked.reasonCode)

        // VIP bypasses quiet hours
        val vipAllowed = DeviceController.evaluateEvent(context, test = true, isVip = true)
        assertTrue(vipAllowed.allowed)
        assertEquals(AlertHistoryStore.REASON_TRIGGERED_VIP, vipAllowed.reasonCode)

        VipContactManager.removeVipEntry(context, "妈妈 (13800138000)")
        assertTrue(VipContactManager.getVipEntries(prefs).isEmpty())
    }

    @Test
    fun testFlipToStopGracePeriodAndTrigger() {
        FlashStopController.startMonitoring(context)
        val t0 = android.os.SystemClock.elapsedRealtime()
        // Initial baseline face-up
        assertFalse(FlashStopController.evaluateFlipZ(context, 9.6f, t0 + 100L))
        // Flip inside 600ms grace period should be ignored
        assertFalse(FlashStopController.evaluateFlipZ(context, -9.6f, t0 + 300L))
        // Flip after 600ms grace period triggers stop + logs history
        assertTrue(FlashStopController.evaluateFlipZ(context, -9.6f, t0 + 1000L))
        val entries = AlertHistoryStore.getEntries(context)
        assertTrue(entries.any { it.reasonCode == AlertHistoryStore.REASON_STOPPED_FLIP })
    }

    @Test
    fun testAlertHistoryStoreRingBufferLimitAndFragmentsMount() {
        for (i in 1..60) {
            AlertHistoryStore.record(
                context,
                AlertHistoryStore.EVENT_APPS,
                "App $i",
                triggered = i % 2 == 0,
                reasonCode = if (i % 2 == 0) AlertHistoryStore.REASON_TRIGGERED else AlertHistoryStore.REASON_PAUSED,
                timestampMs = 1_700_000_000_000L + i * 1000L
            )
        }
        val entries = AlertHistoryStore.getEntries(context)
        assertEquals(AlertHistoryStore.MAX_ENTRIES, entries.size)
        assertEquals("App 60", entries.first().source)
        assertEquals("App 11", entries.last().source)

        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean("onboarding_completed", true).apply()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()

        // Open HistoryFragment
        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, HistoryFragment(), "HISTORY")
            .addToBackStack("HISTORY")
            .commit()
        activity.supportFragmentManager.executePendingTransactions()
        assertNotNull(activity.findViewById(R.id.recycler_history))

        // Open TorchFragment
        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, TorchFragment(), "TORCH")
            .addToBackStack("TORCH")
            .commit()
        activity.supportFragmentManager.executePendingTransactions()
        assertNotNull(activity.findViewById(R.id.btn_torch_power))
        assertNotNull(activity.findViewById(R.id.btn_toggle_sos))

        // Verify SOS flag becomes immediately visible on UI thread after startSosEmergency()
        val cam = fr.jnda.android.flashalert.impl.CameraAccess(context)
        assertTrue(cam.startSosEmergency(1))
        assertTrue(fr.jnda.android.flashalert.impl.CameraAccess.isSosRunning())
        cam.stopManualTorch()
        assertFalse(fr.jnda.android.flashalert.impl.CameraAccess.isSosRunning())
    }
}
