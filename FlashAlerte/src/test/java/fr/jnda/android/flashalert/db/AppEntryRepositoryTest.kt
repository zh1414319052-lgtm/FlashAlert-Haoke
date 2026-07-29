package fr.jnda.android.flashalert.db

import fr.jnda.android.flashalert.poko.AppItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class AppEntryRepositoryTest {

    private lateinit var mockDao: AppSelectorDao
    private lateinit var repository: AppEntryRepository

    @Before
    fun setUp() {
        mockDao = mock(AppSelectorDao::class.java)
        repository = AppEntryRepository(mockDao)
    }

    @Test
    fun testGetAllApps() = runBlocking {
        val appList = listOf(
            AppItem("WhatsApp", "com.whatsapp", true, "apps"),
            AppItem("Telegram", "org.telegram.messenger", false, "sms")
        )
        `when`(mockDao.getAppItem()).thenReturn(appList)

        val result = repository.getAllApps()
        assertEquals(2, result.size)
        assertEquals("WhatsApp", result[0].name)
        assertEquals("Telegram", result[1].name)
    }

    @Test
    fun testGetItemByPackageFound() = runBlocking {
        val appItem = AppItem("Signal", "org.thoughtcrime.securesms", true, "sms")
        `when`(mockDao.getAppItemByPackageId("org.thoughtcrime.securesms")).thenReturn(appItem)

        val result = repository.getItemByPackage("org.thoughtcrime.securesms")
        assertNotNull(result)
        assertEquals("Signal", result?.name)
        assertEquals("sms", result?.profileId)
    }

    @Test
    fun testGetItemByPackageNotFound() = runBlocking {
        `when`(mockDao.getAppItemByPackageId("com.unknown")).thenReturn(null)

        val result = repository.getItemByPackage("com.unknown")
        assertNull(result)
    }

    @Test
    fun testInsertAppItem() = runBlocking {
        val appItem = AppItem("Viber", "com.viber.voip", true, "apps")
        repository.insertAppItem(appItem).join()

        verify(mockDao).insertApp(appItem)
    }

    @Test
    fun testDeleteAppItem() = runBlocking {
        val appItem = AppItem("Viber", "com.viber.voip", true, "apps")
        repository.deleteAppItem(appItem).join()

        verify(mockDao).deleteApp(appItem)
    }

    @Test
    fun testUpdateItemFromPackage() = runBlocking {
        repository.updateItemFromPackage("com.whatsapp", true).join()

        verify(mockDao).updateFromPackage("com.whatsapp", true)
    }

    @Test
    fun testUpdateProfileFromPackage() = runBlocking {
        repository.updateProfileFromPackage("com.whatsapp", "call").join()

        verify(mockDao).updateProfileFromPackage("com.whatsapp", "call")
    }
}
