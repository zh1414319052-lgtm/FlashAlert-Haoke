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
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class NotificationServiceTest {

    private lateinit var appEntryRepository: AppEntryRepository
    private lateinit var notificationService: NotificationService
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockContext: Context

    @Before
    fun setUp() {
        appEntryRepository = mock(AppEntryRepository::class.java)
        notificationService = NotificationService()
        mockPrefs = mock(SharedPreferences::class.java)
        mockContext = mock(Context::class.java)

        try {
            val mContextField = NotificationService::class.java.getDeclaredField("mContext")
            mContextField.isAccessible = true
            mContextField.set(notificationService, mockContext)

            val preferenceManagerField = NotificationService::class.java.getDeclaredField("preferenceManager")
            preferenceManagerField.isAccessible = true
            preferenceManagerField.set(notificationService, mockPrefs)
            `when`(mockPrefs.getBoolean(org.mockito.ArgumentMatchers.eq("event_apps"), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn(true)
        } catch (e: Exception) {
            e.printStackTrace()
        }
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
    fun testEligibleStandardNotification() = runBlocking {
        val packageName = "com.whatsapp"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false
        )

        val appItem = AppItem("WhatsApp", packageName, true, "apps")
        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(appItem)

        val (eligible, profile) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertTrue("La notification standard WhatsApp devrait être admissible", eligible)
        assertEquals("apps", profile)
    }

    @Test
    fun testIneligibleOngoingNotification() = runBlocking {
        val packageName = "com.spotify"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT,
            isClearable = false,
            isOngoing = true
        )

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de lecteur de musique en arrière-plan ne devrait pas être admissible", eligible)
    }

    @Test
    fun testIneligibleUnselectedNotification() = runBlocking {
        val packageName = "com.twitter"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false
        )

        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(null)

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une application non cochée par l'utilisateur ne devrait pas flasher", eligible)
    }

    @Test
    fun testIneligibleStatusNotification() = runBlocking {
        val packageName = "com.weather"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = Notification.CATEGORY_STATUS
        )

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de catégorie STATUS ne devrait pas être admissible", eligible)
    }

    @Test
    fun testIneligibleProgressNotification() = runBlocking {
        val packageName = "com.downloader"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = Notification.CATEGORY_PROGRESS
        )

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de catégorie PROGRESS ne devrait pas être admissible", eligible)
    }

    @Test
    fun testIneligibleNavigationNotification() = runBlocking {
        val packageName = "com.google.android.apps.maps"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = "navigation"
        )

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de catégorie navigation ne devrait pas être admissible", eligible)
    }

    @Test
    fun testIneligibleLocationSharingNotification() = runBlocking {
        val packageName = "com.google.android.apps.maps"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = "location_sharing"
        )

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de catégorie location_sharing ne devrait pas être admissible", eligible)
    }

    @Test
    fun testIneligibleGroupSummaryNotification() = runBlocking {
        val packageName = "com.whatsapp"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false
        )

        val appItem = AppItem("WhatsApp", packageName, true, "apps")
        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(appItem)

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Un résumé de groupe ne devrait pas déclencher un flash", eligible)
    }

    @Test
    fun testIneligibleBubbleNotification() = runBlocking {
        val packageName = "com.facebook.orca"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_BUBBLE or Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false
        )

        val appItem = AppItem("Messenger", packageName, true, "apps")
        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(appItem)

        val (eligible, _) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertFalse("Une notification de bulle ne devrait pas déclencher un flash", eligible)
    }

    @Test
    fun testEligibleCallCategoryNotification() = runBlocking {
        val packageName = "com.skype.raider"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = Notification.CATEGORY_CALL
        )

        val appItem = AppItem("Skype", packageName, true, "call")
        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(appItem)

        val (eligible, profile) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertTrue("Une notification de catégorie CALL devrait être admissible", eligible)
        assertEquals("call", profile)
    }

    @Test
    fun testEligibleMessageCategoryNotification() = runBlocking {
        val packageName = "org.telegram.messenger"
        val sbn = mockSbn(
            packageName = packageName,
            flags = Notification.FLAG_AUTO_CANCEL,
            isClearable = true,
            isOngoing = false,
            category = Notification.CATEGORY_MESSAGE
        )

        val appItem = AppItem("Telegram", packageName, true, "sms")
        `when`(appEntryRepository.getItemByPackage(packageName)).thenReturn(appItem)

        val (eligible, profile) = notificationService.isNotificationEligible(sbn, appEntryRepository)
        assertTrue("Une notification de catégorie MESSAGE devrait être admissible", eligible)
        assertEquals("sms", profile)
    }

    @Test
    fun testContactAllowedNullOrEmpty() {
        assertFalse(notificationService.contactAllowed(null))
        assertFalse(notificationService.contactAllowed(""))
    }

    @Test
    fun testContactAllowedAllEnabled() {
        `when`(mockPrefs.getBoolean("settings_all", true)).thenReturn(true)
        assertTrue(notificationService.contactAllowed("Alice"))
    }

    @Test
    fun testContactAllowedDisabled() {
        `when`(mockPrefs.getBoolean("settings_all", true)).thenReturn(false)
        `when`(mockPrefs.getBoolean("settings_contacts", false)).thenReturn(false)
        assertFalse(notificationService.contactAllowed("Bob"))
    }
}
