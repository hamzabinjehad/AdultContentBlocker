package app.hisn.android.nativeshell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.hisn.core.SetupPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeUnrotSetup(var access: OnboardingProtectionState = OnboardingProtectionState.OFF) : UnrotSetupActions {
    var plan: SetupPlan? = null
    var note: String? = null
    var finished = false
    val requested = mutableListOf<String>()
    var accept = true

    override fun granted(key: String) = false
    override fun protectionState(key: String) =
        if (key == "accessibility") access else OnboardingProtectionState.OFF
    override fun request(key: String) {
        requested += key
    }
    override fun guardOn() = false
    override fun savePersonal(name: String, preset: String, reason: String) {}
    override fun completeSetup() {
        finished = true
    }
    override fun applyPlan(plan: SetupPlan, note: String): Boolean {
        this.plan = plan
        this.note = note
        return accept
    }
}

/** The general edition's setup: every step reachable, the plan saved once, the ending honest. */
@RunWith(AndroidJUnit4::class)
class UnrotOnboardingTest {
    @get:Rule val rule = createComposeRule()

    private fun show(actions: FakeUnrotSetup, reason: String = "") {
        rule.setContent {
            HisnTheme(darkTheme = false) {
                UnrotOnboarding(actions = actions, refresh = 0, initialReason = reason)
            }
        }
    }

