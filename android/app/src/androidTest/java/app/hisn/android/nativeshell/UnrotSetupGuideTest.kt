package app.hisn.android.nativeshell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.hisn.android.DnsVpnService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Unrot app v2: Today's "Your first day" checklist and its status word, and Protect's one Fix that
 * opens the same "Show me" setup sheets the old checklist did.
 */
@RunWith(AndroidJUnit4::class)
class UnrotSetupGuideTest {
    @get:Rule val rule = createComposeRule()

    @Before fun unrotOnly() = assumeTrue(unrotEdition)

    /** Lazy lists only build what is near the screen: scroll the page until [text] is there. */
    private fun scrollTo(text: String) {
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text))
        rule.waitForIdle()
    }

    /** A section title: the anchors under Protect's hero carry the same words, but they are not headings. */
    private fun heading(text: String) = rule.onNode(hasText(text) and isHeading())

    private fun scrollToHeading(text: String) {
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text) and isHeading())
        rule.waitForIdle()
    }

    /** A first day: the day count says 1. */
    private fun firstDay() = FakeShellActions().apply { personalSummary = PersonalSummary(day = 1) }

    @Test fun freshInstallShowsTheFirstDayChecklistAndWhatCanOpen() {
        rule.showShell(firstDay())
        scrollTo("Your first day")
        rule.onNodeWithText("Your first day").assertIsDisplayed()
        rule.onNodeWithText("Turn on protection").assertExists()
        rule.onNodeWithText("Take one breath with Unlure").assertExists()
        rule.onNodeWithText("Write one line about why").assertExists()
        // The status word names the risk in plain words, with its small ring; the old setup card and its step count are gone.
        rule.onNode(hasContentDescription("Adult sites can open", substring = true) and hasContentDescription("Opens Protect", substring = true)).assertIsDisplayed()
        rule.onNodeWithText("Finish setup").assertDoesNotExist()
        rule.onNodeWithText("4 steps left").assertDoesNotExist()
    }

    @Test fun theFirstDayStepsDoWhatTheySay() {
        val actions = rule.showShell(firstDay())
        scrollTo("Take one breath with Unlure")
        rule.onNode(hasText("Take one breath with Unlure") and hasClickAction()).performClick()
        rule.waitForIdle()
        assertTrue(actions.calls.toString(), "openPause" in actions.calls)
    }

    @Test fun theFirstDayCardIsGoneAfterDayThree() {
        val actions = FakeShellActions().apply { personalSummary = PersonalSummary(day = 4) }
        rule.showShell(actions)
        rule.onNodeWithText("Your first day").assertDoesNotExist()
        // The gap is still named, as one slim line with its Fix.
        scrollTo("Adult sites can open. One minute to fix.")
        rule.onNodeWithText("Adult sites can open. One minute to fix.").assertIsDisplayed()
    }

    @Test fun protectFixExplainsTheNextStepAndOpensTheRightSetting() {
        val actions = FakeShellActions().apply {
            liveProtection = ProtectionRuntime(dns = DnsVpnService.State.RUNNING, dnsRequested = true)
        }
        rule.showShell(actions, tab = RulesTab)
        // The next switch is opened, with its reason and the page's one gold "Fix it now".
        rule.onNode(hasText("Fix it now") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("STEP 2 OF 4").assertIsDisplayed()
        rule.onNodeWithText("Settings › Accessibility › Downloaded apps").assertExists()
        rule.onNode(hasText("Open settings") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf("openPermission:accessibility"), actions.calls)
    }

    @Test fun theWebsiteLineTurnsTheFilterOnFromItsSheet() {
        val actions = FakeShellActions()
        rule.showShell(actions, tab = RulesTab)
        scrollTo("Filter websites")
        rule.onNodeWithText("Filter websites").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Connection request").assertExists()
        rule.onNode(hasText("Turn on") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(actions.calls.toString(), "requestDns" in actions.calls)
    }

    @Test fun protectHoldsAdultContentFirstThenYourFeeds() {
        rule.showShell(tab = RulesTab)
        // The hero: the count of the three switches and the verdict, then the two anchors.
        rule.onNode(hasText("of 3 switches closed", substring = true)).assertIsDisplayed()
        rule.onNode(hasText("Your feeds") and hasClickAction()).assertIsDisplayed()
        scrollToHeading("Adult content")
        heading("Adult content").assertIsDisplayed()
        scrollToHeading("Your feeds")
        heading("Your feeds").assertIsDisplayed()
        scrollToHeading("Quiet hours")
        heading("Quiet hours").assertIsDisplayed()
        scrollToHeading("The lock")
        heading("The lock").assertIsDisplayed()
        rule.onNodeWithText("Protection needs attention").assertDoesNotExist()
        rule.onNodeWithText("Finish setup").assertDoesNotExist()
    }
}
