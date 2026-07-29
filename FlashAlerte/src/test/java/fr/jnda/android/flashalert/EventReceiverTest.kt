package fr.jnda.android.flashalert

import android.content.Intent
import org.junit.Assert.assertNotNull
import org.junit.Test

class EventReceiverTest {

    @Test
    fun testEventReceiverInstantiation() {
        val receiver = EventReceiver()
        assertNotNull(receiver)
    }
}
