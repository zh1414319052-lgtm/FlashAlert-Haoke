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
}
