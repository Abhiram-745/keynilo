package app.safetykeyboard

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import app.safetykeyboard.data.Person
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.components.Rows
import app.safetykeyboard.ui.components.SwitchRow
import app.safetykeyboard.ui.screens.EditPersonContent
import app.safetykeyboard.ui.screens.PeopleScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The rows that every list and card is made of. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class RowsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var names by mutableStateOf(listOf("Mum", "Priya"))

    private fun show(still: Boolean = false) {
        rule.setContent { Frame(still = still) { Column { Rows(names) { LinkRow(it, "Family") {} } } } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun there(name: String) = rule.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
    private fun top(name: String): Dp = rule.onNodeWithText(name).getBoundsInRoot().top

    private fun change(to: List<String>, wait: Long) {
        rule.runOnUiThread {
            names = to
            Snapshot.sendApplyNotifications()   // the clock stands still, so nobody else says that something has changed
        }
        rule.mainClock.advanceTimeBy(wait)
    }

    @Test
    fun aRowThatIsAddedOpensBetweenItsNeighbours() {
        show()
        val before = top("Priya")
        change(listOf("Mum", "Joe", "Priya"), 100)
        val during = top("Priya")
        change(names, 600)
        assertTrue("the row below moves along, from $before over $during to ${top("Priya")}", before < during && during < top("Priya"))
        assertTrue(top("Mum") < top("Joe") && top("Joe") < top("Priya"))
    }

    @Test
    fun aRowThatIsTakenAwayClosesFirst() {
        show()
        val before = top("Priya")
        change(listOf("Priya"), 100)
        assertTrue("Mum is still closing", there("Mum"))
        assertTrue(top("Priya") < before)
        change(names, 600)
        assertTrue("Mum has gone", !there("Mum"))
        assertEquals("and left no gap", 0.dp, rule.onNodeWithText("Priya").getBoundsInRoot().top)
    }

    @Test
    fun aRowThatComesBackWhileItClosesStays() {
        show()
        change(listOf("Priya"), 100)
        change(listOf("Mum", "Priya"), 600)
        assertTrue(there("Mum") && there("Priya"))
        assertTrue(top("Mum") < top("Priya"))
    }

    @Test
    fun withoutMotionTheChangeIsSimplyThere() {
        show(still = true)
        change(listOf("Joe", "Priya"), 50)
        assertTrue(there("Joe") && !there("Mum"))
        assertEquals(0.dp, top("Joe"))
        assertEquals("a row with one line of help is 72 high, and then comes the line", 73.dp, top("Priya"))
    }

    @Test
    fun aRowDoesNotShrinkUnderAFinger() {
        var on by mutableStateOf(false)
        rule.setContent { Frame { RowCard(rows = listOf({ SwitchRow("Larger text", "Easier to read", on) { on = it } }, { LinkRow("Language", "English") {} })) } }
        for (name in listOf("Larger text", "Language")) {
            val row = rule.onNodeWithText(name)
            val before = row.getBoundsInRoot()
            assertEquals(72.dp, before.height)
            row.performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(300)
            assertEquals(before, row.getBoundsInRoot())
            row.performTouchInput { up() }
        }
        rule.runOnIdle { assertTrue("the tap still counts", on) }
    }

    @Test
    fun anEmptyListOfPeopleSuggestsWhoItCouldBe() {
        var asked: String? = "nobody"
        var people by mutableStateOf(emptyList<Person>())
        rule.setContent { Frame { PeopleScreen(people, { asked = it }) {} } }
        rule.onNodeWithText("A friend or a neighbour").scrollClear(rule).performClick()
        assertEquals("Friend", asked)
        rule.onNodeWithText("Add a person").scrollClear(rule).performClick()
        assertEquals(null, asked)
        people = Sample.people
        rule.onNodeWithText("Your people").assertExists()
        rule.onNodeWithText("A friend or a neighbour").assertDoesNotExist()
    }

    @Test
    fun theSuggestionIsAlreadyChosen() {
        rule.setContent { Frame { Column { EditPersonContent(null, {}, likely = "Teacher") {} } } }
        rule.onNodeWithText("Teacher").assertIsSelected()
    }
}
