package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.safetykeyboard.ui.components.GlassTabBar
import app.safetykeyboard.ui.components.Tab
import app.safetykeyboard.ui.components.rememberBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tap a tab, or slide along the bar until the drop is where you want it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class TabBarTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var tab by mutableStateOf(Tab.Home)
    private val chosen = mutableListOf<Tab>()

    private fun show(still: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        rule.setContent {
            Frame(still = still) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
                        GlassTabBar(rememberBackdrop(), tab, {
                            chosen += it
                            tab = it
                        })
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun place(tab: Tab): Rect = rule.onNodeWithText(tab.label).fetchSemanticsNode().boundsInRoot

    /** A finger that takes a third of a second for it. [up] is how far it wanders off, in dp. */
    private fun slide(from: Tab, to: Offset, up: Int = 0, lift: Boolean = true) {
        val start = place(from).center
        rule.onRoot().performTouchInput {
            down(start)
            for (i in 1..20) moveTo(start + (to - start) * (i / 20f) - Offset(0f, up.dp.toPx() * i / 20))
            if (lift) up()
        }
        rule.waitForIdle()
    }

    @Test
    fun aTapOpensATab() {
        show()
        rule.onNodeWithText("Help").performClick()
        assertEquals(listOf(Tab.Help), chosen)
        rule.onNodeWithText("Help").assertIsSelected()
        rule.onNodeWithText("Home").assertIsNotSelected()
    }

    @Test
    fun aSlideOpensTheTabItEndsOn_andNoneOnTheWay() {
        show()
        rule.mainClock.autoAdvance = false   // held water never lies still, so the screen is never idle
        slide(Tab.Home, place(Tab.Help).center, lift = false)
        assertEquals("still held", emptyList<Tab>(), chosen)
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf(Tab.Help), chosen)
    }

    @Test
    fun itSnapsToTheNearestTab() {
        show()
        val (people, help) = place(Tab.People).center to place(Tab.Help).center
        slide(Tab.Home, people + (help - people) * .4f)
        assertEquals(listOf(Tab.People), chosen)
        slide(Tab.People, people + (help - people) * .6f)
        assertEquals(listOf(Tab.People, Tab.Help), chosen)
    }

    @Test
    fun pastTheLastTabIsTheLastTab() {
        show()
        slide(Tab.Home, Offset(rule.onRoot().fetchSemanticsNode().boundsInRoot.right - 1, place(Tab.Home).center.y))
        assertEquals(listOf(Tab.Settings), chosen)
    }

    @Test
    fun aFingerThatLeavesTheBarChangesItsMind() {
        show()
        slide(Tab.Home, place(Tab.Help).center, up = 200)
        assertEquals(emptyList<Tab>(), chosen)
        rule.onNodeWithText("Home").assertIsSelected()
        slide(Tab.Home, place(Tab.Help).center, up = 30)   // a thumb does not move in a straight line
        assertEquals(listOf(Tab.Help), chosen)
    }

    @Test
    fun aSlideBackToWhereItStartedChangesNothing() {
        show()
        val (home, help) = place(Tab.Home).center to place(Tab.Help).center
        rule.onRoot().performTouchInput {
            down(home)
            for (i in 1..10) moveTo(home + (help - home) * (i / 10f))
            for (i in 1..10) moveTo(help + (home - help) * (i / 10f))
            up()
        }
        rule.waitForIdle()
        assertEquals(emptyList<Tab>(), chosen)
    }

    /** Press and hold a tab, then slide on: the drop comes to the finger first. */
    @Test
    fun aFingerThatRestsOnAnotherTabPicksTheDropUp() {
        show()
        val people = place(Tab.People).center
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { down(people) }
        rule.mainClock.advanceTimeBy(400)
        assertEquals("not before it is let go", emptyList<Tab>(), chosen)
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals("once, and not again as a tap", listOf(Tab.People), chosen)
    }

    @Test
    fun itFollowsTheFingerFromRightToLeftToo() {
        show(direction = LayoutDirection.Rtl)
        assertTrue("the first tab is on the right", place(Tab.Home).left > place(Tab.Settings).left)
        slide(Tab.Home, place(Tab.Help).center)
        assertEquals(listOf(Tab.Help), chosen)
    }

    @Test
    fun itWorksWithAnimationsOff() {
        show(still = true)
        slide(Tab.Home, place(Tab.Settings).center)
        assertEquals(listOf(Tab.Settings), chosen)
    }

    @Test
    fun aScreenReaderFindsFourTabs() {
        show()
        for (tab in Tab.entries) rule.onNodeWithText(tab.label).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
    }

    /** 375 x 56, as in the iOS 26 kit, wherever there is room for it. */
    @Test
    fun itIsAsBigAsTheDesignSays() {
        show()
        assertEquals(375f, width(), .6f)
        val tab = place(Tab.Home)
        assertEquals(56f, tab.height / rule.density.density + 2 * 4, .6f)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun aNarrowPhoneKeepsSomeAirAtBothSides() {
        show()
        assertEquals(306f, width(), .6f)
    }

    private fun width() = (place(Tab.Settings).right - place(Tab.Home).left) / rule.density.density + 2 * 4
}
