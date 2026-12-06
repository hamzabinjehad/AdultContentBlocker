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

    /** The opening (prototype v120): what Unlure is, what it can see, the seed planted with the gold button, the day. */
    private fun throughTheOpening() {
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Win your life back.", substring = true)).assertExists()
        tap("Start")
        rule.onNodeWithText("First: see what Unlure can\u00A0see.").assertIsDisplayed()
        tap("Good. Let’s begin")
        tap("Plant today’s seed")
        rule.mainClock.advanceTimeBy(2_000); rule.waitForIdle()
        rule.onNodeWithText("It’s planted.").assertIsDisplayed()
        tap("Watch it grow")
        rule.onNodeWithText("Today’s seed").assertIsDisplayed()
        tap("Next")
    }

    private fun clearSaved() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        UnrotAnswers.clear(context)
    }

    @Test fun skipLeavesSetupWithoutSavingAnything() {
        val actions = FakeUnrotSetup()
        show(actions)
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Win your life back.", substring = true)).assertExists()
        tap("Skip for now")
        assertTrue(actions.finished)
        assertEquals(null, actions.plan)
    }

    /** A chapter moment goes on by itself after a moment; when it is still up, a tap moves on. */
    private fun passMoment(title: String) {
        rule.waitForIdle()
        val node = rule.onAllNodes(hasText(title) and hasClickAction())
        if (node.fetchSemanticsNodes().isNotEmpty()) { node[0].performClick(); rule.waitForIdle() }
    }

    /** Setup v120: the opening, then the questions together, what it does, and the adult switches opening part three. */
    private fun throughAboutYou(name: String = "") {
        clearSaved()
        throughTheOpening()
        passMoment("First, your problem")
        rule.onNodeWithText("What should we call you?").assertIsDisplayed()
        if (name.isNotEmpty()) {
            rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput(name)
            tap("Next")
        } else {
            tap("Skip")
        }
        rule.onNodeWithText("What brings you here?").assertIsDisplayed()
        tap("Adult content")
        // The answer says at once what it changes.
        rule.onNodeWithText("Adult content closed everywhere").assertIsDisplayed()
        tap("Late nights")
        tap("Continue · 2 picked")
        // One tap answers "tried before" and the page goes on by itself.
        tap("A few times")
        rule.mainClock.advanceTimeBy(1_500); rule.waitForIdle()
        rule.onNodeWithText("When does scrolling get you most?").assertIsDisplayed()
        tap("Late at night, in bed")
        tap("Continue · 1 picked")
        rule.onNodeWithText("Asleep by".uppercase()).assertIsDisplayed()
        tap("That’s my night")
        rule.onNodeWithText("How do you feel after a long scroll?").assertIsDisplayed()
        tap("Tired")
        rule.onNodeWithText("Remember: it leaves you tired.").assertIsDisplayed()
        tap("Next")
        rule.onNodeWithText("What will you do instead?").assertIsDisplayed()
        tap("Read")
        tap("Next")
        rule.onNodeWithText("Here is where to start.").assertIsDisplayed()
        tap("Start me there")
        // A guess is enough: access is never asked before the person chooses it.
        if (rule.onAllNodes(hasText("That’s my day") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) {
            tap("That’s my day")
        } else {
            tap("These are my numbers")
        }
        passMoment("What it does to you")
        tap("What does it do to me?")
        // One effect at a time. Adult content was picked: it comes first and is marked as the person's own.
        rule.onNodeWithText("It pulls you back", substring = true).assertIsDisplayed()
        rule.onNodeWithText("· yours", ignoreCase = true).assertIsDisplayed()
        repeat(3) { if (rule.onAllNodes(hasText("Why is it so hard?") and hasClickAction()).fetchSemanticsNodes().isEmpty()) tap("Next") }
        tap("Why is it so hard?")
        rule.onNodeWithText("Feeds use four tricks.").assertIsDisplayed()
        repeat(3) { tap("Next trick") }
        tap("I see the tricks")
        rule.onNodeWithText("It’s not your willpower.").assertIsDisplayed()
        tap("Next")
        tap("Show me how")
        passMoment("We can stop it")
        // Part three opens with the adult switches.
        rule.onNodeWithText("First, close the door to adult content.").assertIsDisplayed()
    }

    /** From the switches through the answers, the films and the trees, to the apps. */
    private fun fromSwitchesToApps() {
        tap("Next")
        rule.onNodeWithText("Every hook, cut.").assertIsDisplayed()
        tap("Let’s cut them")
        tap("That is what I want")
        rule.onNodeWithText("An urge is a wave.").assertIsDisplayed()
        tap("Next")
        passMoment("How it works")
        rule.onNodeWithText("An adult page opens. It closes before it loads.").assertIsDisplayed()
        tap("That is what I need")
        rule.onNodeWithText("You open Shorts. The feed closes.").assertIsDisplayed()
        tap("I will walk away")
        tap("Show me the trees")
        rule.onNodeWithText("A tree for every clean day.").assertIsDisplayed()
        tap("I want that")
        rule.onNodeWithText("The first weeks, honestly.").assertIsDisplayed()
        tap("I am ready for that")
        passMoment("Now, build your plan")
        rule.onNodeWithText("Which apps take more than they give?").assertIsDisplayed()
    }

    /** The plan first shows the answers turning into rules; it goes on by itself. */
    private fun pastThePlanBuild() {
        rule.mainClock.advanceTimeBy(8_000); rule.waitForIdle()
        rule.onNodeWithText("Make it live").assertIsDisplayed()
    }

    /** "Make it live" turns the rows on one by one, then goes on to the promise by itself. */
    private fun makeItLive() {
        tap("Make it live")
        rule.mainClock.advanceTimeBy(5_000); rule.waitForIdle()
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
        // Adult sites first: its row asks for the website filter.
        tap("Filter websites")
        // First a picture of Android's screen; nothing is asked until "Open it".
        assertTrue(actions.requested.isEmpty())
        rule.onNodeWithText("Tap OK. Unlure brings you back.").assertIsDisplayed()
        tap("Open it")
        assertEquals("dns", actions.requested.first())
        fromSwitchesToApps()
        untickApps()
        tap("Next")
        rule.onNodeWithText("A note to future you.").assertIsDisplayed()
        // Ideas come from the answers; this one always fits.
        tap("Do the one thing first.")
        tap("Save my note")
        // The note is shown kept in the brass notebook for a moment, then the setup goes on by itself.
        rule.onNodeWithText("Kept for the hard moment.").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(3_000); rule.waitForIdle()
        rule.onNodeWithText("Can we nudge you?").assertIsDisplayed()
        // "Not now" says one short line, then the page goes on by itself.
        tap("Not now")
        pastThePlanBuild()
        tap("Make it live")
        assertEquals("Do the one thing first.", actions.note)
        assertTrue(actions.plan!!.apps.isEmpty())
        assertTrue(actions.plan!!.adult)
        // Quiet hours close the chosen apps; with none chosen the plan has none.
        assertEquals(-1, actions.plan!!.quietStart)
    }

    private fun toTheEnd() {
        throughAboutYou()
        fromSwitchesToApps()
        untickApps()
        tap("Next")
        tap("Skip for now")
        tap("Not now")
        pastThePlanBuild()
        makeItLive()
        rule.onNodeWithText("Your promise to yourself.").assertIsDisplayed()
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
        // "You’re unlured" for a moment, then the first day by itself: four small things, the done ones ticked.
        rule.mainClock.advanceTimeBy(4_000); rule.waitForIdle()
        rule.onNodeWithText("Four small things today.").assertIsDisplayed()
        assertEquals("pine", UnrotSeeds.mine(context))
        assertEquals(2, UnrotTrees.dayEndHour(context))
        assertEquals(UnrotEvening.DAILY, UnrotEvening.mode(context))
        // Leave the emulator's day as it was for the other tests.
        UnrotTrees.setDayEndHour(context, 0)
    }
}
