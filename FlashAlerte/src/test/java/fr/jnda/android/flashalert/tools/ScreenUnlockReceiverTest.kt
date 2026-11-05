package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.Intent
import fr.jnda.android.flashalert.impl.CameraAccess
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock

class ScreenUnlockReceiverTest {

    private lateinit var mockContext: Context
    private lateinit var receiver: ScreenUnlockReceiver

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        receiver = ScreenUnlockReceiver()
    }

    @Test
    fun testNothingRunningMeansNoInfiniteFlash() {
        assertFalse(CameraAccess.isInfiniteFlashRunning())
    }

    @Test
    fun testStopInfiniteFlashDoesNothingWhenIdle() {
        assertFalse(CameraAccess.stopInfiniteFlashIfRunning(mockContext))
        assertFalse(CameraAccess.stopInfiniteFlashIfRunning(mockContext, ignoreGracePeriod = true))
    }

    @Test
    fun testOnReceiveUserPresentWhenIdleDoesNotThrow() {
        receiver.onReceive(mockContext, Intent(Intent.ACTION_USER_PRESENT))
        assertFalse(CameraAccess.isInfiniteFlashRunning())
    }

    @Test
    fun testOnReceiveIgnoresOtherActions() {
        receiver.onReceive(mockContext, Intent(Intent.ACTION_SCREEN_ON))
        receiver.onReceive(mockContext, Intent(Intent.ACTION_SCREEN_OFF))
        receiver.onReceive(mockContext, null)
        assertFalse(CameraAccess.isInfiniteFlashRunning())
    }
}
