package fr.jnda.android.flashalert.tools

import org.junit.Test

class FlashLogTest {

    @Test
    fun testLogMethodsFallbackSafelyWithoutContext() {
        // Warning and error logs should execute without throwing exceptions
        FlashLog.w("TestTag", "Warning log test")
        FlashLog.w("TestTag", "Warning exception test", Exception("Test warning"))
        FlashLog.e("TestTag", "Error log test")
        FlashLog.e("TestTag", "Error exception test", Exception("Test error"))

        // Debug and info logs fallback safely when FlashAlert.instance is null during tests
        FlashLog.d("TestTag", "Debug log test")
        FlashLog.d("TestTag", "Debug exception test", Exception("Test debug"))
        FlashLog.i("TestTag", "Info log test")
        FlashLog.i("TestTag", "Info exception test", Exception("Test info"))
    }
}
