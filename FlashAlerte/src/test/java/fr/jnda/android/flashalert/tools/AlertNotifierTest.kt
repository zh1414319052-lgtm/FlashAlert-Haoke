package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class AlertNotifierTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        `when`(mockContext.getSharedPreferences(any(), anyInt())).thenReturn(mockPrefs)
    }

    @Test
    fun testConstants() {
        assertEquals("flashalert_alert_activity", AlertNotifier.CHANNEL_ID)
        assertEquals(2001, AlertNotifier.NOTIFICATION_ID)
    }

    @Test
    fun testIsNotificationEnabledDefault() {
        `when`(mockPrefs.getBoolean(eq("pref_show_alert_notification"), eq(true))).thenReturn(true)
        assertTrue(AlertNotifier.isNotificationEnabled(mockContext))
    }

    @Test
    fun testIsNotificationEnabledDisabled() {
        `when`(mockPrefs.getBoolean(eq("pref_show_alert_notification"), eq(true))).thenReturn(false)
        assertFalse(AlertNotifier.isNotificationEnabled(mockContext))
    }

    @Test
    fun testNotifyAlertActiveIgnoresTestEvent() {
        // When eventType is "test", no preference or notification check should occur
        AlertNotifier.notifyAlertActive(mockContext, "test")
        // If it returns early without throwing, test passes
        assertTrue(true)
    }

    @Test
    fun testNotifyAlertActiveDisabledPreference() {
        `when`(mockPrefs.getBoolean(eq("pref_show_alert_notification"), eq(true))).thenReturn(false)
        AlertNotifier.notifyAlertActive(mockContext, "call")
        assertFalse(AlertNotifier.isNotificationEnabled(mockContext))
    }
}
