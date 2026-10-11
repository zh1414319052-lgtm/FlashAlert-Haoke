package fr.jnda.android.flashalert.tools

import android.app.Notification
import android.content.Context
import android.content.SharedPreferences
import android.service.notification.StatusBarNotification
import fr.jnda.android.flashalert.db.AppEntryRepository
import fr.jnda.android.flashalert.poko.AppItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

class NotificationFilterTest {

    private lateinit var appEntryRepository: AppEntryRepository
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockContext: Context

    @Before
    fun setUp() {
        appEntryRepository = mock(AppEntryRepository::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockContext = mock(Context::class.java)

        `when`(mockContext.packageName).thenReturn("fr.jnda.android.flashalert")
        `when`(mockPrefs.getBoolean(org.mockito.ArgumentMatchers.eq("event_apps"), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn(true)
    }

    private fun mockSbn(
        packageName: String,
        flags: Int,
        isClearable: Boolean,
        isOngoing: Boolean,
        category: String? = null
    ): StatusBarNotification {
        val sbn = mock(StatusBarNotification::class.java)
        val notification = mock(Notification::class.java)

        `when`(sbn.packageName).thenReturn(packageName)
        `when`(sbn.isClearable).thenReturn(isClearable)
        `when`(sbn.isOngoing).thenReturn(isOngoing)

        notification.flags = flags
        notification.category = category
        `when`(sbn.notification).thenReturn(notification)

        return sbn
    }

    @Test
    fun testOngoingNotificationExcluded() = runBlocking {
        val sbn = mockSbn(
            packageName = "com.example.music",
            flags = 0,
            isClearable = false,
            isOngoing = true
        )

        val (eligible, _) = NotificationFilter.isNotificationEligible(
            mockContext,
            sbn,
            appEntryRepository,
            null,
            mockPrefs
        )
        assertFalse(eligible)
    }

    @Test
    fun testSelectedAppEligible() = runBlocking {
        val sbn = mockSbn(
            packageName = "org.thoughtcrime.securesms",
            flags = 0,
            isClearable = true,
            isOngoing = false
        )

        `when`(appEntryRepository.getItemByPackage("org.thoughtcrime.securesms"))
            .thenReturn(AppItem("Signal", "org.thoughtcrime.securesms", true, "custom_profile"))

        val (eligible, profileId) = NotificationFilter.isNotificationEligible(
            mockContext,
            sbn,
            appEntryRepository,
            null,
            mockPrefs
        )
        assertTrue(eligible)
        assertEquals("custom_profile", profileId)
    }

    @Test
    fun testAppsDisabledReturnsFalse() = runBlocking {
        val sbn = mockSbn(
            packageName = "org.thoughtcrime.securesms",
            flags = 0,
            isClearable = true,
            isOngoing = false
        )

        `when`(mockPrefs.getBoolean(org.mockito.ArgumentMatchers.eq("event_apps"), org.mockito.ArgumentMatchers.anyBoolean()))
            .thenReturn(false)

        val (eligible, _) = NotificationFilter.isNotificationEligible(
            mockContext,
            sbn,
            appEntryRepository,
            null,
            mockPrefs
        )
        assertFalse(eligible)
    }
}