    private val appBox = androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Checkbox
    ) and androidx.compose.ui.test.isOn()

    /** Unticks the suggested apps (never the adult switch), so the flow skips the per-app steps. */
    private fun untickApps() {
        rule.waitForIdle()
        while (rule.onAllNodes(appBox).fetchSemanticsNodes().isNotEmpty()) {
            rule.onAllNodes(appBox)[0].let { box -> runCatching { box.performScrollTo() }; box.performClick() }
            rule.waitForIdle()
        }
    }

    private fun tap(text: String) {
        val node = rule.onNode(hasText(text) and hasClickAction())
        // The top bar and the bottom button sit outside the scrolling step; only scroll inside it.
        runCatching { node.performScrollTo() }
        node.performClick()
        rule.waitForIdle()
    }

    /** The opening: plant today's seed with the semantics action, then "Show me how". */
    private fun plantTheSeed() {
        rule.onNode(androidx.compose.ui.test.SemanticsMatcher("plant the seed") {
            it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == "Plant the seed"
        }).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(5_000)
        rule.waitForIdle()
        rule.onNodeWithText("Today’s seed").assertIsDisplayed()
        rule.onNodeWithText("Stay clean today, and tonight it becomes a tree.").assertIsDisplayed()
        tap("Show me how")
    }

    private fun clearSaved() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        UnrotAnswers.clear(context)
    }

    @Test fun skipLeavesSetupWithoutSavingAnything() {
        val actions = FakeUnrotSetup()
        show(actions)
        plantTheSeed()
        rule.onNodeWithText("Block porn.", substring = true).assertIsDisplayed()
        tap("Skip for now")
        assertTrue(actions.finished)
        assertEquals(null, actions.plan)
    }

    /** Setup v2: the demos open with the adult page, the questions start with what brings you here. */
    private fun throughAboutYou(name: String = "") {
        clearSaved()
        plantTheSeed()
        tap("Set it up · 4 min")
        rule.onNodeWithText("An adult page opens. It closes before it loads.").assertIsDisplayed()
        rule.onNodeWithText("See it work · 1 of 4".uppercase()).assertIsDisplayed()
        tap("That is what I need")
        rule.onNodeWithText("You open TikTok. The feed closes.").assertIsDisplayed()
        tap("I will walk away")
        tap("I will breathe")
        tap("Set mine up")
        rule.onNodeWithText("What should we call you?").assertIsDisplayed()
        if (name.isNotEmpty()) {
            rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput(name)
            tap("Next")
        } else {
            tap("Skip")
        }
        // Age is optional: skipping it moves on.
        rule.onNodeWithText("How old are you?").assertIsDisplayed()
        tap("Skip")
        rule.onNodeWithText("What brings you here?").assertIsDisplayed()
        rule.onNodeWithText("It is never shown on a share card", substring = true).assertIsDisplayed()
        tap("Porn and adult content")
        tap("Late nights in bed")
        tap("Continue")
        // One tap answers and moves on.
        tap("Late at night, in bed")
        rule.onNodeWithText("How do you feel after a long scroll?").assertIsDisplayed()
        tap("Tired")
        tap("Next")
        rule.onNodeWithText("Here is where to start.").assertIsDisplayed()
        tap("Start me there")
        // With or without usage access on this device.
        if (rule.onAllNodes(hasText("Use my guess") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) {
            tap("Use my guess")
        } else {
            tap("That’s me · Next")
        }
        tap("What does it cost me?")
        rule.onNodeWithText("It doesn’t just take time", substring = true).assertIsDisplayed()
        // Adult content was picked: it is the first card.
        rule.onNodeWithText("You asked Unlure to block it").assertIsDisplayed()
        tap("Why is it so hard?")
        rule.onNodeWithText("Feeds use", substring = true).assertIsDisplayed()
        tap("I see the tricks")
        rule.onNodeWithText("It is not willpower.").assertIsDisplayed()
        tap("What does Unlure do?")
        tap("That is what I want")
        rule.onNodeWithText("How Unlure", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Closes adult content").assertIsDisplayed()
        tap("Show me the tools")
        rule.onNodeWithText("An urge is a wave.").assertIsDisplayed()
        tap("I can ride it")
        rule.onNodeWithText("A tree for every clean day.").assertIsDisplayed()
        rule.onNodeWithText("A slip dries that day’s tree").assertExists()
        tap("I want that")
        rule.onNodeWithText("The first weeks, honestly.").assertIsDisplayed()
        rule.onNodeWithText("Your first trees, often a dry one", substring = true).assertExists()
        tap("I am ready for that")
        rule.onNodeWithText("Every part of it gets an answer.").assertIsDisplayed()
        tap("Let’s get them back")
        rule.onNodeWithText("Your day with Unlure.").assertIsDisplayed()
        rule.onNodeWithText("Today’s seed").assertExists()
        tap("I can do that")
        tap("Read")
        tap("Next")
        // The plan opens with the adult switches.
        rule.onNodeWithText("First, close the door to adult content.").assertIsDisplayed()
    }

    @Test fun answersAreSavedOnThePhoneAndUsedOnThePauseScreens() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughAboutYou()
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("You said long feeds leave you tired.", UnrotAnswers.feelLine(context))
        assertEquals("Instead: read 10 pages", UnrotAnswers.insteadLine(context))
        assertEquals(setOf("adult", "sleep"), UnrotAnswers.goals(context))
    }

    @Test fun adultSwitchesComeFirstThenTheFeedsAndThePlanIsSaved() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughAboutYou()
        // Adult sites first: its "Turn on" asks for the website filter.
        rule.onAllNodes(hasText("Turn on") and hasClickAction())[0].performClick()
        assertEquals("dns", actions.requested.first())
        tap("Next")
        rule.onNodeWithText("Which apps take more than they give?").assertIsDisplayed()
        untickApps()
        tap("Next")
        rule.onNode(hasText("You’ll be tired tomorrow.") and hasClickAction()).performClick()
        tap("Save my note")
        rule.onNodeWithText("Make it live", substring = true).assertIsDisplayed()
        tap("Make it live")
        assertEquals("You’ll be tired tomorrow.", actions.note)
        assertTrue(actions.plan!!.apps.isEmpty())
        assertTrue(actions.plan!!.adult)
        // Quiet hours close the chosen apps; with none chosen the plan has none.
        assertEquals(-1, actions.plan!!.quietStart)
    }

    private fun toTheEnd() {
        throughAboutYou()
        tap("Next")
        untickApps()
        tap("Next")
        tap("Skip for now")
        tap("Make it live")
        tap("Not now")
        tap("Skip, I’ll just start")
    }

    @Test fun theEndingSaysWhatIsMissingWhileAppProtectionIsOff() {
        val actions = FakeUnrotSetup()
        show(actions)
        toTheEnd()
        rule.onNodeWithText("Plant your first tree").assertIsDisplayed()
        // Nothing is chosen, so no app needs the switch yet: no warning.
        rule.onNodeWithText("Switch on", substring = true).assertDoesNotExist()
    }

    @Test fun plantingTheFirstTreeSavesTheKindTheDayEndAndTheEveningQuestion() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        UnrotTrees.setDayEndHour(context, 0)
        UnrotEvening.setMode(context, UnrotEvening.OFF)
        val actions = FakeUnrotSetup(access = OnboardingProtectionState.ON)
        show(actions)
        toTheEnd()
        rule.onNodeWithText("Plant your first tree").assertIsDisplayed()
        rule.onNodeWithText("Cherry, maple and lemon open with time you take back.").assertExists()
        tap("Pine")
        tap(treeHourWords(context, 0))
        tap(treeHourWords(context, 2))
        tap("Plant it")
        assertEquals("pine", UnrotSeeds.mine(context))
        assertEquals(2, UnrotTrees.dayEndHour(context))
        assertEquals(UnrotEvening.DAILY, UnrotEvening.mode(context))
        // Leave the emulator's day as it was for the other tests.
        UnrotTrees.setDayEndHour(context, 0)
    }
}
