package fr.jnda.android.flashalert.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FlashAlertControlWidgetTest {

    private lateinit var context: Context
    private lateinit var widget: FlashAlertControlWidget

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        widget = FlashAlertControlWidget()
    }

    @Test
    fun testToggleMaster() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putBoolean("isActivate", false) }

        val intent = Intent(FlashAlertControlWidget.ACTION_TOGGLE_MASTER)
        widget.onReceive(context, intent)

        assertTrue(prefs.getBoolean("isActivate", false))

        widget.onReceive(context, intent)
        assertFalse(prefs.getBoolean("isActivate", false))
    }

    @Test
    fun testToggleCalls() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putBoolean("event_call", false) }

        val intent = Intent(FlashAlertControlWidget.ACTION_TOGGLE_CALLS)
        widget.onReceive(context, intent)

        assertTrue(prefs.getBoolean("event_call", false))

        widget.onReceive(context, intent)
        assertFalse(prefs.getBoolean("event_call", false))
    }

    @Test
    fun testToggleSms() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putBoolean("event_sms", false) }

        val intent = Intent(FlashAlertControlWidget.ACTION_TOGGLE_SMS)
        widget.onReceive(context, intent)

        assertTrue(prefs.getBoolean("event_sms", false))

        widget.onReceive(context, intent)
        assertFalse(prefs.getBoolean("event_sms", false))
    }

    @Test
    fun testToggleApps() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putBoolean("event_apps", true) }

        val intent = Intent(FlashAlertControlWidget.ACTION_TOGGLE_APPS)
        widget.onReceive(context, intent)

        assertFalse(prefs.getBoolean("event_apps", true))

        widget.onReceive(context, intent)
        assertTrue(prefs.getBoolean("event_apps", true))
    }

    @Test
    fun testOnUpdateRunsSuccessfully() {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowAppWidgetManager = org.robolectric.Shadows.shadowOf(appWidgetManager)
        val widgetId = shadowAppWidgetManager.createWidget(FlashAlertControlWidget::class.java, fr.jnda.android.flashalert.R.layout.widget_flash_alert_control)
        widget.onUpdate(context, appWidgetManager, intArrayOf(widgetId))
        val views = shadowAppWidgetManager.getViewFor(widgetId)
        org.junit.Assert.assertNotNull(views)
    }
}
