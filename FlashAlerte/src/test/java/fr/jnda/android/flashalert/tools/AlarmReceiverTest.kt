package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.Intent
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class AlarmReceiverTest {

    private lateinit var mockContext: Context
    private lateinit var receiver: AlarmReceiver

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        `when`(mockContext.packageName).thenReturn("fr.jnda.android.flashalert")
        receiver = AlarmReceiver()
    }

    @Test
    fun testOnReceiveWithCheckRemindersAction() {
        val intent = Intent("fr.jnda.android.flashalert.CHECK_REMINDERS")
        receiver.onReceive(mockContext, intent)
    }

    @Test
    fun testOnReceiveWithOtherAction() {
        val intent = Intent("android.intent.action.BOOT_COMPLETED")
        receiver.onReceive(mockContext, intent)
    }
}
