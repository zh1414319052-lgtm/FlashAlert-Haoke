package fr.jnda.android.flashalert.ui.onboarding

import android.widget.Button
import androidx.preference.PreferenceManager
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import fr.jnda.android.flashalert.R

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OnboardingActivityTest {

    @Test
    fun testOnboardingActivityCreation() {
        val controller = Robolectric.buildActivity(OnboardingActivity::class.java).create().start().resume()
        val activity = controller.get()
        assertNotNull(activity)
    }

    @Test
    fun testSkipFlow() {
        val activity = Robolectric.buildActivity(OnboardingActivity::class.java).create().start().resume().get()
        val btnSkip = activity.findViewById<Button>(R.id.btn_skip)
        assertNotNull(btnSkip)

        btnSkip.performClick()

        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        assertTrue("onboarding_completed preference should be true after skipping onboarding", prefs.getBoolean("onboarding_completed", false))
        assertTrue(activity.isFinishing)
    }

    @Test
    fun testNextFlow() {
        val activity = Robolectric.buildActivity(OnboardingActivity::class.java).create().start().resume().get()
        val btnNext = activity.findViewById<Button>(R.id.btn_next)
        val btnFinish = activity.findViewById<Button>(R.id.btn_finish)
        assertNotNull(btnNext)
        assertNotNull(btnFinish)

        // Advance pages
        activity.findViewById<androidx.viewpager2.widget.ViewPager2>(R.id.view_pager).currentItem = 2

        btnFinish.performClick()

        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        assertTrue("onboarding_completed preference should be true after finishing onboarding", prefs.getBoolean("onboarding_completed", false))
        assertTrue(activity.isFinishing)
    }
}
