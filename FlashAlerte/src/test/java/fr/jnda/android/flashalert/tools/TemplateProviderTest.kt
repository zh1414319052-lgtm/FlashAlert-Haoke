package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anySet
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class TemplateProviderTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockEditor = mock(SharedPreferences.Editor::class.java)

        `when`(mockContext.packageName).thenReturn("fr.jnda.android.flashalert")
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor)
        `when`(mockEditor.putInt(anyString(), anyInt())).thenReturn(mockEditor)
        `when`(mockEditor.putStringSet(anyString(), anySet())).thenReturn(mockEditor)
        `when`(mockEditor.remove(anyString())).thenReturn(mockEditor)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
    }

    @Test
    fun testArrayToString() {
        val pattern = arrayOf(200L, 200L, 500L, 200L)
        val stringResult = TemplateProvider.arrayToString(pattern)
        assertEquals("200,200,500,200", stringResult)
    }

    @Test
    fun testStringToArrayValid() {
        val defaultPattern = arrayOf(100L, 100L)
        val parsed = TemplateProvider.stringToArray("300, 300, 600, 100", defaultPattern)
        assertArrayEquals(arrayOf(300L, 300L, 600L, 100L), parsed)
    }

    @Test
    fun testStringToArrayInvalidFallback() {
        val defaultPattern = arrayOf(100L, 100L)
        val parsed = TemplateProvider.stringToArray("invalid, pattern, format", defaultPattern)
        assertArrayEquals(defaultPattern, parsed)
    }

    @Test
    fun testDefaultFlashCount() {
        `when`(mockPrefs.getInt(eq("flash_count_call"), anyInt())).thenAnswer { invocation -> invocation.arguments[1] as Int }
        `when`(mockPrefs.getInt(eq("flash_count_sms"), anyInt())).thenAnswer { invocation -> invocation.arguments[1] as Int }

        // Calls default to 0 (infinite)
        val callCount = TemplateProvider.getFlashCount(mockContext, "call")
        assertEquals(0, callCount)

        // SMS default to 3
        val smsCount = TemplateProvider.getFlashCount(mockContext, "sms")
        assertEquals(3, smsCount)
    }

    @Test
    fun testSetAndGetBrightness() {
        `when`(mockPrefs.getInt(eq("brightness_call"), anyInt())).thenReturn(5)

        TemplateProvider.setBrightness(mockContext, "call", 5)
        verify(mockEditor).putInt("brightness_call", 5)

        val brightness = TemplateProvider.getBrightness(mockContext, "call")
        assertEquals(5, brightness)
    }

    @Test
    fun testSetAndGetPattern() {
        `when`(mockPrefs.getString(eq("pattern_call"), anyString())).thenReturn("500,500")

        TemplateProvider.setPattern(mockContext, "call", "500,500")
        verify(mockEditor).putString("pattern_call", "500,500")

        val pattern = TemplateProvider.getPattern(mockContext, "call")
        assertArrayEquals(arrayOf(500L, 500L), pattern)
    }

    @Test
    fun testCustomProfilesManagement() {
        val initialProfiles = setOf("custom1", "custom2")
        `when`(mockPrefs.getStringSet(eq("custom_profiles"), anySet())).thenReturn(initialProfiles)

        val profiles = TemplateProvider.getCustomProfiles(mockContext)
        assertEquals(2, profiles.size)
        assertTrue(profiles.contains("custom1"))

        TemplateProvider.addCustomProfile(mockContext, "custom3")
        verify(mockEditor).putStringSet(eq("custom_profiles"), anySet())

        TemplateProvider.removeCustomProfile(mockContext, "custom1")
        verify(mockEditor).remove("pattern_custom1")
        verify(mockEditor).remove("brightness_custom1")
    }

    @Test
    fun testGetMaxBrightness() {
        val maxBrightness = TemplateProvider.getMaxBrightness(mockContext)
        assertNotNull(maxBrightness)
    }
}
