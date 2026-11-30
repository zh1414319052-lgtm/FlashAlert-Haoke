package fr.jnda.android.flashalert

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.widget.RadioButton
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.materialswitch.MaterialSwitch
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.poko.AppItem
import fr.jnda.android.flashalert.tools.NotificationFilter
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider
import fr.jnda.android.flashalert.ui.AlertDialogThemeSelector
import fr.jnda.android.flashalert.ui.SettingsPreferenceFragment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OptimizationRegressionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().apply()
        FlashAlert.isRunning = false
    }

    @Test
    fun testScreenOnlyModeDoesNotWedgeIsRunningWithoutOverlayPermission() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putString("pref_screen_flash_mode", ScreenFlashController.MODE_SCREEN_ONLY).apply()

        val cameraAccess = CameraAccess(context)
        val started = cameraAccess.toggleStroboscope(arrayOf(100L, 100L), 1, 2, "sms")
        assertFalse("Screen-only mode without overlay permission must return false", started)
        assertFalse("FlashAlert.isRunning must remain false when screen flash fails to start", FlashAlert.isRunning)
    }

    @Test
    fun testStopScreenFlashResetsIsRunningWhenCameraIsIdle() {
        FlashAlert.isRunning = true
        ScreenFlashController.stopScreenFlash(context)
        assertFalse("Stopping screen flash when camera is idle must clear FlashAlert.isRunning", FlashAlert.isRunning)
    }

    @Test
    fun testCameraToggleRejectsZeroDurationPattern() {
        val cameraAccess = CameraAccess(context)
        assertFalse(cameraAccess.toggleStroboscope(arrayOf(0L, 0L), 1, 0, "call"))
        assertFalse(cameraAccess.toggleStroboscope(arrayOf(-100L, 0L), 1, 1, "sms"))
    }

    @Test
    fun testRemoveCustomProfileClearsFlashCountToo() {
        TemplateProvider.addCustomProfile(context, "Work")
        TemplateProvider.setPattern(context, "Work", "150,150")
        TemplateProvider.setBrightness(context, "Work", 2)
        TemplateProvider.setFlashCount(context, "Work", 7)

        TemplateProvider.removeCustomProfile(context, "Work")

        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        assertFalse(prefs.contains("pattern_Work"))
        assertFalse(prefs.contains("brightness_Work"))
        assertFalse("flash_count_Work must be removed when profile is deleted", prefs.contains("flash_count_Work"))
    }

    @Test
    fun testHighPriorityNotificationFilterRespectedOnApi33() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("event_apps", true)
            .putBoolean("event_notification_high_priority", true)
            .apply()

        val appEntry = mock(AppEntryRepository::class.java)
        `when`(appEntry.getItemByPackage("com.example.chat"))
            .thenReturn(AppItem("Chat", "com.example.chat", true, "apps"))

        fun createRankingMap(importance: Int): NotificationListenerService.RankingMap {
            val map = mock(NotificationListenerService.RankingMap::class.java)
            doAnswer { invocation ->
                val ranking = invocation.getArgument<NotificationListenerService.Ranking>(1)
                val field = NotificationListenerService.Ranking::class.java.getDeclaredField("mImportance")
                field.isAccessible = true
                field.setInt(ranking, importance)
                true
            }.`when`(map).getRanking(eq("key_1"), any(NotificationListenerService.Ranking::class.java))
            return map
        }

        val sbn = mock(StatusBarNotification::class.java)
        val notif = Notification().apply { flags = Notification.FLAG_AUTO_CANCEL }
        `when`(sbn.packageName).thenReturn("com.example.chat")
        `when`(sbn.key).thenReturn("key_1")
        `when`(sbn.isClearable).thenReturn(true)
        `when`(sbn.isOngoing).thenReturn(false)
        `when`(sbn.notification).thenReturn(notif)

        // High priority ON -> DEFAULT importance rejected, HIGH importance accepted
        val (defaultEligibleHighMode, _) = NotificationFilter.isNotificationEligible(
            context, sbn, appEntry, createRankingMap(NotificationManager.IMPORTANCE_DEFAULT), prefs
        )
        assertFalse("IMPORTANCE_DEFAULT should be filtered out when high priority mode is ON", defaultEligibleHighMode)

        val (highEligibleHighMode, _) = NotificationFilter.isNotificationEligible(
            context, sbn, appEntry, createRankingMap(NotificationManager.IMPORTANCE_HIGH), prefs
        )
        assertTrue("IMPORTANCE_HIGH should pass when high priority mode is ON", highEligibleHighMode)

        // High priority OFF -> DEFAULT importance accepted
        prefs.edit().putBoolean("event_notification_high_priority", false).apply()
        val (defaultEligibleNormalMode, _) = NotificationFilter.isNotificationEligible(
            context, sbn, appEntry, createRankingMap(NotificationManager.IMPORTANCE_DEFAULT), prefs
        )
        assertTrue("IMPORTANCE_DEFAULT should pass when high priority mode is OFF", defaultEligibleNormalMode)
    }

    @Test
    fun testMainActivityRevertsSwitchesWhenPermissionsDenied() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("onboarding_completed", true)
            .putBoolean("event_call", false)
            .putBoolean("event_sms", false)
            .apply()

        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val switchCalls = activity.findViewById<MaterialSwitch>(R.id.switch_calls)
        val switchSms = activity.findViewById<MaterialSwitch>(R.id.switch_sms)

        // Toggle calls ON without permission -> should stay false after denied callback
        switchCalls.isChecked = true
        activity.onRequestPermissionsResult(
            201,
            arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG),
            intArrayOf(PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_DENIED)
        )
        assertFalse("Calls switch should revert to OFF when permission is denied", switchCalls.isChecked)
        assertFalse("event_call preference should remain false when permission is denied", prefs.getBoolean("event_call", false))

        // Toggle SMS ON without permission -> should stay false after denied callback
        switchSms.isChecked = true
        activity.onRequestPermissionsResult(
            202,
            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS),
            intArrayOf(PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_DENIED)
        )
        assertFalse("SMS switch should revert to OFF when permission is denied", switchSms.isChecked)
        assertFalse("event_sms preference should remain false when permission is denied", prefs.getBoolean("event_sms", false))
    }

    @Test
    fun testSettingsContactsRowClickAndThemeDialogLifecycle() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("onboarding_completed", true)
            .putBoolean("settings_all", false)
            .putBoolean("settings_contacts", false)
            .apply()

        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()

        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, SettingsPreferenceFragment(), "SETTINGS")
            .addToBackStack("SETTINGS")
            .commit()
        activity.supportFragmentManager.executePendingTransactions()

        val rowAll = activity.findViewById<View>(R.id.row_contacts_all)
        val radioAll = activity.findViewById<RadioButton>(R.id.radio_contacts_all)
        rowAll.performClick()
        assertTrue(radioAll.isChecked)
        assertTrue(prefs.getBoolean("settings_all", false))

        // Show AlertDialogThemeSelector and pause activity -> must not throw IllegalStateException
        val dialog = AlertDialogThemeSelector()
        dialog.show(activity.supportFragmentManager, "theme_test")
        activity.supportFragmentManager.executePendingTransactions()
        assertEquals(true, dialog.isCancelable)
        controller.pause()
        controller.resume()

        // Selecting a theme option must remove the DialogFragment before applying the theme so it never reopens on recreate
        val alertDialog = dialog.dialog as androidx.appcompat.app.AlertDialog
        alertDialog.listView.performItemClick(alertDialog.listView.getChildAt(0), 0, 0)
        assertEquals(0, prefs.getInt("settings_theme", -1))
        assertEquals(null, activity.supportFragmentManager.findFragmentByTag("theme_test"))
    }
}
