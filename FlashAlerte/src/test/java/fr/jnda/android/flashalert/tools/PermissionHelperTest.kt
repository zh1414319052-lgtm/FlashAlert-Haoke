package fr.jnda.android.flashalert.tools

import android.Manifest
import android.app.Activity
import android.content.ContentResolver
import android.content.pm.PackageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class PermissionHelperTest {

    private lateinit var mockActivity: Activity
    private lateinit var mockContentResolver: ContentResolver

    @Before
    fun setUp() {
        mockActivity = mock(Activity::class.java)
        mockContentResolver = mock(ContentResolver::class.java)
        `when`(mockActivity.packageName).thenReturn("fr.jnda.android.flashalert")
        `when`(mockActivity.contentResolver).thenReturn(mockContentResolver)
    }

    @Test
    fun testCameraHasPermissionGranted() {
        `when`(mockActivity.checkPermission(eq(Manifest.permission.CAMERA), anyInt(), anyInt())).thenReturn(PackageManager.PERMISSION_GRANTED)
        val helper = PermissionHelper(mockActivity)
        assertTrue(helper.cameraHasPermission())
    }

    @Test
    fun testCameraHasPermissionDenied() {
        `when`(mockActivity.checkPermission(eq(Manifest.permission.CAMERA), anyInt(), anyInt())).thenReturn(PackageManager.PERMISSION_DENIED)
        val helper = PermissionHelper(mockActivity)
        assertFalse(helper.cameraHasPermission())
    }

    @Test
    fun testSmsHasPermissionDenied() {
        `when`(mockActivity.checkPermission(anyString(), anyInt(), anyInt())).thenReturn(PackageManager.PERMISSION_DENIED)
        val helper = PermissionHelper(mockActivity)
        assertFalse(helper.smsHasPermission())
    }

    @Test
    fun testCallHasPermissionDenied() {
        `when`(mockActivity.checkPermission(anyString(), anyInt(), anyInt())).thenReturn(PackageManager.PERMISSION_DENIED)
        val helper = PermissionHelper(mockActivity)
        assertFalse(helper.callHasPermission())
    }

    @Test
    fun testContactsHasPermissionDenied() {
        `when`(mockActivity.checkPermission(anyString(), anyInt(), anyInt())).thenReturn(PackageManager.PERMISSION_DENIED)
        val helper = PermissionHelper(mockActivity)
        assertFalse(helper.contactsHasPermission())
    }
}
