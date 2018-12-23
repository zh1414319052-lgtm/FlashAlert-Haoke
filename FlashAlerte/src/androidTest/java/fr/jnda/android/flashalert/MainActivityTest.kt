package fr.jnda.android.flashalert


import android.view.View
import android.view.ViewGroup
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.filters.LargeTest
import androidx.test.rule.ActivityTestRule
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.AndroidJUnit4
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.allOf
import org.hamcrest.TypeSafeMatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tools.fastlane.screengrab.locale.LocaleTestRule
import org.junit.ClassRule
import org.junit.runners.JUnit4
import tools.fastlane.screengrab.Screengrab


@RunWith(JUnit4::class)
class MainActivityTest {


    @Rule
    @JvmField
    var mActivityTestRule = ActivityTestRule(MainActivity::class.java)

    @Rule
    @JvmField
    var mGrantPermissionRule =
            GrantPermissionRule.grant(
                    "android.permission.RECEIVE_SMS",
                    "android.permission.READ_CONTACTS",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.RECEIVE_MMS",
                    "android.permission.CAMERA",
                    "android.permission.READ_PHONE_STATE",
                    "android.permission.WRITE_EXTERNAL_STORAGE")!!

    @Test
    fun mainActivityTest() {
        Screengrab.screenshot("test")
        val linearLayout = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        1),
                        isDisplayed()))
        linearLayout.perform(click())

        val linearLayout2 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        1),
                        isDisplayed()))
        linearLayout2.perform(click())

        val linearLayout3 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        2),
                        isDisplayed()))
        linearLayout3.perform(click())

        val linearLayout4 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        2),
                        isDisplayed()))
        linearLayout4.perform(click())

        val linearLayout5 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        4),
                        isDisplayed()))
        linearLayout5.perform(click())

        val linearLayout6 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        4),
                        isDisplayed()))
        linearLayout6.perform(click())


        val linearLayout9 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        5),
                        isDisplayed()))
        linearLayout9.perform(click())

        val linearLayout10 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        5),
                        isDisplayed()))
        linearLayout10.perform(click())

        val linearLayout11 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        7),
                        isDisplayed()))
        linearLayout11.perform(click())

        val linearLayout12 = onView(
                allOf(childAtPosition(
                        allOf(withId(R.id.recycler_view),
                                childAtPosition(
                                        withClassName(`is`("android.widget.FrameLayout")),
                                        0)),
                        7),
                        isDisplayed()))
        linearLayout12.perform(click())
    }

    private fun childAtPosition(
            parentMatcher: Matcher<View>, position: Int): Matcher<View> {

        return object : TypeSafeMatcher<View>() {
            override fun describeTo(description: Description) {
                description.appendText("Child at position $position in parent ")
                parentMatcher.describeTo(description)
            }

            public override fun matchesSafely(view: View): Boolean {
                val parent = view.parent
                return parent is ViewGroup && parentMatcher.matches(parent)
                        && view == parent.getChildAt(position)
            }
        }
    }
}
