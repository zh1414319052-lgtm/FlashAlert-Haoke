package fr.jnda.android.flashalert.ui

import android.content.Intent
import android.net.Uri
import android.widget.Button
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import fr.jnda.android.flashalert.R

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InformationsTest {

    @Test
    fun testInformationsActivityCreation() {
        val controller = Robolectric.buildActivity(Informations::class.java).create().start().resume()
        val activity = controller.get()
        assertNotNull(activity)
    }

    @Test
    fun testReportBugButtonClick() {
        val activity = Robolectric.buildActivity(Informations::class.java).create().start().resume().get()
        val btnReportBug = activity.findViewById<Button>(R.id.btn_report_bug)
        assertNotNull(btnReportBug)
        btnReportBug.performClick()

        val expectedIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gitlab.com/jnda/FlashAlert/-/issues"))
        val actualIntent = shadowOf(activity).nextStartedActivity
        assertNotNull(actualIntent)
        assertEquals(expectedIntent.action, actualIntent.action)
        assertEquals(expectedIntent.data, actualIntent.data)
    }

    @Test
    fun testDonateButtonClick() {
        val activity = Robolectric.buildActivity(Informations::class.java).create().start().resume().get()
        val btnDonate = activity.findViewById<Button>(R.id.btn_donate)
        assertNotNull(btnDonate)
        btnDonate.performClick()

        val expectedIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://liberapay.com/jonda/donate"))
        val actualIntent = shadowOf(activity).nextStartedActivity
        assertNotNull(actualIntent)
        assertEquals(expectedIntent.action, actualIntent.action)
        assertEquals(expectedIntent.data, actualIntent.data)
    }
}
