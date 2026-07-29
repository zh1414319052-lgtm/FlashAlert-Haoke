package fr.jnda.android.flashalert.tools

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

class CompassInfoTest {

    private lateinit var mockCallback: DeviceController.DeviceControllerCallBack
    private lateinit var compassInfo: CompassInfo

    @Before
    fun setUp() {
        mockCallback = mock(DeviceController.DeviceControllerCallBack::class.java)
        compassInfo = CompassInfo(mockCallback)
    }

    @Test
    fun testFlatEnoughTriggersCallback() {
        val result = compassInfo.flatEnough()
        verify(mockCallback).onSensorEvent()
        // Default initial tilt and pitch are 0.0, so flatEnough() should return true
        assertTrue("Device flat with 0 pitch/tilt should return true", result)
    }

    @Test
    fun testAccuracyChangedNoOp() {
        compassInfo.onAccuracyChanged(null, 0)
        compassInfo.onFlushCompleted(null)
    }
}
