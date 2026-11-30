package fr.jnda.android.flashalert.tools

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.db.AppSelectorDao
import fr.jnda.android.flashalert.poko.AppItem
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ConfigExporterImporterTest {

    private lateinit var context: Context
    private lateinit var mockDao: AppSelectorDao
    private lateinit var appEntryRepository: AppEntryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        mockDao = mock(AppSelectorDao::class.java)
        appEntryRepository = AppEntryRepository(mockDao)
    }

    @Test
    fun testExportJson() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putBoolean("isActivate", true)
            .putBoolean("event_call", false)
            .putInt("pref_reminder_delay", 15)
            .putString("pref_screen_flash_mode", "screen")
            .apply()

        val apps = listOf(
            AppItem("Signal", "org.thoughtcrime.securesms", true, "custom_1"),
            AppItem("WhatsApp", "com.whatsapp", false, null)
        )
        `when`(mockDao.getAppItem()).thenReturn(apps)

        val exportedJsonStr = ConfigExporter.exportJson(context, appEntryRepository)
        assertNotNull(exportedJsonStr)

        val root = JSONObject(exportedJsonStr)
        assertEquals(1, root.getInt("version"))
        assertTrue(root.has("preferences"))
        assertTrue(root.has("apps"))

        val prefsJson = root.getJSONObject("preferences")
        assertTrue(prefsJson.getBoolean("isActivate"))
        assertFalse(prefsJson.getBoolean("event_call"))
        assertEquals(15, prefsJson.getInt("pref_reminder_delay"))
        assertEquals("screen", prefsJson.getString("pref_screen_flash_mode"))

        val appsArray = root.getJSONArray("apps")
        assertEquals(2, appsArray.length())
        assertEquals("org.thoughtcrime.securesms", appsArray.getJSONObject(0).getString("packageId"))
        assertTrue(appsArray.getJSONObject(0).getBoolean("selected"))
        assertEquals("custom_1", appsArray.getJSONObject(0).getString("profileId"))
    }

    @Test
    fun testImportJson() = runBlocking {
        val jsonToImport = """
            {
                "version": 1,
                "appVersion": "3.0.0",
                "timestamp": 1690000000000,
                "preferences": {
                    "isActivate": true,
                    "event_call": true,
                    "pref_screen_flash_mode": "both"
                },
                "apps": [
                    {
                        "name": "Telegram",
                        "packageId": "org.telegram.messenger",
                        "selected": true,
                        "profileId": "vip"
                    }
                ]
            }
        """.trimIndent()

        val success = ConfigImporter.importJson(context, jsonToImport, appEntryRepository)
        assertTrue(success)

        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        assertTrue(prefs.getBoolean("isActivate", false))
        assertTrue(prefs.getBoolean("event_call", false))
        assertEquals("both", prefs.getString("pref_screen_flash_mode", null))
    }

    @Test
    fun testImportInvalidJson() = runBlocking {
        val invalidJson = "invalid { json"
        val success = ConfigImporter.importJson(context, invalidJson, appEntryRepository)
        assertFalse(success)
    }

    @Test
    fun testExportAndImportPreservesCustomProfilesAndUpsertsExistingApps() = runBlocking {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .clear()
            .putStringSet("custom_profiles", setOf("VIP", "Urgent"))
            .putString("pattern_VIP", "100,200")
            .putInt("flash_count_VIP", 5)
            .putLong("lastFlash", 123456789L)
            .apply()

        val existingApp = AppItem("Signal", "org.thoughtcrime.securesms", true, "VIP").apply { id = 42 }
        `when`(mockDao.getAppItem()).thenReturn(listOf(existingApp))
        `when`(mockDao.getAppItemByPackageId("org.thoughtcrime.securesms")).thenReturn(existingApp)

        val exportedJsonStr = ConfigExporter.exportJson(context, appEntryRepository)
        val root = JSONObject(exportedJsonStr)
        val prefsJson = root.getJSONObject("preferences")
        assertFalse("Transient lastFlash should not be exported", prefsJson.has("lastFlash"))
        assertTrue("custom_profiles StringSet must be exported", prefsJson.has("custom_profiles"))

        // Clear prefs and re-import
        prefs.edit().clear().apply()
        var insertedItem: AppItem? = null
        org.mockito.Mockito.doAnswer { invocation ->
            insertedItem = invocation.getArgument(0)
            null
        }.`when`(mockDao).insertApp(org.mockito.kotlin.any())

        val imported = ConfigImporter.importJson(context, exportedJsonStr, appEntryRepository)
        assertTrue(imported)
        assertEquals(setOf("VIP", "Urgent"), prefs.getStringSet("custom_profiles", emptySet()))
        assertEquals("100,200", prefs.getString("pattern_VIP", null))
        assertEquals(5, prefs.getInt("flash_count_VIP", -1))
        assertNotNull(insertedItem)
        assertEquals("Importing an existing app must preserve its primary key id to avoid duplicates", 42, insertedItem?.id)
    }
}
