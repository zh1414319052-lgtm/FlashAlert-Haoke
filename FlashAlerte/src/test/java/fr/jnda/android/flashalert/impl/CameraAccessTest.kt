package fr.jnda.android.flashalert.impl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraAccessTest {

    @Test
    fun testCallPatternIntegrity() {
        val callPattern = call
        assertTrue("Call pattern should not be empty", callPattern.isNotEmpty())
        assertEquals(2, callPattern.size)
        assertArrayEquals(arrayOf(500L, 500L), callPattern)
    }

    @Test
    fun testSmsPatternIntegrity() {
        val smsPattern = sms
        assertTrue("SMS pattern should not be empty", smsPattern.isNotEmpty())
        assertEquals(4, smsPattern.size)
        assertArrayEquals(arrayOf(100L, 50L, 100L, 500L), smsPattern)
    }

    @Test
    fun testDefaultPatternIntegrity() {
        val defaultPattern = default
        assertTrue("Default pattern should not be empty", defaultPattern.isNotEmpty())
        assertEquals(2, defaultPattern.size)
        assertArrayEquals(arrayOf(250L, 250L), defaultPattern)
    }
}
