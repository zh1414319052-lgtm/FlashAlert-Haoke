package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.any
import org.mockito.Mockito.isNull
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class DeviceControllerTest {

    private lateinit var mockContext: Context
    private lateinit var mockBatteryManager: BatteryManager
    private lateinit var mockIntent: Intent

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockBatteryManager = mock(BatteryManager::class.java)
        mockIntent = mock(Intent::class.java)
        
        `when`(mockContext.getSystemService(Context.BATTERY_SERVICE)).thenReturn(mockBatteryManager)
        `when`(mockContext.registerReceiver(isNull(), any(IntentFilter::class.java))).thenReturn(mockIntent)
    }

    @Test
    fun testIsBatteryLowCharging() {
        `when`(mockBatteryManager.isCharging).thenReturn(true)
        `when`(mockBatteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).thenReturn(10)
        
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)).thenReturn(BatteryManager.BATTERY_STATUS_CHARGING)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)).thenReturn(10)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)).thenReturn(100)

        val result = DeviceController.isBatteryLow(mockContext, 15)
        assertFalse(result)
    }

    @Test
    fun testIsBatteryLowNotChargingLow() {
        `when`(mockBatteryManager.isCharging).thenReturn(false)
        `when`(mockBatteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).thenReturn(10)
        
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)).thenReturn(BatteryManager.BATTERY_STATUS_DISCHARGING)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)).thenReturn(10)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)).thenReturn(100)

        val result = DeviceController.isBatteryLow(mockContext, 15)
        assertTrue(result)
    }

    @Test
    fun testIsBatteryLowNotChargingHigh() {
        `when`(mockBatteryManager.isCharging).thenReturn(false)
        `when`(mockBatteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).thenReturn(80)
        
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)).thenReturn(BatteryManager.BATTERY_STATUS_DISCHARGING)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)).thenReturn(80)
        `when`(mockIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)).thenReturn(100)

        val result = DeviceController.isBatteryLow(mockContext, 15)
        assertFalse(result)
    }

    @Test
    fun testQuietHoursCrossingMidnight() {
        // Quiet hours: 23:30 to 06:30
        assertTrue("23:45 should be in quiet hours", DeviceController.isTimeInQuietHours(23, 45, 23, 30, 6, 30))
        assertTrue("02:15 should be in quiet hours", DeviceController.isTimeInQuietHours(2, 15, 23, 30, 6, 30))
        assertFalse("10:00 should NOT be in quiet hours", DeviceController.isTimeInQuietHours(10, 0, 23, 30, 6, 30))
    }

    @Test
    fun testQuietHoursSameStartEnd() {
        // Quiet hours: 12:00 to 12:00
        assertFalse("Same start/end should return false", DeviceController.isTimeInQuietHours(12, 0, 12, 0, 12, 0))
    }

    @Test
    fun testQuietHoursNormalDay() {
        // Quiet hours: 13:00 to 15:00
        assertTrue("14:00 should be in quiet hours", DeviceController.isTimeInQuietHours(14, 0, 13, 0, 15, 0))
        assertFalse("16:00 should NOT be in quiet hours", DeviceController.isTimeInQuietHours(16, 0, 13, 0, 15, 0))
    }
}
