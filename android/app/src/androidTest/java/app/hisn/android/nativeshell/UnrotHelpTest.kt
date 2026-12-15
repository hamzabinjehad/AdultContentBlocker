package app.hisn.android.nativeshell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Unrot's offered help: the first-visit tour, explain mode and the page explainer. */
@RunWith(AndroidJUnit4::class)
class UnrotHelpTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun unrotOnly() = assumeTrue(unrotEdition)
    @After fun reset() = Tour.reset(context, done = true)

    @Test fun tourShowsItsStopsInOrderAndNeverReturnsAfterASkip() {
        val actions = FakeShellActions().apply {
            personalSummary = PersonalSummary(greeting = "Hi", day = 3, pauses = 1)
        }
        rule.showShell(actions, tour = true)
        rule.waitForIdle()
        // Three stops lit on the real controls (UnrotIdeasTour.kt): today's tree, Help now, Protect.
        rule.onNodeWithText("It grows with the clock.", substring = true).assertIsDisplayed()
        rule.onNode(hasText("Next") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hit an urge? Tap here.", substring = true).assertIsDisplayed()
        rule.onNode(hasText("Skip") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hit an urge? Tap here.", substring = true).assertDoesNotExist()
        assertTrue("a skipped tour must not come back", Tour.done(context))
    }

    // The four-tab app has no hidden long-press: quiet hours is a plain row on Protect that
    // says its state and opens its own page, which explains it.
    @Test fun quietHoursRowOnProtectOpensItsPage() {
        rule.showShell(tab = RulesTab)
        // Two things say "Quiet hours" while it is off: the idea card and the row. The row says "Off".
        val row = hasText("Quiet hours") and hasText("Off") and hasClickAction()
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(row)
        rule.onNode(row).assertIsDisplayed().performClick()
        rule.waitForIdle()
        // Unlure's quiet page (UnrotQuietPage.kt): the dial and when the phone sleeps and wakes.
        rule.onNodeWithText(context.getString(app.hisn.android.R.string.bp_quiet_sleeps)).assertIsDisplayed()
    }

    // The "?" lives on the Forest tab now (tab 1), not on the old Progress tab.
    @Test fun forestExplainsWhatItDoesNotMeasure() {
        rule.showShell(tab = UNROT_TAB_FOREST)
        rule.onAllNodes(hasContentDescription("How to read this page") and hasClickAction()).onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("What isn’t measured").performScrollTo().assertIsDisplayed()
    }
}
