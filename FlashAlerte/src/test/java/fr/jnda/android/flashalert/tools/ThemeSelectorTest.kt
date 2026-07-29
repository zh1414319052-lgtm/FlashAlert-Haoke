package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class ThemeSelectorTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)

        `when`(mockContext.packageName).thenReturn("fr.jnda.android.flashalert")
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
    }

    @Test
    fun testGetThemeLight() {
        `when`(mockPrefs.getInt(anyString(), anyInt())).thenReturn(0)
        val mode = ThemeSelector.getTheme(mockContext)
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, mode)
    }

    @Test
    fun testGetThemeDark() {
        `when`(mockPrefs.getInt(anyString(), anyInt())).thenReturn(1)
        val mode = ThemeSelector.getTheme(mockContext)
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, mode)
    }

    @Test
    fun testGetThemeSystemDefault() {
        `when`(mockPrefs.getInt(anyString(), anyInt())).thenReturn(-1)
        val mode = ThemeSelector.getTheme(mockContext)
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, mode)
    }

    @Test
    fun testSetThemeExecution() {
        `when`(mockPrefs.getInt(anyString(), anyInt())).thenReturn(1)
        ThemeSelector.setTheme(mockContext)
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
    }
}
