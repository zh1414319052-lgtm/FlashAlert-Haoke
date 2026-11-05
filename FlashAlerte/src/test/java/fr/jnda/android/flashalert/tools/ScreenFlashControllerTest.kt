package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.*
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

class ScreenFlashControllerTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        `when`(mockContext.getSharedPreferences(any(), anyInt())).thenReturn(mockPrefs)
    }

    @Test
    fun testIsInfiniteFlashRunningFalseWhenIdle() {
        assertFalse(ScreenFlashController.isInfiniteFlashRunning())
    }

    @Test
    fun testGetEventColorCustomAndDefaults() {
        `when`(mockPrefs.getString(eq("pref_screen_flash_color_calls"), any())).thenReturn("#FF1744")
        `when`(mockPrefs.getString(eq("pref_screen_flash_color_sms"), any())).thenReturn("#00E5FF")
        `when`(mockPrefs.getString(eq("pref_screen_flash_color_apps"), any())).thenReturn("#FFD600")

        val callColor = ScreenFlashController.getEventColor(mockContext, "call")
        val smsColor = ScreenFlashController.getEventColor(mockContext, "sms")
        val appsColor = ScreenFlashController.getEventColor(mockContext, "apps")

        assertEquals(Color.parseColor("#FF1744"), callColor)
        assertEquals(Color.parseColor("#00E5FF"), smsColor)
        assertEquals(Color.parseColor("#FFD600"), appsColor)
    }

    @Test
    fun testModeSelectionLogic() {
        `when`(mockPrefs.getString(eq("pref_screen_flash_mode"), any())).thenReturn("screen")
        assertTrue(ScreenFlashController.shouldFlashScreen(mockContext))
        assertFalse(ScreenFlashController.shouldFlashCamera(mockContext))

        `when`(mockPrefs.getString(eq("pref_screen_flash_mode"), any())).thenReturn("camera")
        assertFalse(ScreenFlashController.shouldFlashScreen(mockContext))
        assertTrue(ScreenFlashController.shouldFlashCamera(mockContext))

        `when`(mockPrefs.getString(eq("pref_screen_flash_mode"), any())).thenReturn("both")
        assertTrue(ScreenFlashController.shouldFlashScreen(mockContext))
        assertTrue(ScreenFlashController.shouldFlashCamera(mockContext))
    }
}
