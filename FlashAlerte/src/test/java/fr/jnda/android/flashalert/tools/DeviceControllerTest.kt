package fr.jnda.android.flashalert.tools

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceControllerTest {

    @Test
    fun testQuietHoursSameStartAndEnd() {
        val inQuiet = DeviceController.isTimeInQuietHours(
            currentHour = 12, currentMinute = 0,
            startHour = 10, startMinute = 0,
            endHour = 10, endMinute = 0
        )
        assertFalse("Même heure début et fin => pas dans les heures calmes", inQuiet)
    }

    @Test
    fun testQuietHoursDaytimeRange() {
        val startH = 8
        val startM = 0
        val endH = 18
        val endM = 0

        assertTrue(
            "12:00 est dans la plage 08:00 - 18:00",
            DeviceController.isTimeInQuietHours(12, 0, startH, startM, endH, endM)
        )

        assertFalse(
            "07:59 est avant 08:00",
            DeviceController.isTimeInQuietHours(7, 59, startH, startM, endH, endM)
        )

        assertFalse(
            "18:00 est la limite de fin exclusive",
            DeviceController.isTimeInQuietHours(18, 0, startH, startM, endH, endM)
        )
    }

    @Test
    fun testQuietHoursOvernightRange() {
        val startH = 22
        val startM = 30
        val endH = 6
        val endM = 30

        assertTrue(
            "23:00 est dans la plage nuit 22:30 - 06:30",
            DeviceController.isTimeInQuietHours(23, 0, startH, startM, endH, endM)
        )

        assertTrue(
            "00:00 (minuit) est dans la plage nuit 22:30 - 06:30",
            DeviceController.isTimeInQuietHours(0, 0, startH, startM, endH, endM)
        )

        assertTrue(
            "06:15 est dans la plage nuit 22:30 - 06:30",
            DeviceController.isTimeInQuietHours(6, 15, startH, startM, endH, endM)
        )

        assertFalse(
            "22:15 est avant 22:30",
            DeviceController.isTimeInQuietHours(22, 15, startH, startM, endH, endM)
        )

        assertFalse(
            "07:00 est après 06:30",
            DeviceController.isTimeInQuietHours(7, 0, startH, startM, endH, endM)
        )
    }
}
